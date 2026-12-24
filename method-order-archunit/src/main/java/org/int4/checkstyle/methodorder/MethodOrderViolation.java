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

package org.int4.checkstyle.methodorder;

import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/**
 * A method order violation reported at the offending call site.
 *
 * @param sourceFile the source file containing the call
 * @param line the line of the call
 * @param callerType the declaring type of the caller
 * @param callerMethod the caller method name
 * @param targetType the declaring type of the target
 * @param targetMethod the target method name
 * @param targetLine the target method declaration line
 * @param targetBeforeCaller whether the target must be declared before the caller
 * @param abstractTarget whether the target is abstract
 */
public record MethodOrderViolation(
  Path sourceFile, int line, String callerType, String callerMethod, String targetType,
  String targetMethod, int targetLine, boolean targetBeforeCaller, boolean abstractTarget
) {

  /**
   * Constructs a conventional caller-before-callee violation.
   *
   * @param sourceFile the source file containing the call
   * @param line the line of the call
   * @param callerType the declaring type of the caller
   * @param callerMethod the caller method name
   * @param targetType the declaring type of the target
   * @param targetMethod the target method name
   * @param targetLine the target method declaration line
   */
  public MethodOrderViolation(Path sourceFile, int line, String callerType, String callerMethod, String targetType, String targetMethod, int targetLine) {
    this(sourceFile, line, callerType, callerMethod, targetType, targetMethod, targetLine, false, false);
  }

  /**
   * Returns the violation formatted for display, with one violation per line.
   *
   * @param violations the violations to format, cannot be {@code null}
   * @return the formatted violations, never {@code null}
   */
  public static String formatAll(List<MethodOrderViolation> violations) {
    return violations.stream().map(violation -> "  " + violation).collect(Collectors.joining(System.lineSeparator()));
  }

  /**
   * Returns this violation's call site in the stack trace format understood by
   * IDEs, for example {@code com.example.Type.method(Type.java:42)}.
   *
   * @return the call site frame, never {@code null}
   */
  public String frame() {
    return callerType + "." + callerMethod + "(" + sourceFile.getFileName() + ":" + line + ")";
  }

  /**
   * Returns the target declaration in the stack trace format understood by
   * IDEs, for example {@code com.example.Type.method(Type.java:42)}.
   *
   * @return the target declaration frame, never {@code null}
   */
  public String targetFrame() {
    return targetType + "." + targetMethod + "(" + sourceFile.getFileName() + ":" + targetLine + ")";
  }

  /**
   * Returns the human readable violation message.
   *
   * @return the violation message, never {@code null}
   */
  public String message() {
    if(abstractTarget) {
      return "Method '" + callerMethod + "' calls abstract method '" + targetMethod + "', which is declared later at "
        + targetFrame() + "; declare '" + targetMethod + "' before '" + callerMethod + "'.";
    }

    if(targetBeforeCaller) {
      return "Method '" + callerMethod + "' calls '" + targetMethod + "', which is declared later at " + targetFrame()
        + "; declare '" + targetMethod + "' before '" + callerMethod + "'.";
    }

    return "Method '" + callerMethod + "' calls '" + targetMethod + "', which is declared earlier at " + targetFrame()
      + "; declare '" + callerMethod + "' before '" + targetMethod + "'.";
  }

  @Override
  public String toString() {
    return frame() + ": " + message();
  }
}
