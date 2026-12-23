# Spec Delta

## ADDED Requirements

### Requirement: A return value without a source is a specific error

If a return value has no directive, no declared children and no implicit source, and no plan exists, the error SHALL state that the source of the return value is not declared. It SHALL name each parameter that the author can use and SHALL show `@Map(source = "…")` as the solution. The generic "no plan" message SHALL NOT replace it. The error SHALL name the method, because an error of a deferred mapper is positioned at the mapper type (see `processor`).

#### Scenario: Two mapped parameters
- **WHEN** a mapper declares `String text(UUID id, String other)` without a directive
- **THEN** the error names the method `text`, `id` and `other`, and shows `@Map(source = "id")`

#### Scenario: A container with two mapped parameters
- **WHEN** a mapper declares `List<String> list(List<String> a, List<String> b)` without a directive
- **THEN** the error names `a` and `b`, and it does not name an intermediate type such as `Stream`

#### Scenario: Only an ambient parameter
- **WHEN** a mapper declares `String text(@Ambient String prefix)` without a directive
- **THEN** the error states that the return value has no source and names `prefix`

#### Scenario: A constant return value
- **WHEN** a method with two mapped parameters declares `@Map(constant = "x")`
- **THEN** the compilation succeeds

### Requirement: The self-call error names the missing conversion

If a method has no plan because only a call of itself has the correct types, the error SHALL name the type of the source and the type of the return value, and SHALL state that a conversion between them is missing. It SHALL name only the source of the return value, and not the other parameters.

#### Scenario: A scalar conversion is missing
- **WHEN** a mapper declares `String text(UUID id, @Ambient Locale locale)` and no conversion exists
- **THEN** the error states that a conversion from `UUID` to `String` is missing, and it does not name `Locale`

#### Scenario: An element conversion is missing
- **WHEN** a mapper declares a method from `List<A>` to `List<B>` and no conversion from `A` to `B` exists
- **THEN** the error also names a conversion of the element type as a solution

## MODIFIED Requirements

### Requirement: The realisation renderer is the single renderer for refusals

The realisation renderer SHALL be the only component that turns recorded refusals into diagnostics. Having
descended to the deepest unsatisfied miss for an unreachable return root, it SHALL report the refusals recorded
on that `Value` **instead of** its generic "no producer" message, each positioned at the refusal's own
`Subject`.

A conversion mints its intermediates at the location of its demand. Thus, when the miss carries no refusal, the
renderer SHALL report the refusals of the nearest `Value` above it on the miss chain that has the same location.
When none of these carries a refusal, the generic message SHALL be reported unchanged.

The renderer SHALL treat a refusal as opaque text plus a position; it SHALL NOT inspect, classify, or
special-case a refusal by its origin.

#### Scenario: Refusals replace the generic message at the miss
- **WHEN** the deepest miss for an unreachable return root carries two refusals
- **THEN** both are reported, each at its own subject, and the generic "no plan for …" message is not reported for that root

#### Scenario: A miss with no refusal keeps the generic message
- **WHEN** neither the deepest miss nor a demand above it at the same location carries a refusal
- **THEN** the generic message naming the miss and its type is reported unchanged

#### Scenario: An intermediate has the refusal of its demand
- **WHEN** a `List<B>` demand carries a refusal, and the deepest miss is its intermediate `Stream<B>` without a refusal
- **THEN** the refusal of the `List<B>` demand is reported

#### Scenario: A refusal at a different location does not explain the miss
- **WHEN** the return value carries a refusal, and the deepest miss is its member `name` without a refusal
- **THEN** the generic message names `name`

#### Scenario: The renderer does not classify refusals
- **WHEN** the renderer processes a refusal
- **THEN** it reads only the message and the subject, branching on neither the producing strategy nor the refusal's cause

#### Scenario: Refusals off the miss chain are not rendered
- **WHEN** a reachable `Value` carries a refusal
- **THEN** no diagnostic is produced for it
