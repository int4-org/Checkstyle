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

class BracingCheckTest {
  @TempDir
  Path tempDir;

  @Test
  void shouldAcceptLineStartingWithClosingBrace() throws Exception {
    assertThat(validate(
      """
      class Test {
        void method() {
          if(true) {
            foo();
          }
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldAcceptGroupedClosingBraces() throws Exception {
    assertThat(validate(
      """
      class Test {
        void method() {
          foo(() -> {
            bar();
          });
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldAcceptNestedGroupedClosingBraces() throws Exception {
    assertThat(validate(
      """
      class Test {
        void method() {
          foo(bar(() -> new Runnable() {
            @Override
            public void run() {
              baz();
            }
          }));
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldAcceptTrailingArgsBeforeClosingParen() throws Exception {
    assertThat(validate(
      """
      class Test {
        void method() {
          return combine(() -> {
            foo();
          }, a, b);
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldAcceptClosingBraceLineWithMatchedOpeners() throws Exception {
    assertThat(validate(
      """
      class Test {
        void method() {
          foo(
            bar(
              baz
            ),
            anotherMethod(a, b)
          );
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldRejectClosingParenDumpedAtEndOfLine() throws Exception {
    assertThat(validate(
      """
      class Test {
        void method() {
          foo(
            bar(
              baz
            ),
            anotherMethod(a, b));
        }
      }
      """
    )).containsExactly("7: brace.closing.not.at.start");
  }

  @Test
  void shouldAcceptMethodDeclarationBodyBraceOnClosingParenLine() throws Exception {
    assertThat(validate(
      """
      class Test {
        void method(
          int a,
          int b
        ) {
          foo(a, b);
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldAcceptCommentsAfterMethodDeclarationBodyBrace() throws Exception {
    assertThat(validate(
      """
      class Test {
        void method(
          int a,
          int b
        ) { // trailing comment
          foo(a, b);
        }

        void other(
          int a
        ) /* inline comment */ { /* trailing comment */
          foo(a);
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldAcceptMultiLineDeclarationClausesAndComments() throws Exception {
    assertThat(validate(
      """
      class Test {
        void method(
          int value
        ) throws Exception { // comment
        }

        record Nested(
          int value
        ) implements Runnable { // comment
          @Override
          public void run() {
          }
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldAcceptSingleLineMatchedBraces() throws Exception {
    assertThat(validate(
      """
      class Test {
        void method() {
          if(true) { return; }
          int[] values = new int[] {1, 2};
        }
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldIgnoreBracesInCommentsStringsAndTextBlocks() throws Exception {
    assertThat(validate(
      """
      class Test {
        // {
        /* ( */
        String a = "}";
        char b = ')';
        String c = \"\"\"
          ]
          \"\"\";
      }
      """
    )).isEmpty();
  }

  @Test
  void shouldRejectClosingBraceDumpedAtEndOfLine() throws Exception {
    assertThat(validate(
      """
      class Test {
        void method() {
          if(true) {
            foo(); }
        }
      }
      """
    )).containsExactly("4: brace.closing.not.at.start");
  }

  @Test
  void shouldRejectClosingBraceAfterCodeOnLaterLine() throws Exception {
    assertThat(validate(
      """
      class Test {
        void method() {
          foo(a,
            b);
        }
      }
      """
    )).containsExactly("4: brace.closing.not.at.start");
  }

  @Test
  void shouldRejectClosingBraceLineOpeningUnmatchedBrace() throws Exception {
    assertThat(validate(
      """
      class Test {
        void method() {
          if(true) {
            foo();
          } else {
            bar();
          }
        }
      }
      """
    )).containsExactly("5: brace.closing.line.opens.unmatched");
  }

  @Test
  void shouldRejectClosingBraceLineOpeningLambdaBlock() throws Exception {
    assertThat(validate(
      """
      class Test {
        void method() {
          foo(a, () -> {
            bar();
          }, () -> {
            baz();
          });
        }
      }
      """
    ))
    .containsExactly(
      "3: brace.opening.not.closed.together",
      "5: brace.closing.line.opens.unmatched",
      "7: brace.closing.line.shared"
    );
  }

  @Test
  void shouldRejectUnmatchedOpenersClosedOnDifferentLines() throws Exception {
    assertThat(validate(
      """
      class Test {
        void method() {
          node.setValue(switch(value) {
            default -> 0;
          }
          );
        }
      }
      """
    )).containsExactly("3: brace.opening.not.closed.together");
  }

  @Test
  void shouldRejectClosingLineSharedByMultipleOpeningLines() throws Exception {
    assertThat(validate(
      """
      class Test {
        void method() {
          foo(
            bar(
              x
            ));
        }
      }
      """
    )).containsExactly("6: brace.closing.line.shared");
  }

  @Test
  void shouldEnforceBracketsToo() throws Exception {
    assertThat(validate(
      """
      class Test {
        int[] values = new int[
          1
        ];
      }
      """
    )).isEmpty();

    assertThat(validate(
      """
      class Test {
        int[] values = new int[1,
          2];
      }
      """
    )).containsExactly("3: brace.closing.not.at.start");
  }

  private List<String> validate(String source) throws IOException, CheckstyleException {
    Path file = tempDir.resolve("Test.java").toAbsolutePath();

    Files.writeString(file, source, StandardCharsets.UTF_8);

    DefaultConfiguration checkerConfig = new DefaultConfiguration("Checker");

    checkerConfig.addChild(new DefaultConfiguration(BracingCheck.class.getName()));

    List<String> violations = new ArrayList<>();
    Checker checker = new Checker();

    checker.setModuleClassLoader(BracingCheck.class.getClassLoader());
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
