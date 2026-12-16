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

/**
 * Enforces that keywords which introduce a parenthesized clause are immediately
 * followed by their opening parenthesis, for example {@code if(x)} instead of
 * {@code if (x)}.
 */
public final class NoSpaceAfterKeywordCheck extends AbstractCheck {
  private static final int[] TOKENS = {
    TokenTypes.LITERAL_IF,
    TokenTypes.LITERAL_FOR,
    TokenTypes.LITERAL_WHILE,
    TokenTypes.LITERAL_SWITCH,
    TokenTypes.LITERAL_CATCH,
    TokenTypes.LITERAL_SYNCHRONIZED,
    TokenTypes.LITERAL_TRY,
    TokenTypes.LITERAL_ASSERT
  };

  /**
   * Constructs a new instance.
   */
  public NoSpaceAfterKeywordCheck() {
  }

  @Override
  public int[] getDefaultTokens() {
    return TOKENS.clone();
  }

  @Override
  public int[] getAcceptableTokens() {
    return TOKENS.clone();
  }

  @Override
  public int[] getRequiredTokens() {
    return TOKENS.clone();
  }

  @Override
  public void visitToken(DetailAST ast) {
    if(hasWhitespaceBeforeOpeningParenthesis(ast)) {
      log(ast, "keyword.space.after", ast.getText());
    }
  }

  private boolean hasWhitespaceBeforeOpeningParenthesis(DetailAST ast) {
    int lineNo = ast.getLineNo();
    String line = getLine(lineNo - 1);
    int position = ast.getColumnNo() + ast.getText().length();

    if(position >= line.length()) {
      return startsOnLaterLineWithOpeningParenthesis(lineNo);
    }

    char next = line.charAt(position);

    if(next == '(') {
      return false;
    }
    if(!Character.isWhitespace(next)) {
      return false;
    }

    while(position < line.length() && Character.isWhitespace(line.charAt(position))) {
      position++;
    }

    if(position < line.length()) {
      return line.charAt(position) == '(';
    }

    return startsOnLaterLineWithOpeningParenthesis(lineNo);
  }

  private boolean startsOnLaterLineWithOpeningParenthesis(int lineNo) {
    String[] lines = getLines();

    for(int lineIndex = lineNo; lineIndex < lines.length; lineIndex++) {
      String line = lines[lineIndex];
      int position = 0;

      while(position < line.length() && Character.isWhitespace(line.charAt(position))) {
        position++;
      }

      if(position < line.length()) {
        return line.charAt(position) == '(';
      }
    }

    return false;
  }
}
