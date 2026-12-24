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

package org.int4.checkstyle.methodorder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import com.github.javaparser.JavaParser;
import com.github.javaparser.ParseResult;
import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.ParserConfiguration.LanguageLevel;
import com.github.javaparser.Position;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.Modifier;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.body.AnnotationDeclaration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.ConstructorDeclaration;
import com.github.javaparser.ast.body.EnumConstantDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.Parameter;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.expr.ObjectCreationExpr;
import com.github.javaparser.ast.expr.ThisExpr;
import com.github.javaparser.ast.nodeTypes.NodeWithModifiers;
import com.github.javaparser.ast.type.ArrayType;
import com.github.javaparser.ast.type.ClassOrInterfaceType;
import com.github.javaparser.ast.type.PrimitiveType;
import com.github.javaparser.ast.type.Type;
import com.tngtech.archunit.core.domain.JavaClass;

/**
 * Indexes source method declarations by package and source filename.
 */
final class SourceCatalog {
  private final Map<String, SourceFile> filesByKey;

  private SourceCatalog(Map<String, SourceFile> filesByKey) {
    this.filesByKey = Map.copyOf(filesByKey);
  }

  static SourceCatalog load(List<Path> sourceRoots) throws IOException {
    Map<String, SourceFile> files = new HashMap<>();
    JavaParser parser = new JavaParser(new ParserConfiguration().setLanguageLevel(LanguageLevel.JAVA_25));

    for(Path sourceRoot : sourceRoots) {
      if(!Files.exists(sourceRoot)) {
        throw new IOException("Source root does not exist: " + sourceRoot);
      }

      List<Path> javaFiles;

      try(Stream<Path> stream = Files.walk(sourceRoot)) {
        javaFiles = stream.filter(Files::isRegularFile).filter(path -> path.toString().endsWith(".java")).toList();
      }

      for(Path javaFile : javaFiles) {
        ParseResult<CompilationUnit> result = parser.parse(javaFile);

        if(!result.isSuccessful() || result.getResult().isEmpty()) {
          throw new IOException("Cannot parse " + javaFile + ": " + result.getProblems());
        }

        CompilationUnit unit = result.getResult().get();
        String packageName = unit.getPackageDeclaration().map(declaration -> declaration.getNameAsString()).orElse("");
        String key = (packageName.isEmpty() ? "" : packageName.replace('.', '/') + "/") + javaFile.getFileName();

        files.putIfAbsent(key, build(javaFile, unit));
      }
    }

    return new SourceCatalog(files);
  }

  SourceFile fileFor(JavaClass javaClass) {
    String fileName = javaClass.getSourceCodeLocation().getSourceFileName();
    String packageName = javaClass.getPackageName();
    String key = (packageName.isEmpty() ? "" : packageName.replace('.', '/') + "/") + fileName;

    return filesByKey.get(key);
  }

  private static SourceFile build(Path path, CompilationUnit unit) {
    List<SourceMethod> methods = new ArrayList<>();
    Map<String, List<SourceMethod>> methodsByType = new HashMap<>();

    for(MethodDeclaration declaration : unit.findAll(MethodDeclaration.class)) {
      TypeDeclaration<?> owner = immediateEnclosingType(declaration);
      String ownerName = owner == null ? "" : binaryTypeName(unit, owner);
      SourceMethod method = sourceMethod(path, ownerName, declaration, isInterface(owner));

      methods.add(method);

      if(!ownerName.isEmpty()) {
        methodsByType.computeIfAbsent(ownerName, ignored -> new ArrayList<>()).add(method);
      }
    }

    for(ConstructorDeclaration declaration : unit.findAll(ConstructorDeclaration.class)) {
      TypeDeclaration<?> owner = immediateEnclosingType(declaration);
      String ownerName = owner == null ? "" : binaryTypeName(unit, owner);
      SourceMethod method = sourceMethod(path, ownerName, declaration);

      methods.add(method);

      if(!ownerName.isEmpty()) {
        methodsByType.computeIfAbsent(ownerName, ignored -> new ArrayList<>()).add(method);
      }
    }

    List<SourceFile.SourceCall> calls = new ArrayList<>();

    for(MethodCallExpr call : unit.findAll(MethodCallExpr.class)) {
      int line = call.getBegin().map(position -> position.line).orElse(0);
      Position namePosition = call.getName().getBegin().orElse(null);
      SourceFile.ReceiverKind receiver;
      String scopeName = "";

      if(call.getScope().isEmpty()) {
        receiver = SourceFile.ReceiverKind.LEXICAL;
      }
      else if(call.getScope().get() instanceof ThisExpr thisExpression) {
        receiver = SourceFile.ReceiverKind.THIS;
        scopeName = thisExpression.getTypeName().map(name -> name.asString()).orElse("");
      }
      else if(call.getScope().get() instanceof NameExpr nameExpression) {
        receiver = SourceFile.ReceiverKind.NAME;
        scopeName = nameExpression.getNameAsString();
      }
      else {
        receiver = SourceFile.ReceiverKind.OTHER;
      }

      calls.add(new SourceFile.SourceCall(call.getNameAsString(), line, receiver, scopeName));

      if(namePosition != null && namePosition.line != line) {
        calls.add(new SourceFile.SourceCall(call.getNameAsString(), namePosition.line, receiver, scopeName));
      }
    }

    return new SourceFile(path, methods, methodsByType, calls);
  }

  private static SourceMethod sourceMethod(Path path, String ownerName, MethodDeclaration declaration, boolean interfaceType) {
    Position begin = declaration.getName().getBegin().orElseThrow();
    int endLine = declaration.getEnd().map(position -> position.line).orElse(begin.line);

    return new SourceMethod(
      path,
      ownerName,
      declaration.getNameAsString(),
      parameterTypes(declaration.getParameters()),
      begin.line,
      begin.column,
      endLine,
      false,
      isApiVisible(declaration, interfaceType),
      hasModifier(declaration, Modifier.Keyword.STATIC)
    );
  }

  private static SourceMethod sourceMethod(Path path, String ownerName, ConstructorDeclaration declaration) {
    Position begin = declaration.getName().getBegin().orElseThrow();
    int endLine = declaration.getEnd().map(position -> position.line).orElse(begin.line);

    return new SourceMethod(
      path,
      ownerName,
      declaration.getNameAsString(),
      parameterTypes(declaration.getParameters()),
      begin.line,
      begin.column,
      endLine,
      true,
      isApiVisible(declaration, false),
      false
    );
  }

  private static boolean isInterface(TypeDeclaration<?> owner) {
    return owner instanceof ClassOrInterfaceDeclaration declaration && declaration.isInterface()
      || owner instanceof AnnotationDeclaration;
  }

  private static boolean isApiVisible(NodeWithModifiers<?> declaration, boolean interfaceType) {
    if(hasModifier(declaration, Modifier.Keyword.PRIVATE)) {
      return false;
    }

    return hasModifier(declaration, Modifier.Keyword.PUBLIC) || hasModifier(declaration, Modifier.Keyword.PROTECTED)
      || interfaceType;
  }

  private static boolean hasModifier(NodeWithModifiers<?> declaration, Modifier.Keyword keyword) {
    return declaration.getModifiers().stream().anyMatch(modifier -> modifier.getKeyword() == keyword);
  }

  private static List<String> parameterTypes(NodeList<Parameter> parameters) {
    List<String> result = new ArrayList<>();

    for(Parameter parameter : parameters) {
      String type = normalizeType(parameter.getType());

      if(parameter.isVarArgs()) {
        type += "[]";
      }

      result.add(type);
    }

    return List.copyOf(result);
  }

  private static String normalizeType(Type type) {
    if(type instanceof ClassOrInterfaceType classType) {
      return classType.getNameAsString();
    }

    if(type instanceof PrimitiveType primitiveType) {
      return primitiveType.asString();
    }

    if(type instanceof ArrayType arrayType) {
      return normalizeType(arrayType.getComponentType()) + "[]";
    }

    return type.asString();
  }

  private static TypeDeclaration<?> immediateEnclosingType(Node node) {
    Node current = node.getParentNode().orElse(null);

    while(current != null) {
      if(current instanceof ObjectCreationExpr || current instanceof EnumConstantDeclaration) {
        return null;
      }

      if(current instanceof TypeDeclaration<?> type) {
        return type;
      }

      current = current.getParentNode().orElse(null);
    }

    return null;
  }

  private static String binaryTypeName(CompilationUnit unit, TypeDeclaration<?> type) {
    Deque<String> names = new ArrayDeque<>();
    Node current = type;

    while(current != null) {
      if(current instanceof TypeDeclaration<?> declaration) {
        names.addFirst(declaration.getNameAsString());
      }

      current = current.getParentNode().orElse(null);
    }

    String packageName = unit.getPackageDeclaration().map(declaration -> declaration.getNameAsString()).orElse("");
    String typeName = String.join("$", names);

    return packageName.isEmpty() ? typeName : packageName + "." + typeName;
  }
}
