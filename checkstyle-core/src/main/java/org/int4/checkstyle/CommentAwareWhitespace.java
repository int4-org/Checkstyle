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

import com.puppycrawl.tools.checkstyle.utils.CommonUtil;

/**
 * Helpers for whitespace checks that treat whitespace adjacent to comments as
 * part of the comment.
 */
final class CommentAwareWhitespace {
  private CommentAwareWhitespace() {
  }

  static boolean isWhitespaceFollowedByComment(int[] line, int index) {
    int current = index;

    while(current < line.length && CommonUtil.isCodePointWhitespace(line, current)) {
      current++;
    }

    return isCommentAt(line, current);
  }

  static boolean isWhitespacePrecededByComment(int[] line, int index) {
    int current = index;

    while(current >= 0 && CommonUtil.isCodePointWhitespace(line, current)) {
      current--;
    }

    return current >= 1 && line[current] == '/' && line[current - 1] == '*';
  }

  static boolean isCommentAt(int[] line, int index) {
    return index >= 0 && index + 1 < line.length && line[index] == '/'
      && (line[index + 1] == '/' || line[index + 1] == '*');
  }

  static boolean hasCommentBefore(int[] line, int index) {
    int current = index - 1;
    boolean commentFound = false;

    while(current >= 0) {
      if(CommonUtil.isCodePointWhitespace(line, current)) {
        current--;
        continue;
      }

      if(current >= 1 && line[current] == '/' && line[current - 1] == '*') {
        commentFound = true;
        current -= 2;

        while(current >= 1 && !(line[current - 1] == '/' && line[current] == '*')) {
          current--;
        }

        if(current < 1) {
          return commentFound;
        }

        current -= 2;
        continue;
      }

      break;
    }

    return commentFound;
  }
}
