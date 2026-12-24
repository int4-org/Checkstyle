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
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.domain.JavaCodeUnit;
import com.tngtech.archunit.core.domain.JavaConstructor;
import com.tngtech.archunit.core.domain.JavaConstructorCall;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaMethodCall;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.core.importer.ClassFileImporter;

/**
 * Method order analyzer using the tiered ordering rules:
 * <ul>
 *   <li>abstract methods follow callee-before-caller;</li>
 *   <li>creation methods (constructors and static factories returning the
 *       scanned type) form the highest tier;</li>
 *   <li>public and protected methods form the API tier;</li>
 *   <li>package-private and private methods form the internal tier;</li>
 *   <li>within a tier and from a higher tier to a lower tier, callers precede
 *       callees;</li>
 *   <li>lower tier callers calling higher tier methods impose no ordering.</li>
 * </ul>
 */
public final class TieredMethodOrderAnalyzer {
  private static final int INTERNAL_TIER = 0;
  private static final int API_TIER = 1;
  private static final int CREATION_TIER = 2;

  private final boolean exemptOverrideTargets;

  /**
   * Constructs an analyzer without override target exemptions.
   */
  public TieredMethodOrderAnalyzer() {
    this(false);
  }

  /**
   * Constructs an analyzer.
   *
   * @param exemptOverrideTargets whether calls to actual override targets are exempt from ordering
   */
  public TieredMethodOrderAnalyzer(boolean exemptOverrideTargets) {
    this.exemptOverrideTargets = exemptOverrideTargets;
  }

  /**
   * Analyzes the compiled classes in the given class roots against the source
   * files in the given source roots.
   *
   * @param classRoots directories or jars containing compiled classes
   * @param sourceRoots directories containing Java source files
   * @return the method order violations, never {@code null}
   * @throws IOException if a source root cannot be read or parsed
   */
  public List<MethodOrderViolation> analyze(List<Path> classRoots, List<Path> sourceRoots) throws IOException {
    SourceCatalog catalog = SourceCatalog.load(sourceRoots);
    JavaClasses classes = new ClassFileImporter().importPaths(classRoots);

    return analyze(classes, catalog);
  }

  /**
   * Analyzes the compiled classes in the given packages from the current
   * classpath against the source files in the given source roots.
   *
   * @param packageNames the packages to import, including subpackages
   * @param sourceRoots directories containing Java source files
   * @return the method order violations, never {@code null}
   * @throws IOException if a source root cannot be read or parsed
   */
  public List<MethodOrderViolation> analyzePackages(List<String> packageNames, List<Path> sourceRoots) throws IOException {
    SourceCatalog catalog = SourceCatalog.load(sourceRoots);
    JavaClasses classes = new ClassFileImporter().importPackages(packageNames.toArray(String[]::new));

    return analyze(classes, catalog);
  }

  private List<MethodOrderViolation> analyze(JavaClasses classes, SourceCatalog catalog) {
    List<MethodOrderViolation> violations = new ArrayList<>();
    Set<String> reported = new HashSet<>();
    Map<JavaCodeUnit, Optional<SourceMethod>> originSources = new HashMap<>();
    Map<JavaCodeUnit, Optional<SourceMethod>> targetSources = new HashMap<>();
    Map<JavaMethod, Boolean> overrides = new HashMap<>();

    for(JavaClass javaClass : classes) {
      SourceFile classFile = catalog.fileFor(javaClass);

      if(classFile == null) {
        continue;
      }

      for(JavaMethod method : javaClass.getMethods()) {
        checkCodeUnit(method, catalog, originSources, targetSources, overrides, violations, reported);
      }

      for(JavaConstructor constructor : javaClass.getConstructors()) {
        checkCodeUnit(constructor, catalog, originSources, targetSources, overrides, violations, reported);
      }
    }

    violations.sort(Comparator.comparing((MethodOrderViolation violation) -> violation.sourceFile().toString())
      .thenComparingInt(MethodOrderViolation::line)
      .thenComparing(MethodOrderViolation::targetType)
      .thenComparing(MethodOrderViolation::targetMethod));

    return violations;
  }

  private void checkCodeUnit(JavaCodeUnit origin, SourceCatalog catalog,
    Map<JavaCodeUnit, Optional<SourceMethod>> originSources,
    Map<JavaCodeUnit, Optional<SourceMethod>> targetSources,
    Map<JavaMethod, Boolean> overrides,
    List<MethodOrderViolation> violations, Set<String> reported) {

    List<ResolvedCall> calls = new ArrayList<>();

    for(JavaMethodCall call : origin.getMethodCallsFromSelf()) {
      JavaCodeUnit target = call.getTarget().resolveMember().map(method -> (JavaCodeUnit)method).orElse(null);

      calls.add(new ResolvedCall(call.getName(), call.getLineNumber(), call.isDeclaredInLambda(), target, true));
    }

    for(JavaConstructorCall call : origin.getConstructorCallsFromSelf()) {
      JavaCodeUnit target = call.getTarget().resolveMember().map(constructor -> (JavaCodeUnit)constructor).orElse(null);

      calls.add(new ResolvedCall(call.getName(), call.getLineNumber(), call.isDeclaredInLambda(), target, false));
    }

    if(calls.isEmpty()) {
      return;
    }

    JavaClass callerType = origin.getOwner();
    SourceFile callerFile = catalog.fileFor(callerType);

    if(callerFile == null) {
      return;
    }

    SourceMethod originSource = originSources.computeIfAbsent(origin,
      key -> Optional.ofNullable(sourceMethodForOrigin(key, callerFile))).orElse(null);

    calls.sort(Comparator.comparingInt(ResolvedCall::line).thenComparing(ResolvedCall::name));

    for(ResolvedCall call : calls) {
      SourceMethod caller = originSource;

      if(call.declaredInLambda() || caller == null) {
        SourceMethod byLine = callerFile.findInnermostMethod(call.line());

        if(byLine != null) {
          caller = byLine;
        }
      }

      if(caller == null || call.target() == null) {
        continue;
      }

      JavaCodeUnit target = call.target();
      JavaClass targetType = target.getOwner();
      boolean sameType = callerType.getName().equals(targetType.getName());

      if(!sameType && !(isLocalOrAnonymous(callerType) && isEnclosingOf(targetType, callerType))) {
        continue;
      }

      if(call.methodCall() && !callerFile.isCheckedCall(call.name(), call.line(), targetType)) {
        continue;
      }

      SourceFile targetFile = catalog.fileFor(targetType);

      if(targetFile == null) {
        continue;
      }

      SourceMethod targetSource = targetSources.computeIfAbsent(target,
        key -> Optional.ofNullable(sourceMethodForTarget(key, targetFile))).orElse(null);

      if(targetSource == null || caller.sameDeclaration(targetSource)) {
        continue;
      }

      if(exemptOverrideTargets && target instanceof JavaMethod targetMethod && isOverride(targetMethod, overrides)) {
        continue;
      }

      boolean abstractTarget = target instanceof JavaMethod targetMethod && targetMethod.getModifiers().contains(JavaModifier.ABSTRACT);
      int callerTier = tier(callerType, origin);
      int targetTier = tier(targetType, target);
      boolean interfaceMethodOrder = targetType.isInterface()
        && target instanceof JavaMethod
        && callerTier != CREATION_TIER
        && targetTier != CREATION_TIER;

      if(abstractTarget || interfaceMethodOrder) {
        if(!targetSource.isBefore(caller)) {
          report(callerFile, callerType, caller, targetType, targetSource, call.line(), true, abstractTarget, violations, reported);
        }

        continue;
      }

      if(callerTier < targetTier || !targetSource.isBefore(caller)) {
        continue;
      }

      report(callerFile, callerType, caller, targetType, targetSource, call.line(), false, false, violations, reported);
    }
  }

  private static void report(SourceFile callerFile, JavaClass callerType, SourceMethod caller, JavaClass targetType,
    SourceMethod targetSource, int callLine, boolean targetBeforeCaller, boolean abstractTarget,
    List<MethodOrderViolation> violations, Set<String> reported) {

    String key = callerType.getName() + ":" + caller.line() + ":" + caller.column() + "->" + targetType.getName()
      + ":" + targetSource.line() + ":" + targetSource.column();

    if(reported.add(key)) {
      violations.add(new MethodOrderViolation(
        callerFile.path(),
        callLine,
        callerType.getName(),
        caller.name(),
        targetType.getName(),
        targetSource.name(),
        targetSource.line(),
        targetBeforeCaller,
        abstractTarget
      ));
    }
  }

  private static int tier(JavaClass type, JavaCodeUnit codeUnit) {
    if(!isApiType(type)) {
      return INTERNAL_TIER;
    }

    if(codeUnit instanceof JavaConstructor) {
      return CREATION_TIER;
    }

    if(codeUnit instanceof JavaMethod method) {
      Set<JavaModifier> modifiers = method.getModifiers();

      if(modifiers.contains(JavaModifier.STATIC) && returnsScannedType(method, type)) {
        return CREATION_TIER;
      }

      if(modifiers.contains(JavaModifier.PUBLIC) || modifiers.contains(JavaModifier.PROTECTED)) {
        return API_TIER;
      }
    }

    return INTERNAL_TIER;
  }

  private static boolean returnsScannedType(JavaMethod method, JavaClass owner) {
    JavaClass returnType = method.getRawReturnType();

    return !returnType.isPrimitive() && returnType.isAssignableTo(owner.getName());
  }

  private static SourceMethod sourceMethodForOrigin(JavaCodeUnit origin, SourceFile file) {
    int line = origin.getSourceCodeLocation().getLineNumber();
    boolean constructor = origin instanceof JavaConstructor;
    List<String> parameterTypes = rawParameterTypes(origin);

    if(line > 0) {
      SourceMethod method = file.findConcrete(constructor, origin.getName(), parameterTypes, line);

      if(method != null) {
        return method;
      }

      if(!constructor) {
        return file.findInnermostMethod(line);
      }
    }

    if(constructor) {
      return file.findConstructorByTypeAndSignature(origin.getOwner().getName(), parameterTypes);
    }

    return null;
  }

  private static SourceMethod sourceMethodForTarget(JavaCodeUnit target, SourceFile file) {
    int line = target.getSourceCodeLocation().getLineNumber();
    boolean constructor = target instanceof JavaConstructor;
    List<String> parameterTypes = rawParameterTypes(target);

    if(line > 0) {
      SourceMethod method = file.findConcrete(constructor, target.getName(), parameterTypes, line);

      if(method != null) {
        return method;
      }
    }

    if(constructor) {
      return file.findConstructorByTypeAndSignature(target.getOwner().getName(), parameterTypes);
    }

    return file.findByTypeAndSignature(target.getOwner().getName(), target.getName(), parameterTypes);
  }

  private static List<String> rawParameterTypes(JavaCodeUnit codeUnit) {
    return codeUnit.getRawParameterTypes().stream().map(TieredMethodOrderAnalyzer::runtimeTypeName).toList();
  }

  private static String runtimeTypeName(JavaClass type) {
    String name = type.getName();

    if(name.startsWith("[")) {
      int dimensions = 0;

      while(dimensions < name.length() && name.charAt(dimensions) == '[') {
        dimensions++;
      }

      char descriptor = name.charAt(dimensions);
      String base = descriptor == 'L'
        ? SourceFile.simpleName(name.substring(dimensions + 1, name.length() - 1))
        : switch(descriptor) {
          case 'Z' -> "boolean";
          case 'B' -> "byte";
          case 'C' -> "char";
          case 'S' -> "short";
          case 'I' -> "int";
          case 'J' -> "long";
          case 'F' -> "float";
          case 'D' -> "double";
          default -> String.valueOf(descriptor);
        };

      return base + "[]".repeat(dimensions);
    }

    return SourceFile.simpleName(name);
  }

  private static boolean isOverride(JavaMethod method, Map<JavaMethod, Boolean> overrides) {
    return overrides.computeIfAbsent(method, TieredMethodOrderAnalyzer::computeOverride);
  }

  private static boolean computeOverride(JavaMethod method) {
    Set<JavaModifier> modifiers = method.getModifiers();

    if(modifiers.contains(JavaModifier.STATIC) || modifiers.contains(JavaModifier.PRIVATE)) {
      return false;
    }

    if(isObjectMethod(method)) {
      return true;
    }

    String ownerName = method.getOwner().getName();
    List<String> parameters = rawParameterTypes(method);

    for(JavaClass superType : method.getOwner().getAllClassesSelfIsAssignableTo()) {
      if(superType.getName().equals(ownerName)) {
        continue;
      }

      for(JavaMethod candidate : superType.getMethods()) {
        if(candidate.getName().equals(method.getName()) && rawParameterTypes(candidate).equals(parameters)) {
          return true;
        }
      }
    }

    return false;
  }

  private static boolean isObjectMethod(JavaMethod method) {
    List<String> parameters = rawParameterTypes(method);

    return method.getName().equals("toString") && parameters.isEmpty()
      || method.getName().equals("hashCode") && parameters.isEmpty()
      || method.getName().equals("equals") && parameters.equals(List.of("Object"));
  }

  private static boolean isApiType(JavaClass type) {
    if(isLocalOrAnonymous(type)) {
      return false;
    }

    return type.getEnclosingClass().map(TieredMethodOrderAnalyzer::isApiType).orElse(true);
  }

  private static boolean isLocalOrAnonymous(JavaClass type) {
    if(type.getEnclosingCodeUnit().isPresent()) {
      return true;
    }

    String name = type.getName();
    int dollar = name.lastIndexOf('$');

    return dollar >= 0 && dollar + 1 < name.length() && Character.isDigit(name.charAt(dollar + 1));
  }

  private static boolean isEnclosingOf(JavaClass targetType, JavaClass callerType) {
    for(JavaClass current = callerType.getEnclosingClass().orElse(null); current != null; current = current.getEnclosingClass().orElse(null)) {
      if(current.getName().equals(targetType.getName())) {
        return true;
      }
    }

    return false;
  }

  private record ResolvedCall(String name, int line, boolean declaredInLambda, JavaCodeUnit target, boolean methodCall) {}

  /**
   * Runs the analyzer from the command line.
   *
   * @param args command line arguments
   * @throws Exception if analysis fails
   */
  public static void main(String[] args) throws Exception {
    List<Path> classRoots = new ArrayList<>();
    List<Path> sourceRoots = new ArrayList<>();
    boolean exemptOverrideTargets = false;

    for(int i = 0; i < args.length; i++) {
      if("--classes".equals(args[i]) && i + 1 < args.length) {
        classRoots.add(Path.of(args[++i]));
      }
      else if("--sources".equals(args[i]) && i + 1 < args.length) {
        sourceRoots.add(Path.of(args[++i]));
      }
      else if("--exempt-override-targets".equals(args[i])) {
        exemptOverrideTargets = true;
      }
      else {
        System.err.println("Usage: TieredMethodOrderAnalyzer --classes <dir> --sources <dir> [--exempt-override-targets]");
        System.exit(2);

        return;
      }
    }

    if(classRoots.isEmpty() || sourceRoots.isEmpty()) {
      System.err.println("Usage: TieredMethodOrderAnalyzer --classes <dir> --sources <dir> [--exempt-override-targets]");
      System.exit(2);

      return;
    }

    List<MethodOrderViolation> violations = new TieredMethodOrderAnalyzer(exemptOverrideTargets).analyze(classRoots, sourceRoots);

    for(MethodOrderViolation violation : violations) {
      System.out.println(violation);
    }

    System.out.println("Method order violations: " + violations.size());
    System.exit(violations.isEmpty() ? 0 : 1);
  }
}
