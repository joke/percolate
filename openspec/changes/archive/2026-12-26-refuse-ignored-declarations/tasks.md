# Tasks

## 1. Refuse the declarations

- [x] 1.1 Find the methods of the mapper with a body, and let the sink say whether it holds a mapping declaration. Verify with unit tests for each kind of declaration.
- [x] 1.2 Add the stage that reports one error for each such method, and add it to the discovery. Verify with unit tests.

## 2. Compile tests

- [x] 2.1 Verify the text and the position for `@Map`, a malformed `@Map`, a repeated `@Map`, `@MapEnum`, `@Unset` and `@MapSubtype` on a `default` method.
- [x] 2.2 Verify `public`, `protected`, `private`, `static` and `final` methods of an abstract class, and an inherited method.
- [x] 2.3 Verify that an overridden declaration and an `@Ambient` parameter are no error, and that the errors of other methods are still reported.

## 3. Documentation

- [x] 3.1 State the rule on the mapper structure page and on the page for authors of extensions, and add the break to the migration page. Verify that the manual builds.

## 4. Final check

- [x] 4.1 Run `./gradlew check --no-configuration-cache`. Verify that there are no violations.
