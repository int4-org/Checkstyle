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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.puppycrawl.tools.checkstyle.Checker;
import com.puppycrawl.tools.checkstyle.DefaultConfiguration;
import com.puppycrawl.tools.checkstyle.api.AuditEvent;
import com.puppycrawl.tools.checkstyle.api.AuditListener;
import com.puppycrawl.tools.checkstyle.api.CheckstyleException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

class MethodOrderCheckTest {
  @TempDir
  Path tempDir;

  @Test
  void shouldAcceptHighLevelMethodsFirst() throws Exception {
    assertThat(validate(
      """
      class Test {
        void top() {
          middle();
        }
        void middle() {
          low();
        }
        void low() {
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldRejectCallerDeclaredAfterCallee() throws Exception {
    assertThat(validate(
      """
      class Test {
        void low() {
        }
        void top() {
          low();
        }
      }
      """
    )).containsExactly("4: method.order");
  }

  @Test
  void shouldCheckThisAndTypeNameQualifiedCalls() throws Exception {
    assertThat(validate(
      """
      class Test {
        void low() {
        }
        void top() {
          this.low();
        }
      }
      """
    )).containsExactly("4: method.order");

    assertThat(validate(
      """
      class Test {
        static void low() {
        }
        static void top() {
          Test.low();
        }
      }
      """
    )).containsExactly("4: method.order");
  }

  @Test
  void shouldResolveOverloadsByArgumentCount() throws Exception {
    assertThat(validate(
      """
      class Test {
        void low() {
        }
        void top() {
          low(1);
        }
        void low(int x) {
        }
      }
      """
    )).isEmpty();

    assertThat(validate(
      """
      class Test {
        void low() {
        }
        void top() {
          low();
        }
        void low(int x) {
        }
      }
      """
    )).containsExactly("4: method.order");
  }

  @Test
  void shouldIgnoreRecursiveCalls() throws Exception {
    assertThat(validate(
      """
      class Test {
        void top(int x) {
          if(x > 0) {
            top(x - 1);
          }
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldIgnoreCallsOnOtherReceivers() throws Exception {
    assertThat(validate(
      """
      class Test {
        void low() {
        }
        void top() {
          other.low();
          new Test().low();
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldCheckCallsFromNestedAndAnonymousTypesToOuterType() throws Exception {
    assertThat(validate(
      """
      class Test {
        void low() {
        }
        void top() {
          class Local {
            void nested() {
              low();
            }
          }
          Object o = new Object() {
            void anonymous() {
              low();
            }
          };
        }
      }
      """
    ))
    .containsExactly(
      "6: method.order",
      "11: method.order"
    );
  }

  @Test
  void shouldAcceptNestedAndAnonymousTypeCallsToLaterOuterMethods() throws Exception {
    assertThat(validate(
      """
      class Test {
        void top() {
          class Local {
            void nested() {
              low();
            }
          }
          Object o = new Object() {
            void anonymous() {
              low();
            }
          };
        }
        void low() {
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldCheckExplicitCallsFromLocalTypesToOuterType() throws Exception {
    assertThat(validate(
      """
      class Test {
        void low() {
        }
        static void staticLow() {
        }
        void method() {
          class Local {
            void nested() {
              Test.this.low();
              Test.staticLow();
            }
          }
        }
      }
      """
    ))
    .containsExactly(
      "8: method.order",
      "8: method.order"
    );
  }

  @Test
  void shouldIgnoreCallsToMoreVisibleMethods() throws Exception {
    assertThat(validate(
      """
      class Test {
        public void getValue() {
        }
        protected void getProtected() {
        }
        void packageMethod() {
          getValue();
          getProtected();
        }
        private void privateMethod() {
          getValue();
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldCheckCallsToLessVisibleMethods() throws Exception {
    assertThat(validate(
      """
      class Test {
        private void low() {
        }
        public void top() {
          low();
        }
      }
      """
    )).containsExactly("4: method.order");
  }

  @Test
  void shouldCheckCallsWithinApiVisibilityLevel() throws Exception {
    assertThat(validate(
      """
      class Test {
        public void getValue() {
        }
        protected void top() {
          getValue();
        }
      }
      """
    )).containsExactly("4: method.order");
  }

  @Test
  void shouldIgnoreCallsFromAnonymousTypeToEnclosingApiMethod() throws Exception {
    assertThat(validate(
      """
      class Test {
        public void requestLayout() {
        }
        Object property() {
          return new Object() {
            public void invalidated() {
              requestLayout();
            }
          };
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldCheckCallsFromAnonymousTypeToEnclosingInternalMethod() throws Exception {
    assertThat(validate(
      """
      class Test {
        void low() {
        }
        Object property() {
          return new Object() {
            public void invalidated() {
              low();
            }
          };
        }
      }
      """
    )).containsExactly("6: method.order");
  }

  @Test
  void shouldIgnoreCallsFromNestedClassToOuterType() throws Exception {
    assertThat(validate(
      """
      class Test {
        static void low() {
        }
        static class Nested {
          void top() {
            low();
            Test.low();
          }
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldIgnoreCallsFromNestedClassToOuterAbstractMethods() throws Exception {
    assertThat(validate(
      """
      abstract class Test {
        abstract void low();

        class Nested {
          void top() {
            low();
          }
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldCheckCallsInsideLambdas() throws Exception {
    assertThat(validate(
      """
      class Test {
        void low() {
        }
        void top() {
          Runnable r = () -> low();
        }
      }
      """
    )).containsExactly("4: method.order");
  }

  @Test
  void shouldIgnoreAmbiguousOverloadWhenOuterOverloadComesLater() throws Exception {
    assertThat(validate(
      """
      class Test {
        static class Outer {
          static class Raw extends Outer {
            void value(String s, int a, int b) {
            }
            void value(int a, int b, int c, int d) {
              value(a, b, c);
            }
          }
          static void value(int a, int b, int c) {
          }
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldReportAmbiguousOverloadWhenAllPossibleTargetsComeEarlier() throws Exception {
    assertThat(validate(
      """
      class Test {
        static void value(int a, int b, int c) {
        }
        void method() {
          class Local {
            void value(int a, int b, int c) {
            }
            void top() {
              value(1, 2, 3);
            }
          }
        }
      }
      """
    )).containsExactly("8: method.order");
  }

  @Test
  void shouldResolveVarargsCalls() throws Exception {
    assertThat(validate(
      """
      class Test {
        void low(String... values) {
        }
        void top() {
          low("a", "b");
        }
      }
      """
    )).containsExactly("4: method.order");
  }

  @Test
  void shouldCheckConstructorCalls() throws Exception {
    assertThat(validate(
      """
      class Test {
        void low() {
        }
        Test() {
          low();
        }
      }
      """
    )).containsExactly("4: method.order");
  }

  @Test
  void shouldCheckInterfaceDefaultMethods() throws Exception {
    assertThat(validate(
      """
      interface Test {
        void low();

        default void top() {
          low();
        }
      }
      """
    )).containsExactly("4: method.order");
  }

  @Test
  void shouldCheckNestedLocalAndAnonymousTypeMethods() throws Exception {
    assertThat(validate(
      """
      class Test {
        static class Nested {
          void low() {
          }
          void top() {
            low();
          }
        }
        void method() {
          class Local {
            void low() {
            }
            void top() {
              low();
            }
          }
          Object o = new Object() {
            void low() {
            }
            void top() {
              low();
            }
          };
        }
      }
      """
    ))
    .containsExactly(
      "5: method.order",
      "13: method.order",
      "20: method.order"
    );
  }

  private List<String> validate(String source) throws IOException, CheckstyleException {
    Path file = tempDir.resolve("Test.java").toAbsolutePath();

    Files.writeString(file, source, StandardCharsets.UTF_8);

    DefaultConfiguration checkerConfig = new DefaultConfiguration("Checker");
    DefaultConfiguration treeWalkerConfig = new DefaultConfiguration("TreeWalker");

    treeWalkerConfig.addChild(new DefaultConfiguration(MethodOrderCheck.class.getName()));
    checkerConfig.addChild(treeWalkerConfig);

    List<String> violations = new ArrayList<>();
    Checker checker = new Checker();

    checker.setModuleClassLoader(MethodOrderCheck.class.getClassLoader());
    checker.configure(checkerConfig);
    checker.addListener(new AuditListener() {
      @Override
      public void auditStarted(AuditEvent event) {
      }

      @Override
      public void auditFinished(AuditEvent event) {
      }

      @Override
      public void fileStarted(AuditEvent event) {
      }

      @Override
      public void fileFinished(AuditEvent event) {
      }

      @Override
      public void addError(AuditEvent event) {
        violations.add(event.getLine() + ": " + event.getViolation().getKey());
      }

      @Override
      public void addException(AuditEvent event, Throwable thrown) {
        throw new AssertionError(thrown);
      }
    });

    checker.process(List.of(file.toFile()));
    checker.destroy();

    return violations;
  }
}
