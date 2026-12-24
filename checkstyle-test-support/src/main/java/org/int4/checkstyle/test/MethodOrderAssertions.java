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

package org.int4.checkstyle.test;

import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.int4.checkstyle.methodorder.MethodOrderViolation;
import org.int4.checkstyle.methodorder.TieredMethodOrderAnalyzer;

/**
 * Assertions and discovery helpers for tiered method order tests.
 */
public final class MethodOrderAssertions {

  /**
   * Analyzes the package of the given test class in its module and fails if
   * any tiered method order violations are found.
   *
   * @param testClass the test class whose package and module should be analyzed
   * @throws IOException if the module's source files cannot be read or parsed
   * @throws IllegalStateException if the module root or package source directory cannot be found
   * @throws NullPointerException if {@code testClass} is {@code null}
   */
  public static void assertMethodOrder(Class<?> testClass) throws IOException {
    String packageName = testClass.getPackageName();

    if(packageName.isEmpty()) {
      throw new IllegalStateException("Cannot analyze classes in the default package: " + testClass.getName());
    }

    Path moduleRoot = moduleRoot(testClass, packageName);
    Path mainSources = moduleRoot.resolve("src/main/java");
    Path testSources = moduleRoot.resolve("src/test/java");
    List<Path> sourceRoots = List.of(mainSources, testSources);

    assertSourceRoots(sourceRoots);

    List<MethodOrderViolation> violations = new TieredMethodOrderAnalyzer().analyzePackages(List.of(packageName), sourceRoots);

    if(!violations.isEmpty()) {
      throw new AssertionError("Method order violations:\n" + MethodOrderViolation.formatAll(violations));
    }
  }

  private static Path moduleRoot(Class<?> testClass, String packageName) throws IOException {
    Path packagePath = Path.of(packageName.replace('.', '/'));

    for(Path start : searchStarts(testClass)) {
      for(Path current = start; current != null; current = current.getParent()) {
        if(looksLikeModule(current, packagePath)) {
          return current;
        }
      }

      Path child = findModuleUnder(start, packagePath);

      if(child != null) {
        return child;
      }
    }

    throw new IllegalStateException(
      "Cannot locate module root for package " + packageName + " starting from " + searchStarts(testClass)
    );
  }

  private static List<Path> searchStarts(Class<?> testClass) {
    List<Path> starts = new ArrayList<>();

    try {
      URL location = testClass.getProtectionDomain().getCodeSource().getLocation();

      if(location != null) {
        Path path = Path.of(location.toURI());

        starts.add(Files.isDirectory(path) ? path : path.getParent());
      }
    }
    catch(URISyntaxException e) {
      throw new IllegalStateException("Invalid code source location for " + testClass.getName(), e);
    }

    starts.add(Path.of(System.getProperty("user.dir")).toAbsolutePath());

    String configured = System.getProperty("methodOrder.projectDir");

    if(configured != null) {
      starts.add(Path.of(configured).toAbsolutePath());
    }

    return starts;
  }

  private static Path findModuleUnder(Path directory, Path packagePath) throws IOException {
    if(!Files.isDirectory(directory)) {
      return null;
    }

    try(Stream<Path> children = Files.list(directory)) {
      for(Path child : children.filter(Files::isDirectory).toList()) {
        if(looksLikeModule(child, packagePath)) {
          return child;
        }
      }
    }

    return null;
  }

  private static boolean looksLikeModule(Path directory, Path packagePath) {
    return Files.isRegularFile(directory.resolve("pom.xml"))
      && (Files.isDirectory(directory.resolve("src/main/java").resolve(packagePath))
        || Files.isDirectory(directory.resolve("src/test/java").resolve(packagePath)));
  }

  private static void assertSourceRoots(List<Path> sourceRoots) {
    for(Path sourceRoot : sourceRoots) {
      if(!Files.isDirectory(sourceRoot)) {
        throw new IllegalStateException("Missing source root: " + sourceRoot);
      }
    }
  }

  private MethodOrderAssertions() {}
}
