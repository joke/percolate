# Spec Delta

## ADDED Requirements

### Requirement: The options for unmapped properties

`-Apercolate.unmapped.target` and `-Apercolate.unmapped.source` SHALL accept `error`, `warn` and `ignore`, in upper or lower case. An absent or empty value SHALL be equal to `error` for the target and to `ignore` for the source. An unknown value SHALL be an error. The options SHALL be declared by the processor.

#### Scenario: The options are absent
- **WHEN** a mapper is compiled without the two options
- **THEN** the target has the level `ERROR`, and the source has the level `IGNORE`

#### Scenario: A strict project
- **WHEN** a project sets `-Apercolate.unmapped.source=error`
- **THEN** each mapper without an `@Unmapped` reports a source property that nothing reads as an error

#### Scenario: An unknown value
- **WHEN** a project sets `-Apercolate.unmapped.source=strict`
- **THEN** the compilation fails, and the error names the option and the permitted values
