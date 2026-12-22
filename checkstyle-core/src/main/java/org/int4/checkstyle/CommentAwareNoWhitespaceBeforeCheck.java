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

import com.puppycrawl.tools.checkstyle.api.AbstractCheck;
import com.puppycrawl.tools.checkstyle.api.DetailAST;
import com.puppycrawl.tools.checkstyle.api.TokenTypes;
import com.puppycrawl.tools.checkstyle.utils.CodePointUtil;
import com.puppycrawl.tools.checkstyle.utils.CommonUtil;

/**
 * Comment-aware variant of Checkstyle's {@code NoWhitespaceBeforeCheck}.
 */
public final class CommentAwareNoWhitespaceBeforeCheck extends AbstractCheck {
  private boolean allowLineBreaks;

  @Override
  public int[] getDefaultTokens() {
    return new int[] {
      TokenTypes.COMMA,
      TokenTypes.SEMI,
      TokenTypes.POST_INC,
      TokenTypes.POST_DEC,
      TokenTypes.ELLIPSIS,
      TokenTypes.LABELED_STAT
    };
  }

  @Override
  public int[] getAcceptableTokens() {
    return new int[] {
      TokenTypes.COMMA,
      TokenTypes.SEMI,
      TokenTypes.POST_INC,
      TokenTypes.POST_DEC,
      TokenTypes.DOT,
      TokenTypes.GENERIC_START,
      TokenTypes.GENERIC_END,
      TokenTypes.ELLIPSIS,
      TokenTypes.LABELED_STAT,
      TokenTypes.METHOD_REF
    };
  }

  @Override
  public int[] getRequiredTokens() {
    return new int[0];
  }

  @Override
  public void visitToken(DetailAST ast) {
    int[] line = getLineCodePoints(ast.getLineNo() - 1);
    int before = ast.getColumnNo() - 1;
    boolean firstToken = before == -1;

    if((firstToken || CommonUtil.isCodePointWhitespace(line, before)) && !isEmptyForInitializerOrCondition(ast)) {
      if(before >= 0 && CommentAwareWhitespace.isWhitespacePrecededByComment(line, before)) {
        return;
      }

      boolean violation = !allowLineBreaks
        || !firstToken && !CodePointUtil.hasWhitespaceBefore(before, line);

      if(violation) {
        log(ast, "ws.preceded", ast.getText());
      }
    }
  }

  private static boolean isEmptyForInitializerOrCondition(DetailAST ast) {
    DetailAST sibling = ast.getPreviousSibling();

    return sibling != null
      && (sibling.getType() == TokenTypes.FOR_INIT || sibling.getType() == TokenTypes.FOR_CONDITION)
      && !sibling.hasChildren();
  }

  /**
   * Sets whether line breaks before the token are allowed.
   *
   * @param allowLineBreaks whether line breaks are allowed
   */
  public void setAllowLineBreaks(boolean allowLineBreaks) {
    this.allowLineBreaks = allowLineBreaks;
  }
}
