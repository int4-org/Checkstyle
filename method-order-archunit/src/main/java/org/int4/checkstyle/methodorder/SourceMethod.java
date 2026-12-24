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

/**
 * A method or constructor declaration found in a Java source file.
 *
 * @param sourceFile the source file containing the declaration
 * @param ownerName the binary name of the declaring type, or an empty string for anonymous types
 * @param name the declared name
 * @param parameterTypes the raw simple parameter type names
 * @param line the line of the declared method name
 * @param column the column of the declared method name
 * @param endLine the last line of the declaration
 * @param constructor whether this declaration is a constructor
 * @param apiVisible whether the declaration is public or protected
 * @param staticMethod whether the declaration is static
 */
record SourceMethod(
  Path sourceFile, String ownerName, String name, List<String> parameterTypes, int line, int column,
  int endLine, boolean constructor, boolean apiVisible, boolean staticMethod
) {

  int parameterCount() {
    return parameterTypes.size();
  }

  boolean containsLine(int candidateLine) {
    return line <= candidateLine && candidateLine <= endLine;
  }

  boolean isBefore(SourceMethod other) {
    return line < other.line || line == other.line && column < other.column;
  }

  boolean sameDeclaration(SourceMethod other) {
    return sourceFile.equals(other.sourceFile) && line == other.line && column == other.column;
  }
}
