# Checkstyle

[![Maven Central Version](https://img.shields.io/maven-central/v/org.int4.checkstyle/parent)](https://mvnrepository.com/artifact/org.int4.checkstyle)
[![Build Status](https://github.com/int4-org/Checkstyle/actions/workflows/maven.yml/badge.svg?branch=master)](https://github.com/int4-org/Checkstyle/actions)
[![Coverage](https://codecov.io/gh/int4-org/Checkstyle/branch/master/graph/badge.svg?token=QCNNRFYF98)](https://codecov.io/gh/int4-org/Checkstyle)
[![License](https://img.shields.io/badge/License-MIT-blue.svg)](https://opensource.org/licenses/MIT)
[![javadoc](https://javadoc.io/badge2/org.int4.checkstyle/parent/javadoc.svg)](https://javadoc.io/doc/org.int4.checkstyle/parent)

Custom Checkstyle checks and architecture test support used by int4 projects.

## `checkstyle-core`

Contains the custom Checkstyle modules:

- `org.int4.checkstyle.BracingCheck`: enforces the project bracing style, ignoring strings and comments when matching braces.
- `org.int4.checkstyle.NoSpaceAfterKeywordCheck`: requires keywords like `if` and `for` to be immediately followed by their opening parenthesis.
- `org.int4.checkstyle.NoSpaceAfterCastCheck`: requires casts like `(long)width` to be immediately followed by the cast expression; whitespace before a comment directly following the cast is allowed.
- `org.int4.checkstyle.CommentAwareParenPadCheck`: comment-aware `ParenPad` variant.
- `org.int4.checkstyle.CommentAwareMethodParamPadCheck`: comment-aware `MethodParamPad` variant.
- `org.int4.checkstyle.CommentAwareTypecastParenPadCheck`: comment-aware `TypecastParenPad` variant.
- `org.int4.checkstyle.CommentAwareNoWhitespaceBeforeCheck`: comment-aware `NoWhitespaceBefore` variant.
- `org.int4.checkstyle.CommentAwareNoWhitespaceAfterCheck`: comment-aware `NoWhitespaceAfter` variant.
- `org.int4.checkstyle.CommentAwareGenericWhitespaceCheck`: comment-aware `GenericWhitespace` variant.

The `CommentAware...` checks allow whitespace adjacent to comments; for example `if( /* disabled a == b */ c == 3)` is accepted.

## `method-order-archunit`

Contains `TieredMethodOrderAnalyzer`, which checks tiered method ordering using ArchUnit for call resolution and JavaParser for source declaration order:

- constructors and static factories returning the scanned type form the creation tier;
- public and protected methods form the API tier;
- package-private and private methods, and methods of local and anonymous types, form the internal tier;
- callers precede callees within a tier and from higher tiers to lower tiers;
- abstract methods and interface methods follow callee-before-caller.

## `checkstyle-test-support`

Contains shared test support for architecture and method-order tests:

- `PackagesShouldBeFreeOfCycles`: ArchUnit trait requiring package dependency graphs to be free of cycles.
- `NoUpperPackageDependencies`: ArchUnit trait forbidding dependencies on parent packages.
- `NoPublicInterfaceImplementations`: ArchUnit trait forbidding public concrete classes from publicly implementing public non-sealed interfaces in the same package.
- `VerifyAnalyzedPackage`: ArchUnit trait checking that a test analyzes its own package and that classes were analyzed.
- `DefaultArchitectureRules`: convenience bundle containing the individual architecture traits.
- `MethodOrderTestTrait`: JUnit trait running the tiered method-order analysis for the test's module and package.
- `MethodOrderAssertions`: helper for invoking the tiered method-order analysis directly.
