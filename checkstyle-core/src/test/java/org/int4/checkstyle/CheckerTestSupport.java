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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import com.puppycrawl.tools.checkstyle.Checker;
import com.puppycrawl.tools.checkstyle.DefaultConfiguration;
import com.puppycrawl.tools.checkstyle.api.AbstractCheck;
import com.puppycrawl.tools.checkstyle.api.AuditEvent;
import com.puppycrawl.tools.checkstyle.api.AuditListener;
import com.puppycrawl.tools.checkstyle.api.CheckstyleException;

final class CheckerTestSupport {
  private CheckerTestSupport() {
  }

  @SafeVarargs
  static List<String> validate(Path tempDir, String source, Class<? extends AbstractCheck>... checkClasses)
    throws IOException, CheckstyleException {

    Path file = tempDir.resolve("Test.java").toAbsolutePath();

    Files.writeString(file, source, StandardCharsets.UTF_8);

    DefaultConfiguration checkerConfig = new DefaultConfiguration("Checker");
    DefaultConfiguration treeWalkerConfig = new DefaultConfiguration("TreeWalker");

    for(Class<? extends AbstractCheck> checkClass : checkClasses) {
      treeWalkerConfig.addChild(new DefaultConfiguration(checkClass.getName()));
    }

    checkerConfig.addChild(treeWalkerConfig);

    List<String> violations = new ArrayList<>();
    Checker checker = new Checker();

    checker.setModuleClassLoader(CheckerTestSupport.class.getClassLoader());
    checker.configure(checkerConfig);
    checker.addListener(new AuditListener() {
      @Override
      public void auditStarted(AuditEvent event) {
      }

      @Override
      public void auditFinished(AuditEvent event) {
      }

      @Override
      public void fileStarted(AuditEvent event) {
      }

      @Override
      public void fileFinished(AuditEvent event) {
      }

      @Override
      public void addError(AuditEvent event) {
        violations.add(event.getLine() + ": " + event.getViolation().getKey());
      }

      @Override
      public void addException(AuditEvent event, Throwable thrown) {
        throw new AssertionError(thrown);
      }
    });

    checker.process(List.of(file.toFile()));
    checker.destroy();

    return violations;
  }
}
