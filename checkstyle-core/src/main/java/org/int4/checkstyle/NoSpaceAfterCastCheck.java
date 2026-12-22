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
 * Enforces that a cast is immediately followed by the cast expression, for
 * example {@code (long)width} instead of {@code (long) width}.
 */
public final class NoSpaceAfterCastCheck extends AbstractCheck {
  private static final int[] TOKENS = {
    TokenTypes.TYPECAST
  };

  /**
   * Constructs a new instance.
   */
  public NoSpaceAfterCastCheck() {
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
    DetailAST closingParen = ast.findFirstToken(TokenTypes.RPAREN);

    if(closingParen != null && hasWhitespaceAfter(closingParen)) {
      log(ast, "cast.space.after");
    }
  }

  private boolean hasWhitespaceAfter(DetailAST closingParen) {
    int lineNo = closingParen.getLineNo();
    String line = getLine(lineNo - 1);
    int position = closingParen.getColumnNo() + 1;

    if(position >= line.length()) {
      return true;
    }

    if(!Character.isWhitespace(line.charAt(position))) {
      return false;
    }

    while(position < line.length() && Character.isWhitespace(line.charAt(position))) {
      position++;
    }

    return position + 1 >= line.length() || line.charAt(position) != '/'
      || line.charAt(position + 1) != '/' && line.charAt(position + 1) != '*';
  }
}
