# Checkstyle

[![Maven Central Version](https://img.shields.io/maven-central/v/org.int4.checkstyle/parent)](https://mvnrepository.com/artifact/org.int4.checkstyle)
[![Build Status](https://github.com/int4-org/Checkstyle/actions/workflows/maven.yml/badge.svg?branch=master)](https://github.com/int4-org/Checkstyle/actions)
[![Coverage](https://codecov.io/gh/int4-org/Checkstyle/branch/master/graph/badge.svg?token=QCNNRFYF98)](https://codecov.io/gh/int4-org/Checkstyle)
[![License](https://img.shields.io/badge/License-MIT-blue.svg)](https://opensource.org/licenses/MIT)
[![javadoc](https://javadoc.io/badge2/org.int4.checkstyle/parent/javadoc.svg)](https://javadoc.io/doc/org.int4.checkstyle/parent)

Custom Checkstyle checks used by int4 projects.

## `checkstyle-core`

Contains the custom Checkstyle module:

- `org.int4.checkstyle.BracingCheck`: enforces the project bracing style.
- `org.int4.checkstyle.NoSpaceAfterKeywordCheck`: requires keywords like `if` and `for` to be immediately followed by their opening parenthesis.
- `org.int4.checkstyle.NoSpaceAfterCastCheck`: requires casts like `(long)width` to be immediately followed by the cast expression.
- `org.int4.checkstyle.MethodOrderCheck`: requires a method that calls another method in the same type to be declared before it.
