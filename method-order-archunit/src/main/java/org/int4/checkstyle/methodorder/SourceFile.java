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

import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.tngtech.archunit.core.domain.JavaClass;

/**
 * Source method declarations and call receivers indexed from a single Java source file.
 */
final class SourceFile {
  private final Path path;
  private final List<SourceMethod> methods;
  private final Map<String, List<SourceMethod>> methodsByType;
  private final List<SourceCall> calls;

  SourceFile(Path path, List<SourceMethod> methods, Map<String, List<SourceMethod>> methodsByType, List<SourceCall> calls) {
    this.path = path;
    this.methods = List.copyOf(methods);
    this.methodsByType = Map.copyOf(methodsByType);
    this.calls = List.copyOf(calls);
  }

  Path path() {
    return path;
  }

  boolean isCheckedCall(String name, int lineNumber, JavaClass targetType) {
    List<SourceCall> matches = calls.stream()
      .filter(call -> call.line() == lineNumber && call.name().equals(name))
      .toList();

    if(matches.isEmpty()) {
      return true;
    }

    Set<String> typeNames = new HashSet<>();

    typeNames.add(targetType.getSimpleName());
    typeNames.add(simpleName(targetType.getName()));

    for(SourceCall call : matches) {
      if(call.receiver() == ReceiverKind.LEXICAL) {
        return true;
      }

      if(call.receiver() == ReceiverKind.THIS && (call.scopeName().isEmpty() || typeNames.contains(call.scopeName()))) {
        return true;
      }

      if(call.receiver() == ReceiverKind.NAME && typeNames.contains(call.scopeName())) {
        return true;
      }
    }

    return false;
  }

  enum ReceiverKind {
    LEXICAL,
    THIS,
    NAME,
    OTHER
  }

  record SourceCall(String name, int line, ReceiverKind receiver, String scopeName) {
  }

  SourceMethod findConcrete(boolean constructor, String name, List<String> parameterTypes, int lineNumber) {
    List<SourceMethod> candidates = methods.stream()
      .filter(method -> method.constructor() == constructor)
      .filter(method -> constructor || method.name().equals(name))
      .filter(method -> method.parameterCount() == parameterTypes.size() && method.containsLine(lineNumber))
      .sorted(Comparator.comparingInt(method -> method.endLine() - method.line()))
      .toList();

    return choose(candidates, parameterTypes);
  }

  SourceMethod findInnermostMethod(int lineNumber) {
    return methods.stream()
      .filter(method -> method.containsLine(lineNumber))
      .min(Comparator.comparingInt(method -> method.endLine() - method.line()))
      .orElse(null);
  }

  SourceMethod findByTypeAndSignature(String ownerName, String name, List<String> parameterTypes) {
    List<SourceMethod> typeMethods = methodsByType.get(ownerName);

    if(typeMethods == null) {
      return null;
    }

    List<SourceMethod> candidates = typeMethods.stream()
      .filter(method -> !method.constructor())
      .filter(method -> method.name().equals(name) && method.parameterCount() == parameterTypes.size())
      .toList();

    return choose(candidates, parameterTypes);
  }

  SourceMethod findConstructorByTypeAndSignature(String ownerName, List<String> parameterTypes) {
    List<SourceMethod> typeMethods = methodsByType.get(ownerName);

    if(typeMethods == null) {
      return null;
    }

    List<SourceMethod> candidates = typeMethods.stream()
      .filter(SourceMethod::constructor)
      .filter(method -> method.parameterCount() == parameterTypes.size())
      .toList();

    return choose(candidates, parameterTypes);
  }

  private static SourceMethod choose(List<SourceMethod> candidates, List<String> parameterTypes) {
    if(candidates.isEmpty()) {
      return null;
    }

    if(candidates.size() == 1) {
      return candidates.get(0);
    }

    for(SourceMethod candidate : candidates) {
      if(typesMatch(candidate.parameterTypes(), parameterTypes)) {
        return candidate;
      }
    }

    return candidates.get(0);
  }

  static boolean typesMatch(List<String> sourceTypes, List<String> runtimeTypes) {
    if(sourceTypes.size() != runtimeTypes.size()) {
      return false;
    }

    for(int i = 0; i < sourceTypes.size(); i++) {
      if(!simpleName(sourceTypes.get(i)).equals(simpleName(runtimeTypes.get(i)))) {
        return false;
      }
    }

    return true;
  }

  static String simpleName(String type) {
    int arrayStart = type.indexOf('[');
    String suffix = arrayStart >= 0 ? type.substring(arrayStart) : "";
    String base = arrayStart >= 0 ? type.substring(0, arrayStart) : type;
    int separator = Math.max(base.lastIndexOf('.'), base.lastIndexOf('$'));

    if(separator >= 0) {
      base = base.substring(separator + 1);
    }

    return base + suffix;
  }
}
