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

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;

/**
 * Architecture trait verifying that the annotated test analyzes the package
 * it resides in.
 */
public interface VerifyAnalyzedPackage {

  /**
   * Verifies that the test's {@code @AnalyzeClasses} configuration resolves
   * to the package containing the test class and that classes were analyzed.
   *
   * @param classes the classes imported by ArchUnit
   */
  @ArchTest
  default void shouldAnalyzeOwnPackage(JavaClasses classes) {
    Class<?> testClass = getClass();
    AnalyzeClasses config = testClass.getAnnotation(AnalyzeClasses.class);

    if(config == null) {
      throw new AssertionError(testClass.getName() + " is not annotated with @AnalyzeClasses");
    }

    Set<String> configuredPackages = new HashSet<>(Arrays.asList(config.packages()));

    for(Class<?> root : config.packagesOf()) {
      configuredPackages.add(root.getPackageName());
    }

    if(!configuredPackages.equals(Set.of(testClass.getPackageName()))) {
      throw new AssertionError(
        "@AnalyzeClasses on " + testClass.getName() + " analyzes " + configuredPackages
          + " instead of " + Set.of(testClass.getPackageName())
      );
    }

    if(classes.isEmpty()) {
      throw new AssertionError("@AnalyzeClasses on " + testClass.getName() + " analyzed no classes");
    }
  }
}
