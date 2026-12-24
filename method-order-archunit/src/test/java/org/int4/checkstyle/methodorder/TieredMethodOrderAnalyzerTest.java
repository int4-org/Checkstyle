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

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import javax.tools.JavaCompiler;
import javax.tools.ToolProvider;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

class TieredMethodOrderAnalyzerTest {
  @TempDir
  Path tempDir;

  @Test
  void shouldEnforceCallerBeforeCalleeWithinInternalTier() throws Exception {
    List<MethodOrderViolation> violations = validate(
      """
      class Test {
        void low() {
        }
        void top() {
          low();
        }
      }
      """
    );

    assertThat(violations).hasSize(1);
    assertViolation(violations.get(0), 5, "top", "low", 2, false);
  }

  @Test
  void shouldRequireAbstractMethodBeforeCaller() throws Exception {
    List<MethodOrderViolation> violations = validate(
      """
      interface Test {
        default void top() {
          low();
        }
        void low();
      }
      """
    );

    assertThat(violations).hasSize(1);
    assertViolation(violations.get(0), 3, "top", "low", 5, true);
    assertThat(violations.get(0).toString()).contains("calls abstract method 'low'");
  }

  @Test
  void shouldAcceptAbstractMethodBeforeCaller() throws Exception {
    assertThat(validate(
      """
      interface Test {
        void low();
        default void top() {
          low();
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldRequireDefaultMethodBeforeCaller() throws Exception {
    List<MethodOrderViolation> violations = validate(
      """
      interface Test {
        default void wrapper() {
          helper();
        }
        default void helper() {
        }
      }
      """
    );

    assertThat(violations).hasSize(1);
    assertViolation(violations.get(0), 3, "wrapper", "helper", 5, false);
    assertThat(violations.get(0).targetBeforeCaller()).isTrue();
    assertThat(violations.get(0).toString()).doesNotContain("abstract method");
  }

  @Test
  void shouldAcceptDefaultMethodBeforeCaller() throws Exception {
    assertThat(validate(
      """
      interface Test {
        default void helper() {
        }
        default void wrapper() {
          helper();
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldRequireInterfaceHelperBeforeDefaultCaller() throws Exception {
    List<MethodOrderViolation> violations = validate(
      """
      interface Test {
        default int use() {
          return helper();
        }
        private int helper() {
          return 1;
        }
      }
      """
    );

    assertThat(violations).hasSize(1);
    assertViolation(violations.get(0), 3, "use", "helper", 5, false);
    assertThat(violations.get(0).targetBeforeCaller()).isTrue();
  }

  @Test
  void shouldRequireAbstractMethodBeforeConstructor() throws Exception {
    List<MethodOrderViolation> violations = validate(
      """
      abstract class Test {
        Test() {
          hook();
        }
        abstract void hook();
      }
      """
    );

    assertThat(violations).hasSize(1);
    assertViolation(violations.get(0), 3, "Test", "hook", 5, true);
  }

  @Test
  void shouldRequireStaticFactoryBeforeConstructor() throws Exception {
    List<MethodOrderViolation> violations = validate(
      """
      class Test {
        public Test() {
        }
        public static Test create() {
          return new Test();
        }
      }
      """
    );

    assertThat(violations).hasSize(1);
    assertViolation(violations.get(0), 5, "create", "Test", 2, false);
  }

  @Test
  void shouldAcceptStaticFactoryBeforeConstructor() throws Exception {
    assertThat(validate(
      """
      class Test {
        public static Test create() {
          return new Test();
        }
        public Test() {
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldTreatPrivateStaticFactoryAsCreationTier() throws Exception {
    List<MethodOrderViolation> violations = validate(
      """
      class Test {
        public Test() {
        }
        private static Test create() {
          return new Test();
        }
      }
      """
    );

    assertThat(violations).hasSize(1);
    assertViolation(violations.get(0), 5, "create", "Test", 2, false);
  }

  @Test
  void shouldNotForceInstanceMethodBeforeConstructor() throws Exception {
    assertThat(validate(
      """
      class Test {
        public Test() {
        }
        public Test copy() {
          return new Test();
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldRequireConstructorChainCallerBeforeCallee() throws Exception {
    List<MethodOrderViolation> violations = validate(
      """
      class Test {
        public Test(int value) {
        }
        public Test() {
          this(1);
        }
      }
      """
    );

    assertThat(violations).hasSize(1);
    assertViolation(violations.get(0), 5, "Test", "Test", 2, false);
  }

  @Test
  void shouldAcceptConstructorChainInOrder() throws Exception {
    assertThat(validate(
      """
      class Test {
        public Test() {
          this(1);
        }
        public Test(int value) {
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldNotOrderInstanceCallerAgainstCreationFactory() throws Exception {
    assertThat(validate(
      """
      class Test {
        public static Test create() {
          return new Test(1);
        }
        private Test(int value) {
        }
        public Test withValue(int value) {
          return create();
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldTreatNonCreationStaticMethodAsApiTier() throws Exception {
    List<MethodOrderViolation> violations = validate(
      """
      class Test {
        public static String helper() {
          return "value";
        }
        public void top() {
          helper();
        }
      }
      """
    );

    assertThat(violations).hasSize(1);
    assertViolation(violations.get(0), 6, "top", "helper", 2, false);
  }

  @Test
  void shouldSupportOptionalOverrideTargetExemption() throws Exception {
    String source = """
      class Test {
        interface Service {
          void serve();
        }
        static class Impl implements Service {
          @Override
          public void serve() {
          }
          public void use() {
            serve();
          }
        }
      }
      """;

    List<MethodOrderViolation> violations = validate(source);

    assertThat(violations).hasSize(1);
    assertViolation(violations.get(0), 10, "use", "serve", 7, false);
    assertThat(validate(source, new TieredMethodOrderAnalyzer(true))).isEmpty();
  }

  private static void assertViolation(MethodOrderViolation violation, int line, String callerMethod, String targetMethod,
    int targetLine, boolean abstractTarget) {

    assertThat(violation.line()).isEqualTo(line);
    assertThat(violation.callerMethod()).isEqualTo(callerMethod);
    assertThat(violation.targetMethod()).isEqualTo(targetMethod);
    assertThat(violation.targetLine()).isEqualTo(targetLine);
    assertThat(violation.abstractTarget()).isEqualTo(abstractTarget);
  }

  private List<MethodOrderViolation> validate(String source) throws Exception {
    return validate(source, new TieredMethodOrderAnalyzer());
  }

  private List<MethodOrderViolation> validate(String source, TieredMethodOrderAnalyzer analyzer) throws Exception {
    Path caseDir = Files.createTempDirectory(tempDir, "case");
    Path sourceRoot = caseDir.resolve("src");
    Path classRoot = caseDir.resolve("classes");

    Files.createDirectories(sourceRoot);
    Files.createDirectories(classRoot);

    Path sourceFile = sourceRoot.resolve("Test.java");

    Files.writeString(sourceFile, source, StandardCharsets.UTF_8);

    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    ByteArrayOutputStream errors = new ByteArrayOutputStream();
    int exitCode = compiler.run(null, null, errors, "-d", classRoot.toString(), sourceFile.toString());

    assertThat(exitCode).as(errors.toString(StandardCharsets.UTF_8)).isZero();

    return analyzer.analyze(List.of(classRoot), List.of(sourceRoot));
  }
}
