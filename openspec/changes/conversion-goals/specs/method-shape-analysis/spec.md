# Spec Delta

## MODIFIED Requirements

### Requirement: Methods are never private, and static only in a genuine static context

No method in percolate's own sources SHALL be declared `private`: a `private` method is dispatched by
`invokespecial`, cannot be intercepted by a test double, and so is testable only through whatever calls it.
Constructors SHALL remain out of scope — a private constructor is required by the utility-class shape and is
never spied.

No method SHALL be `static` outside a context that compels it. The permitted contexts SHALL be matched as
**shapes**, never as name lists, so they cannot quietly accumulate members: a stateless utility holder
(including Lombok's `@UtilityClass`), a named constructor returning its own declaring type or an interface
that type implements, a framework-mandated static such as a Dagger `@Provides` method, the compiler-generated
enum `values`/`valueOf` pair, and `main`.

A named constructor is permitted because a test double over it could only return what the constructor it
wraps already returns; there is nothing to intercept.

#### Scenario: A private method fails the build

- **WHEN** a `private` method is declared in any module's main sources
- **THEN** PMD reports it and `check` fails

#### Scenario: A private constructor passes

- **WHEN** a class declares a `private` constructor to prevent instantiation
- **THEN** no violation is reported

#### Scenario: A named constructor passes

- **WHEN** a `static` factory returns its own declaring type, as `Rule.of` and `Premise.from` do
- **THEN** no violation is reported

#### Scenario: A utility holder passes

- **WHEN** a class carries Lombok's `@UtilityClass`, as `LiteralCoercion` does
- **THEN** its `static` methods are not reported

#### Scenario: An arbitrary static helper fails the build

- **WHEN** a `static` method is declared that is none of the permitted shapes
- **THEN** PMD reports it and `check` fails
