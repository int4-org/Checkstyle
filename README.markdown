# Checkstyle

Custom Checkstyle checks used by int4 projects.

## `checkstyle-core`

Contains the custom Checkstyle module:

- `org.int4.checkstyle.BracingCheck`: enforces the project bracing style.
- `org.int4.checkstyle.NoSpaceAfterKeywordCheck`: requires keywords like `if` and `for` to be immediately followed by their opening parenthesis.
- `org.int4.checkstyle.NoSpaceAfterCastCheck`: requires casts like `(long)width` to be immediately followed by the cast expression.
- `org.int4.checkstyle.MethodOrderCheck`: requires a method that calls another method in the same type to be declared before it.
