# Spec Delta

## ADDED Requirements

### Requirement: The matrix covers subtypes

The matrix SHALL contain rows for a source of each declared subtype, a subtype of a declared subtype, a value without a branch, and an absent source. It SHALL run each of them for each generated form.

#### Scenario: The same result for each form
- **WHEN** one mapper is compiled with `--release 11`, 17 and 21
- **THEN** each source value gives the same result

#### Scenario: A value without a branch
- **WHEN** a row passes a subtype that no branch declares
- **THEN** the row expects the result of the "otherwise"
