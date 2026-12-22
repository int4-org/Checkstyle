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

class CommentAwareGenericWhitespaceCheckTest {
  @TempDir
  Path tempDir;

  @Test
  void shouldAllowWhitespaceAdjacentToCommentsInsideGenerics() throws Exception {
    assertThat(CheckerTestSupport.validate(
      tempDir,
      """
      class Test {
        java.util.List< /* comment */ String> first;
        java.util.List<String /* comment */ > second;
      }
      """,
      CommentAwareGenericWhitespaceCheck.class
    )).isEmpty();
  }

  @Test
  void shouldRejectWhitespaceInsideGenerics() throws Exception {
    assertThat(CheckerTestSupport.validate(
      tempDir,
      """
      class Test {
        java.util.List< String> first;
        java.util.List<String > second;
        java.util.List <String> third;
      }
      """,
      CommentAwareGenericWhitespaceCheck.class
    )).containsExactly(
      "2: ws.followed",
      "3: ws.preceded",
      "4: ws.preceded"
    );
  }
}
