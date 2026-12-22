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

import java.util.Locale;

import com.puppycrawl.tools.checkstyle.api.AbstractCheck;
import com.puppycrawl.tools.checkstyle.api.DetailAST;
import com.puppycrawl.tools.checkstyle.api.TokenTypes;
import com.puppycrawl.tools.checkstyle.utils.CodePointUtil;
import com.puppycrawl.tools.checkstyle.utils.CommonUtil;

/**
 * Comment-aware variant of Checkstyle's {@code MethodParamPadCheck}.
 */
public final class CommentAwareMethodParamPadCheck extends AbstractCheck {
  private boolean allowLineBreaks;
  private boolean spaceRequired;

  @Override
  public int[] getDefaultTokens() {
    return getAcceptableTokens();
  }

  @Override
  public int[] getAcceptableTokens() {
    return new int[] {
      TokenTypes.CTOR_DEF,
      TokenTypes.CTOR_CALL,
      TokenTypes.LITERAL_NEW,
      TokenTypes.METHOD_CALL,
      TokenTypes.METHOD_DEF,
      TokenTypes.SUPER_CTOR_CALL,
      TokenTypes.ENUM_CONSTANT_DEF,
      TokenTypes.RECORD_DEF,
      TokenTypes.RECORD_PATTERN_DEF
    };
  }

  @Override
  public int[] getRequiredTokens() {
    return new int[0];
  }

  @Override
  public void visitToken(DetailAST ast) {
    DetailAST paren = ast.getType() == TokenTypes.METHOD_CALL ? ast : ast.findFirstToken(TokenTypes.LPAREN);

    if(paren == null) {
      return;
    }

    int[] line = getLineCodePoints(paren.getLineNo() - 1);

    if(CodePointUtil.hasWhitespaceBefore(paren.getColumnNo(), line)) {
      if(!allowLineBreaks) {
        log(paren, "line.previous", paren.getText());
      }
    }
    else {
      int before = paren.getColumnNo() - 1;
      boolean whitespaceBefore = before >= 0 && CommonUtil.isCodePointWhitespace(line, before)
        && !CommentAwareWhitespace.isWhitespacePrecededByComment(line, before);

      if(!spaceRequired && whitespaceBefore) {
        log(paren, "ws.preceded", paren.getText());
      }
      else if(spaceRequired && !whitespaceBefore) {
        log(paren, "ws.notPreceded", paren.getText());
      }
    }
  }

  /**
   * Sets whether line breaks before the parenthesis are allowed.
   *
   * @param allowLineBreaks whether line breaks are allowed
   */
  public void setAllowLineBreaks(boolean allowLineBreaks) {
    this.allowLineBreaks = allowLineBreaks;
  }

  /**
   * Sets the padding policy.
   *
   * @param optionStr either {@code nospace} or {@code space}
   */
  public void setOption(String optionStr) {
    spaceRequired = switch(optionStr.trim().toUpperCase(Locale.ENGLISH)) {
      case "NOSPACE" -> false;
      case "SPACE" -> true;
      default -> throw new IllegalArgumentException("Unknown pad option: " + optionStr);
    };
  }
}
