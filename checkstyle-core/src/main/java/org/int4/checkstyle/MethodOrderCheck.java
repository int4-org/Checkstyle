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
import com.puppycrawl.tools.checkstyle.api.TokenTypes;

/**
 * Enforces that methods are declared in high-to-low level order: a method that
 * calls another method declared in the same type must appear before that method.
 * <p>
 * Calls are resolved by method name and argument count for unqualified calls,
 * {@code this.name(...)} calls and {@code TypeName.name(...)} calls on the same
 * type. Calls made through other receivers, calls inside nested or anonymous
 * types, and calls to constructors are not resolved.
 */
public final class MethodOrderCheck extends AbstractCheck {
  private static final int[] TOKENS = {
    TokenTypes.OBJBLOCK
  };

  /**
   * A method or constructor declared directly in a type body.
   *
   * @param name the declared name
   * @param parameterCount the number of declared parameters
   * @param varargs whether the method has a varargs parameter
   * @param ast the method declaration node
   * @param index the declaration order within the type body
   */
  private record DeclaredMethod(String name, int parameterCount, boolean varargs, DetailAST ast, int index) {}

  /**
   * A call to a method.
   *
   * @param name the called method name
   * @param argumentCount the number of arguments
   */
  private record Call(String name, int argumentCount) {}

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
  public void visitToken(DetailAST ast) {
    List<DeclaredMethod> methods = collectMethods(ast);

    if(methods.size() < 2) {
      return;
    }

    String typeName = declaredTypeName(ast);
    Map<String, List<DeclaredMethod>> methodsByName = new HashMap<>();

    for(DeclaredMethod method : methods) {
      methodsByName.computeIfAbsent(method.name(), ignored -> new ArrayList<>()).add(method);
    }

    for(DeclaredMethod caller : methods) {
      List<Call> calls = new ArrayList<>();

      collectCalls(caller.ast(), typeName, calls);

      Set<String> reportedTargets = new HashSet<>();

      for(Call call : calls) {
        List<DeclaredMethod> targets = resolve(methodsByName, call);

        if(!targets.isEmpty() && targets.stream().allMatch(target -> target.index() < caller.index())) {
          if(reportedTargets.add(call.name())) {
            int targetLine = targets.get(0).ast().getLineNo();

            log(caller.ast(), "method.order", caller.name(), call.name(), targetLine);
          }
        }
      }
    }
  }

  private static List<DeclaredMethod> collectMethods(DetailAST objBlock) {
    List<DeclaredMethod> methods = new ArrayList<>();

    for(DetailAST child = objBlock.getFirstChild(); child != null; child = child.getNextSibling()) {
      int type = child.getType();

      if(type == TokenTypes.METHOD_DEF || type == TokenTypes.CTOR_DEF) {
        String name = methodName(child);

        if(name != null) {
          int parameterCount = countParameters(child);
          boolean varargs = hasVarargs(child);

          methods.add(new DeclaredMethod(name, parameterCount, varargs, child, methods.size()));
        }
      }
    }

    return methods;
  }

  private static void collectCalls(DetailAST ast, String typeName, List<Call> calls) {
    for(DetailAST child = ast.getFirstChild(); child != null; child = child.getNextSibling()) {
      int type = child.getType();

      if(isNestedType(type) || type == TokenTypes.OBJBLOCK || type == TokenTypes.METHOD_DEF || type == TokenTypes.CTOR_DEF || type == TokenTypes.COMPACT_CTOR_DEF) {
        continue;
      }

      if(type == TokenTypes.METHOD_CALL) {
        Call call = callOf(child, typeName);

        if(call != null) {
          calls.add(call);
        }
      }

      collectCalls(child, typeName, calls);
    }
  }

  private static Call callOf(DetailAST methodCall, String typeName) {
    DetailAST target = methodCall.getFirstChild();
    String name = null;

    if(target != null) {
      if(target.getType() == TokenTypes.IDENT) {
        name = target.getText();
      }
      else if(target.getType() == TokenTypes.DOT) {
        DetailAST receiver = target.getFirstChild();
        DetailAST identifier = target.getLastChild();

        if(receiver != null && identifier != null && identifier.getType() == TokenTypes.IDENT && isOwnReceiver(receiver, typeName)) {
          name = identifier.getText();
        }
      }
    }

    if(name == null) {
      return null;
    }

    return new Call(name, countArguments(methodCall.findFirstToken(TokenTypes.ELIST)));
  }

  private static boolean isOwnReceiver(DetailAST receiver, String typeName) {
    return receiver.getType() == TokenTypes.LITERAL_THIS
      || receiver.getType() == TokenTypes.IDENT && !typeName.isEmpty() && receiver.getText().equals(typeName);
  }

  private static List<DeclaredMethod> resolve(Map<String, List<DeclaredMethod>> methodsByName, Call call) {
    List<DeclaredMethod> candidates = methodsByName.get(call.name());

    if(candidates == null) {
      return List.of();
    }

    List<DeclaredMethod> exact = new ArrayList<>();

    for(DeclaredMethod candidate : candidates) {
      if(candidate.parameterCount() == call.argumentCount()) {
        exact.add(candidate);
      }
    }

    if(!exact.isEmpty()) {
      return exact;
    }

    List<DeclaredMethod> varargs = new ArrayList<>();

    for(DeclaredMethod candidate : candidates) {
      if(candidate.varargs() && call.argumentCount() >= candidate.parameterCount() - 1) {
        varargs.add(candidate);
      }
    }

    return varargs;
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

  private static boolean isType(int type) {
    return type == TokenTypes.CLASS_DEF
      || type == TokenTypes.INTERFACE_DEF
      || type == TokenTypes.ENUM_DEF
      || type == TokenTypes.RECORD_DEF
      || type == TokenTypes.ANNOTATION_DEF;
  }

  private static boolean isNestedType(int type) {
    return isType(type);
  }
}
