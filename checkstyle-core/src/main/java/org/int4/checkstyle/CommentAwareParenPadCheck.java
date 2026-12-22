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

import com.puppycrawl.tools.checkstyle.api.DetailAST;
import com.puppycrawl.tools.checkstyle.utils.CommonUtil;

/**
 * Comment-aware variant of Checkstyle's {@code ParenPadCheck}. Whitespace
 * adjacent to a comment is considered part of the comment, so comments can be
 * placed just inside parentheses.
 */
public final class CommentAwareParenPadCheck extends com.puppycrawl.tools.checkstyle.checks.whitespace.ParenPadCheck {
  @Override
  protected void processLeft(DetailAST ast) {
    int[] line = getLineCodePoints(ast.getLineNo() - 1);
    int after = ast.getColumnNo() + 1;

    if(after < line.length && CommonUtil.isCodePointWhitespace(line, after) && isFollowedByComment(line, after)) {
      return;
    }

    super.processLeft(ast);
  }

  @Override
  protected void processRight(DetailAST ast) {
    int[] line = getLineCodePoints(ast.getLineNo() - 1);
    int before = ast.getColumnNo() - 1;

    if(before >= 0 && CommonUtil.isCodePointWhitespace(line, before) && isPrecededByComment(line, before)) {
      return;
    }

    super.processRight(ast);
  }

  private static boolean isFollowedByComment(int[] line, int index) {
    int current = index;

    while(current < line.length && CommonUtil.isCodePointWhitespace(line, current)) {
      current++;
    }

    return current + 1 < line.length && line[current] == '/'
      && (line[current + 1] == '/' || line[current + 1] == '*');
  }

  private static boolean isPrecededByComment(int[] line, int index) {
    int current = index;

    while(current >= 0 && CommonUtil.isCodePointWhitespace(line, current)) {
      current--;
    }

    return current >= 1 && line[current] == '/' && line[current - 1] == '*';
  }
}
