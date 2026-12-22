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

import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.puppycrawl.tools.checkstyle.api.AbstractFileSetCheck;
import com.puppycrawl.tools.checkstyle.api.FileText;

/**
 * Enforces the bracing style used throughout the project.
 * <p>
 * For every line that has unmatched opening braces ({@code {}, ()} or {@code []}), all matching closing
 * braces must appear on a single later line that starts with a closing brace. Each opening line must have
 * its own closing line, so two opening lines may not share a closing line. A line that starts with a
 * closing brace may not open a new unmatched brace, with the exception of a multi-line declaration that
 * is closed with a closing parenthesis and an opening brace on the same line.
 */
public final class BracingCheck extends AbstractFileSetCheck {

  /**
   * An opening or closing brace found in source text.
   *
   * @param character the brace character
   * @param line the 1-based line number
   */
  private record Brace(char character, int line) {
    boolean isOpening() {
      return BracingCheck.isOpening(character);
    }
  }

  /**
   * An opening brace on a brace stack.
   *
   * @param character the opening brace character
   * @param line the 1-based line number of the opening brace
   */
  private record OpenBrace(char character, int line) {}

  /**
   * Constructs a new instance.
   */
  public BracingCheck() {
    setFileExtensions("java");
  }

  @Override
  protected void processFiltered(File file, FileText fileText) {
    List<Brace> braces = tokenize(fileText.getFullText());
    String[] lines = fileText.toLinesArray();
    Map<Integer, List<Character>> tokensByLine = new HashMap<>();

    for(Brace brace : braces) {
      tokensByLine.computeIfAbsent(brace.line(), ignored -> new ArrayList<>()).add(brace.character());
    }

    checkClosingBraces(braces, lines);
    checkClosingBraceLines(tokensByLine, lines);
  }

  private void checkClosingBraces(List<Brace> braces, String[] lines) {
    Deque<OpenBrace> stack = new ArrayDeque<>();
    Map<Integer, Set<Integer>> closingLinesByOpeningLine = new HashMap<>();
    Map<Integer, Set<Integer>> openingLinesByClosingLine = new HashMap<>();
    Set<Integer> crossLineCloserLines = new HashSet<>();

    for(Brace brace : braces) {
      if(brace.isOpening()) {
        stack.push(new OpenBrace(brace.character(), brace.line()));
      }
      else {
        OpenBrace opening = popMatching(stack, brace.character());

        if(opening != null && opening.line() != brace.line()) {
          crossLineCloserLines.add(brace.line());
          closingLinesByOpeningLine
            .computeIfAbsent(opening.line(), ignored -> new HashSet<>())
            .add(brace.line());
          openingLinesByClosingLine
            .computeIfAbsent(brace.line(), ignored -> new HashSet<>())
            .add(opening.line());
        }
      }
    }

    for(int line : crossLineCloserLines) {
      if(!startsWithClosingBrace(lines, line)) {
        log(line, "brace.closing.not.at.start");
      }
    }

    for(Map.Entry<Integer, Set<Integer>> entry : closingLinesByOpeningLine.entrySet()) {
      if(entry.getValue().size() > 1) {
        log(entry.getKey(), "brace.opening.not.closed.together");
      }
    }

    for(Map.Entry<Integer, Set<Integer>> entry : openingLinesByClosingLine.entrySet()) {
      if(entry.getValue().size() > 1) {
        log(entry.getKey(), "brace.closing.line.shared");
      }
    }
  }

  private void checkClosingBraceLines(Map<Integer, List<Character>> tokensByLine, String[] lines) {
    for(Map.Entry<Integer, List<Character>> entry : tokensByLine.entrySet()) {
      int line = entry.getKey();

      if(startsWithClosingBrace(lines, line)) {
        List<Character> unmatchedOpens = unmatchedOpensOnLine(entry.getValue());

        if(!unmatchedOpens.isEmpty() && !isAllowedBlockOpener(lines, line, unmatchedOpens)) {
          log(line, "brace.closing.line.opens.unmatched");
        }
      }
    }
  }

  private static boolean startsWithClosingBrace(String[] lines, int line) {
    String text = lines[line - 1].stripLeading();

    return !text.isEmpty() && isClosing(text.charAt(0));
  }

  private static boolean isAllowedBlockOpener(String[] lines, int line, List<Character> unmatchedOpens) {
    return lines[line - 1].stripLeading().startsWith(")")
      && unmatchedOpens.size() == 1
      && unmatchedOpens.get(0) == '{';
  }

  private static List<Character> unmatchedOpensOnLine(List<Character> lineBraces) {
    List<Character> local = new ArrayList<>();

    for(char brace : lineBraces) {
      if(isOpening(brace)) {
        local.add(brace);
      }
      else if(!local.isEmpty() && matches(local.get(local.size() - 1), brace)) {
        local.remove(local.size() - 1);
      }
    }

    return local;
  }

  private static OpenBrace popMatching(Deque<OpenBrace> stack, char closing) {
    while(!stack.isEmpty()) {
      OpenBrace opening = stack.pop();

      if(matches(opening.character(), closing)) {
        return opening;
      }
    }

    return null;
  }

  private static List<Brace> tokenize(CharSequence text) {
    List<Brace> result = new ArrayList<>();
    int line = 1;
    int length = text.length();

    for(int i = 0; i < length; ) {
      char current = text.charAt(i);

      if(current == '\n') {
        line++;
        i++;
      }
      else if(current == '/' && i + 1 < length && text.charAt(i + 1) == '/') {
        i += 2;

        while(i < length && text.charAt(i) != '\n') {
          i++;
        }
      }
      else if(current == '/' && i + 1 < length && text.charAt(i + 1) == '*') {
        i += 2;

        while(i < length) {
          char next = text.charAt(i);

          if(next == '\n') {
            line++;
            i++;
          }
          else if(next == '*' && i + 1 < length && text.charAt(i + 1) == '/') {
            i += 2;
            break;
          }
          else {
            i++;
          }
        }
      }
      else if(current == '"' && i + 2 < length && text.charAt(i + 1) == '"' && text.charAt(i + 2) == '"') {
        i += 3;

        while(i < length) {
          char next = text.charAt(i);

          if(next == '\\') {
            i++;

            if(i < length) {
              if(text.charAt(i) == '\n') {
                line++;
              }

              i++;
            }
          }
          else if(next == '"' && i + 2 < length && text.charAt(i + 1) == '"' && text.charAt(i + 2) == '"') {
            i += 3;
            break;
          }
          else {
            if(next == '\n') {
              line++;
            }

            i++;
          }
        }
      }
      else if(current == '"' || current == '\'') {
        i++;

        while(i < length) {
          char next = text.charAt(i);

          if(next == '\\') {
            i++;

            if(i < length) {
              if(text.charAt(i) == '\n') {
                line++;
              }

              i++;
            }
          }
          else if(next == current) {
            i++;
            break;
          }
          else {
            if(next == '\n') {
              line++;
            }

            i++;
          }
        }
      }
      else {
        if(isOpening(current) || isClosing(current)) {
          result.add(new Brace(current, line));
        }

        i++;
      }
    }

    return result;
  }

  private static boolean isOpening(char character) {
    return character == '{' || character == '(' || character == '[';
  }

  private static boolean isClosing(char character) {
    return character == '}' || character == ')' || character == ']';
  }

  private static boolean matches(char opening, char closing) {
    return switch(opening) {
      case '{' -> closing == '}';
      case '(' -> closing == ')';
      case '[' -> closing == ']';
      default -> false;
    };
  }
}
