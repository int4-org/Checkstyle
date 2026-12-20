/*
 * MIT License
 *
 * Copyright (c) 2026 John Hendrikx
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */

package org.int4.checkstyle;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.puppycrawl.tools.checkstyle.api.AbstractCheck;
import com.puppycrawl.tools.checkstyle.api.DetailAST;
import com.puppycrawl.tools.checkstyle.api.Scope;
import com.puppycrawl.tools.checkstyle.api.TokenTypes;
import com.puppycrawl.tools.checkstyle.utils.ScopeUtil;

/**
 * Enforces that methods are declared in high-to-low level order: a method that
 * calls another method declared in the same type must appear before that method.
 * Calls from local and anonymous types to internal methods of their enclosing
 * type are also checked against source order. Calls from member nested types to
 * their enclosing type are ignored so member types can remain below the
 * enclosing type's API. Public and protected methods of API types form the API
 * level, while package-private and private methods, and methods of local or
 * anonymous types, form the internal level. Calls from an internal method to a
 * method on the API level are ignored because API methods may be declared before
 * their internal callers.
 * <p>
 * Calls are resolved by method name and argument count for unqualified calls,
 * {@code this.name(...)} calls, {@code Outer.this.name(...)} calls and
 * {@code TypeName.name(...)} calls. When a call could match overloads or methods
 * in multiple enclosing types, it is only reported when every possible target
 * is declared before the caller. Calls made through other receivers are not
 * resolved.
 */
public final class MethodOrderCheck extends AbstractCheck {
  private static final int[] TOKENS = {
    TokenTypes.OBJBLOCK
  };

  private final List<TypeInfo> types = new ArrayList<>();

  /**
   * A type body being checked.
   */
  private static final class TypeInfo {
    final DetailAST objBlock;
    final String name;
    final boolean memberNested;
    final List<DeclaredMethod> methods = new ArrayList<>();
    TypeInfo enclosing;

    TypeInfo(DetailAST objBlock, String name) {
      this.objBlock = objBlock;
      this.name = name;
      this.memberNested = isMemberNested(objBlock);
    }
  }

  /**
   * A method or constructor declared directly in a type body.
   *
   * @param name the declared name
   * @param parameterCount the number of declared parameters
   * @param varargs whether the method has a varargs parameter
   * @param apiVisible whether the method is public or protected
   * @param ast the method declaration node
   * @param index the declaration order within the type body
   */
  private record DeclaredMethod(String name, int parameterCount, boolean varargs, boolean apiVisible, DetailAST ast, int index) {
  }

  /**
   * The receiver of a method call.
   */
  private enum Receiver {
    LEXICAL,
    THIS,
    EXPLICIT_TYPE
  }

  /**
   * A call to a method.
   *
   * @param name the called method name
   * @param argumentCount the number of arguments
   * @param receiver how the receiver is written
   * @param receiverType the explicit receiver type name, if any
   */
  private record Call(String name, int argumentCount, Receiver receiver, String receiverType) {
  }

  /**
   * A resolved method call target.
   *
   * @param type the type declaring the target
   * @param methods the matching methods
   */
  private record Resolution(TypeInfo type, List<DeclaredMethod> methods) {
  }

  /**
   * Constructs a new instance.
   */
  public MethodOrderCheck() {
  }

  @Override
  public int[] getDefaultTokens() {
    return TOKENS.clone();
  }

  @Override
  public int[] getAcceptableTokens() {
    return TOKENS.clone();
  }

  @Override
  public int[] getRequiredTokens() {
    return TOKENS.clone();
  }

  @Override
  public void beginTree(DetailAST rootAST) {
    types.clear();
  }

  @Override
  public void visitToken(DetailAST ast) {
    TypeInfo type = new TypeInfo(ast, declaredTypeName(ast));
    int index = 0;

    for(DetailAST child = ast.getFirstChild(); child != null; child = child.getNextSibling()) {
      int childType = child.getType();

      if(childType == TokenTypes.METHOD_DEF || childType == TokenTypes.CTOR_DEF) {
        String name = methodName(child);

        if(name != null) {
          type.methods.add(new DeclaredMethod(
            name,
            countParameters(child),
            hasVarargs(child),
            isApiVisible(child),
            child,
            index++
          ));
        }
      }
    }

    types.add(type);
  }

  @Override
  public void finishTree(DetailAST rootAST) {
    if(types.isEmpty()) {
      return;
    }

    Map<DetailAST, TypeInfo> typesByBlock = new HashMap<>();

    for(TypeInfo type : types) {
      typesByBlock.put(type.objBlock, type);
    }

    for(TypeInfo type : types) {
      type.enclosing = findEnclosingType(type, typesByBlock);
    }

    for(TypeInfo type : types) {
      checkType(type);
    }
  }

  private void checkType(TypeInfo type) {
    for(DeclaredMethod caller : type.methods) {
      List<Call> calls = new ArrayList<>();

      collectCalls(caller.ast(), calls);

      Set<List<Resolution>> reportedTargets = new HashSet<>();

      for(Call call : calls) {
        List<Resolution> resolutions = resolve(type, call);

        if(!resolutions.isEmpty() && isViolation(type, caller, resolutions) && reportedTargets.add(resolutions)) {
          DeclaredMethod target = resolutions.get(0).methods().get(0);

          log(caller.ast(), "method.order", caller.name(), call.name(), target.ast().getLineNo());
        }
      }
    }
  }

  private static boolean isViolation(TypeInfo callerType, DeclaredMethod caller, List<Resolution> resolutions) {
    return resolutions.stream().allMatch(resolution -> isViolation(callerType, caller, resolution));
  }

  private static boolean isViolation(TypeInfo callerType, DeclaredMethod caller, Resolution resolution) {
    List<DeclaredMethod> targets = resolution.methods();

    if(targets.stream().anyMatch(target -> isHigherLevel(target, resolution.type(), caller, callerType))) {
      return false;
    }

    if(resolution.type() == callerType) {
      return targets.stream().allMatch(target -> target.index() < caller.index());
    }

    if(callerType.memberNested) {
      return false;
    }

    return targets.stream().allMatch(target -> isBefore(target.ast(), caller.ast()));
  }

  private static boolean isHigherLevel(DeclaredMethod target, TypeInfo targetType, DeclaredMethod caller, TypeInfo callerType) {
    return isApi(target, targetType) && !isApi(caller, callerType);
  }

  private static boolean isApi(DeclaredMethod method, TypeInfo type) {
    return method.apiVisible() && isApiType(type);
  }

  private static boolean isApiType(TypeInfo type) {
    if(type.name.isEmpty()) {
      return false;
    }

    if(type.memberNested) {
      return type.enclosing != null && isApiType(type.enclosing);
    }

    return type.enclosing == null;
  }

  private static List<Resolution> resolve(TypeInfo callerType, Call call) {
    if(call.receiver() == Receiver.THIS) {
      return resolutionsFor(callerType, call);
    }

    if(call.receiver() == Receiver.EXPLICIT_TYPE) {
      TypeInfo targetType = findTypeByName(callerType, call.receiverType());

      return targetType == null ? List.of() : resolutionsFor(targetType, call);
    }

    List<Resolution> resolutions = new ArrayList<>();

    for(TypeInfo type = callerType; type != null; type = type.enclosing) {
      Resolution resolution = resolutionFor(type, call);

      if(resolution != null) {
        resolutions.add(resolution);
      }
    }

    return resolutions;
  }

  private static List<Resolution> resolutionsFor(TypeInfo type, Call call) {
    Resolution resolution = resolutionFor(type, call);

    return resolution == null ? List.of() : List.of(resolution);
  }

  private static Resolution resolutionFor(TypeInfo type, Call call) {
    List<DeclaredMethod> targets = matchingMethods(type, call);

    return targets.isEmpty() ? null : new Resolution(type, targets);
  }

  private static TypeInfo findTypeByName(TypeInfo start, String name) {
    for(TypeInfo type = start; type != null; type = type.enclosing) {
      if(!type.name.isEmpty() && type.name.equals(name)) {
        return type;
      }
    }

    return null;
  }

  private static TypeInfo findEnclosingType(TypeInfo type, Map<DetailAST, TypeInfo> typesByBlock) {
    for(DetailAST node = type.objBlock.getParent(); node != null; node = node.getParent()) {
      if(node.getType() == TokenTypes.OBJBLOCK) {
        TypeInfo enclosing = typesByBlock.get(node);

        if(enclosing != null) {
          return enclosing;
        }
      }
    }

    return null;
  }

  private static List<DeclaredMethod> matchingMethods(TypeInfo type, Call call) {
    List<DeclaredMethod> exact = new ArrayList<>();
    List<DeclaredMethod> varargs = new ArrayList<>();

    for(DeclaredMethod method : type.methods) {
      if(method.name().equals(call.name())) {
        if(method.parameterCount() == call.argumentCount()) {
          exact.add(method);
        }
        else if(method.varargs() && call.argumentCount() >= method.parameterCount() - 1) {
          varargs.add(method);
        }
      }
    }

    return exact.isEmpty() ? varargs : exact;
  }

  private static void collectCalls(DetailAST ast, List<Call> calls) {
    for(DetailAST child = ast.getFirstChild(); child != null; child = child.getNextSibling()) {
      int type = child.getType();

      if(isType(type) || type == TokenTypes.OBJBLOCK || type == TokenTypes.METHOD_DEF || type == TokenTypes.CTOR_DEF || type == TokenTypes.COMPACT_CTOR_DEF) {
        continue;
      }

      if(type == TokenTypes.METHOD_CALL) {
        Call call = callOf(child);

        if(call != null) {
          calls.add(call);
        }
      }

      collectCalls(child, calls);
    }
  }

  private static Call callOf(DetailAST methodCall) {
    DetailAST target = methodCall.getFirstChild();
    Call call = null;

    if(target != null) {
      if(target.getType() == TokenTypes.IDENT) {
        call = new Call(target.getText(), countArguments(methodCall.findFirstToken(TokenTypes.ELIST)), Receiver.LEXICAL, "");
      }
      else if(target.getType() == TokenTypes.DOT) {
        DetailAST receiver = target.getFirstChild();
        DetailAST identifier = target.getLastChild();

        if(identifier != null && identifier.getType() == TokenTypes.IDENT) {
          if(receiver != null && receiver.getType() == TokenTypes.LITERAL_THIS) {
            call = new Call(identifier.getText(), countArguments(methodCall.findFirstToken(TokenTypes.ELIST)), Receiver.THIS, "");
          }
          else if(receiver != null) {
            String typeName = explicitTypeName(receiver);

            if(typeName != null) {
              call = new Call(identifier.getText(), countArguments(methodCall.findFirstToken(TokenTypes.ELIST)), Receiver.EXPLICIT_TYPE, typeName);
            }
          }
        }
      }
    }

    return call;
  }

  private static String explicitTypeName(DetailAST receiver) {
    if(receiver.getType() == TokenTypes.IDENT) {
      return receiver.getText();
    }

    if(receiver.getType() == TokenTypes.DOT) {
      DetailAST first = receiver.getFirstChild();
      DetailAST last = receiver.getLastChild();

      if(first != null && last != null && first.getType() == TokenTypes.IDENT && last.getType() == TokenTypes.LITERAL_THIS) {
        return first.getText();
      }
    }

    return null;
  }

  private static boolean isBefore(DetailAST first, DetailAST second) {
    int firstLine = first.getLineNo();
    int secondLine = second.getLineNo();

    return firstLine < secondLine || firstLine == secondLine && first.getColumnNo() < second.getColumnNo();
  }

  private static String methodName(DetailAST method) {
    DetailAST identifier = method.findFirstToken(TokenTypes.IDENT);

    return identifier == null ? null : identifier.getText();
  }

  private static int countParameters(DetailAST method) {
    int count = 0;
    DetailAST parameters = method.findFirstToken(TokenTypes.PARAMETERS);

    if(parameters != null) {
      for(DetailAST child = parameters.getFirstChild(); child != null; child = child.getNextSibling()) {
        if(child.getType() == TokenTypes.PARAMETER_DEF) {
          count++;
        }
      }
    }

    return count;
  }

  private static boolean isApiVisible(DetailAST method) {
    Scope scope = ScopeUtil.getScope(method);

    return scope == Scope.PUBLIC || scope == Scope.PROTECTED;
  }

  private static boolean hasVarargs(DetailAST method) {
    DetailAST parameters = method.findFirstToken(TokenTypes.PARAMETERS);

    if(parameters != null) {
      for(DetailAST child = parameters.getFirstChild(); child != null; child = child.getNextSibling()) {
        if(child.getType() == TokenTypes.PARAMETER_DEF && child.findFirstToken(TokenTypes.ELLIPSIS) != null) {
          return true;
        }
      }
    }

    return false;
  }

  private static int countArguments(DetailAST elist) {
    int count = 0;

    if(elist != null) {
      for(DetailAST child = elist.getFirstChild(); child != null; child = child.getNextSibling()) {
        if(child.getType() != TokenTypes.COMMA) {
          count++;
        }
      }
    }

    return count;
  }

  private static String declaredTypeName(DetailAST objBlock) {
    DetailAST parent = objBlock.getParent();

    if(parent != null && isType(parent.getType())) {
      DetailAST identifier = parent.findFirstToken(TokenTypes.IDENT);

      if(identifier != null) {
        return identifier.getText();
      }
    }

    return "";
  }

  private static boolean isMemberNested(DetailAST objBlock) {
    DetailAST parent = objBlock.getParent();

    return parent != null && isType(parent.getType()) && parent.getParent() != null
      && parent.getParent().getType() == TokenTypes.OBJBLOCK;
  }

  private static boolean isType(int type) {
    return type == TokenTypes.CLASS_DEF
      || type == TokenTypes.INTERFACE_DEF
      || type == TokenTypes.ENUM_DEF
      || type == TokenTypes.RECORD_DEF
      || type == TokenTypes.ANNOTATION_DEF;
  }
}
