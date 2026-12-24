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

import java.lang.reflect.Modifier;

import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

/**
 * Architecture trait forbidding public concrete classes from publicly
 * implementing public non-sealed interfaces declared in the same package.
 */
public interface NoPublicInterfaceImplementations {
  private static ArchCondition<JavaClass> publiclyImplementInterfacesInSamePackage() {
    return new ArchCondition<>("publicly implement public non-sealed interfaces that reside in same package") {
      @Override
      public void check(JavaClass cls, ConditionEvents events) {
        int modifiers = cls.reflect().getModifiers();

        if(!Modifier.isPublic(modifiers) || Modifier.isAbstract(modifiers)) {
          return;
        }

        for(JavaClass iface : cls.getAllRawInterfaces()) {
          boolean isViolation = iface.getPackage().equals(cls.getPackage())
            && Modifier.isPublic(iface.reflect().getModifiers())
            && !iface.reflect().isSealed();

          String message = cls.getDescription() + " is public and not abstract and implements public non-sealed <"
            + iface.getFullName() + "> in same package";

          events.add(new SimpleConditionEvent(iface, isViolation, message));
        }
      }
    };
  }

  /**
   * Checks that public concrete classes do not publicly implement public
   * non-sealed interfaces declared in the same package.
   *
   * @param classes the classes to analyze
   */
  @ArchTest
  default void noClassesShouldPubliclyImplementPublicInterfaceInSamePackage(JavaClasses classes) {
    noClasses().should(publiclyImplementInterfacesInSamePackage()).check(classes);
  }
}
