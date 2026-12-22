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
import com.puppycrawl.tools.checkstyle.api.TokenTypes;

/**
 * Comment-aware variant of Checkstyle's {@code NoWhitespaceAfterCheck}.
 */
public final class CommentAwareNoWhitespaceAfterCheck extends com.puppycrawl.tools.checkstyle.checks.whitespace.NoWhitespaceAfterCheck {
  @Override
  public void visitToken(DetailAST ast) {
    int[] line = getLineCodePoints(ast.getLineNo() - 1);

    if(ast.getType() == TokenTypes.ARRAY_DECLARATOR || ast.getType() == TokenTypes.INDEX_OP) {
      if(CommentAwareWhitespace.hasCommentBefore(line, ast.getColumnNo())) {
        return;
      }
    }
    else {
      int after = ast.getColumnNo() + ast.getText().length();

      if(CommentAwareWhitespace.isWhitespaceFollowedByComment(line, after)) {
        return;
      }
    }

    super.visitToken(ast);
  }
}
