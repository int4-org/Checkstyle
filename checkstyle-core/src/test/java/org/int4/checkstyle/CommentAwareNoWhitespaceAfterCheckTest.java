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

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.assertj.core.api.Assertions.assertThat;

class CommentAwareNoWhitespaceAfterCheckTest {
  @TempDir
  Path tempDir;

  @Test
  void shouldAllowWhitespaceAdjacentToCommentAfterToken() throws Exception {
    assertThat(CheckerTestSupport.validate(
      tempDir,
      """
      class Test {
        void method(int value) {
          boolean condition = ! /* comment */ (value > 0);
          int /* comment */ [] values = new int[] { /* comment */ 1};
          int selected = values /* comment */ [0];
        }
      }
      """,
      CommentAwareNoWhitespaceAfterCheck.class
    )).isEmpty();
  }

  @Test
  void shouldRejectWhitespaceAfterToken() throws Exception {
    assertThat(CheckerTestSupport.validate(
      tempDir,
      """
      class Test {
        void method(int value) {
          boolean condition = ! (value > 0);
          int [] values = new int[] {1};
          int selected = values [0];
        }
      }
      """,
      CommentAwareNoWhitespaceAfterCheck.class
    )).containsExactly(
      "3: ws.followed",
      "4: ws.followed",
      "5: ws.followed"
    );
  }
}
