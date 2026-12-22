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
 * Comment-aware variant of Checkstyle's {@code GenericWhitespaceCheck}.
 */
public final class CommentAwareGenericWhitespaceCheck extends AbstractCheck {
  private static final int[] TOKENS = {
    TokenTypes.GENERIC_START,
    TokenTypes.GENERIC_END
  };

  private int depth;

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
  public void beginTree(DetailAST rootAST) {
    depth = 0;
  }

  @Override
  public void visitToken(DetailAST ast) {
    if(ast.getType() == TokenTypes.GENERIC_START) {
      processStart(ast);
      depth++;
    }
    else {
      processEnd(ast);
      depth--;
    }
  }

  private void processStart(DetailAST ast) {
    int[] line = getLineCodePoints(ast.getLineNo() - 1);
    int before = ast.getColumnNo() - 1;
    int after = ast.getColumnNo() + 1;

    if(before >= 0) {
      DetailAST grandparent = ast.getParent().getParent();

      if(grandparent.getType() == TokenTypes.CTOR_DEF
        || grandparent.getType() == TokenTypes.METHOD_DEF
        || isGenericAfterNew(ast)) {

        if(!isEffectiveWhitespace(line, before)) {
          log(ast, "ws.notPreceded", "<");
        }
      }
      else if(isEffectiveWhitespace(line, before) && !containsWhitespaceBefore(before, line)) {
        log(ast, "ws.preceded", "<");
      }
    }

    if(after < line.length && isEffectiveWhitespace(line, after)) {
      log(ast, "ws.followed", "<");
    }
  }

  private void processEnd(DetailAST ast) {
    int[] line = getLineCodePoints(ast.getLineNo() - 1);
    int before = ast.getColumnNo() - 1;
    int after = ast.getColumnNo() + 1;

    if(before >= 0 && isEffectiveWhitespace(line, before) && !containsWhitespaceBefore(before, line)) {
      log(ast, "ws.preceded", ">");
    }

    if(after < line.length) {
      if(depth == 1) {
        processSingleGeneric(ast, line, after);
      }
      else {
        processNestedGenerics(ast, line, after);
      }
    }
  }

  private void processNestedGenerics(DetailAST ast, int[] line, int after) {
    int indexOfAmp = -1;

    for(int index = after; index < line.length; index++) {
      if(line[index] == '&') {
        indexOfAmp = index;
        break;
      }
    }

    if(indexOfAmp >= 1 && containsWhitespaceBetween(after, indexOfAmp, line)) {
      if(indexOfAmp - after == 0) {
        log(ast, "ws.notPreceded", "&");
      }
      else if(indexOfAmp - after != 1) {
        log(ast, "ws.followed", ">");
      }
    }
    else if(line[after] == ' ' && !CommentAwareWhitespace.isWhitespaceFollowedByComment(line, after)) {
      log(ast, "ws.followed", ">");
    }
  }

  private void processSingleGeneric(DetailAST ast, int[] line, int after) {
    int charAfter = line[after];

    if(isGenericBeforeMethod(ast) || isGenericBeforeCtorInvocation(ast) || isGenericBeforeRecordHeader(ast)) {
      if(Character.isWhitespace(charAfter) && !CommentAwareWhitespace.isWhitespaceFollowedByComment(line, after)) {
        log(ast, "ws.followed", ">");
      }
    }
    else if(!CommentAwareWhitespace.isCommentAt(line, after) && !isCharacterValidAfterGenericEnd(charAfter)) {
      log(ast, "ws.illegalFollow", ">");
    }
  }

  private static boolean isEffectiveWhitespace(int[] line, int index) {
    return index >= 0 && index < line.length && CommonUtil.isCodePointWhitespace(line, index)
      && !CommentAwareWhitespace.isWhitespacePrecededByComment(line, index)
      && !CommentAwareWhitespace.isWhitespaceFollowedByComment(line, index);
  }

  private static boolean isGenericBeforeRecordHeader(DetailAST ast) {
    DetailAST typeNode = ast.getParent().getParent();

    if(typeNode.getType() == TokenTypes.DOT) {
      typeNode = typeNode.getParent();
    }

    return typeNode.getType() == TokenTypes.RECORD_DEF
      || typeNode.getParent().getType() == TokenTypes.RECORD_PATTERN_DEF;
  }

  private static boolean isGenericBeforeCtorInvocation(DetailAST ast) {
    DetailAST grandparent = ast.getParent().getParent();

    return grandparent.getType() == TokenTypes.LITERAL_NEW
      || grandparent.getParent().getType() == TokenTypes.LITERAL_NEW;
  }

  private static boolean isGenericAfterNew(DetailAST ast) {
    DetailAST parent = ast.getParent();

    return parent.getParent().getType() == TokenTypes.LITERAL_NEW
      && (parent.getNextSibling().getType() == TokenTypes.IDENT
        || parent.getNextSibling().getType() == TokenTypes.DOT
        || parent.getNextSibling().getType() == TokenTypes.ANNOTATIONS);
  }

  private static boolean isGenericBeforeMethod(DetailAST ast) {
    return ast.getParent().getParent().getParent().getType() == TokenTypes.METHOD_CALL
      || isAfterMethodReference(ast);
  }

  private static boolean isAfterMethodReference(DetailAST ast) {
    return ast.getParent().getParent().getType() == TokenTypes.METHOD_REF;
  }

  private static boolean containsWhitespaceBetween(int fromIndex, int toIndex, int[] line) {
    for(int index = fromIndex; index < toIndex; index++) {
      if(!CommonUtil.isCodePointWhitespace(line, index)
        && !CommentAwareWhitespace.isWhitespaceFollowedByComment(line, index)) {
        return false;
      }
    }

    return true;
  }

  private static boolean containsWhitespaceBefore(int before, int... line) {
    return before != 0 && CodePointUtil.hasWhitespaceBefore(before, line);
  }

  private static boolean isCharacterValidAfterGenericEnd(int charAfter) {
    return charAfter == ')' || charAfter == ','
      || charAfter == '[' || charAfter == '.'
      || charAfter == ':' || charAfter == ';'
      || Character.isWhitespace(charAfter);
  }
}
