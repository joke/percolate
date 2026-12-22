# Spec Delta

## ADDED Requirements

### Requirement: component.model option is declared

`PercolateProcessor.getSupportedOptions()` SHALL include the string `"percolate.component.model"` in its returned set, alongside the existing supported options. `ProcessorOptions` SHALL declare the key as a constant. `ProcessorOptionsReader` SHALL be the only parser of the option.

#### Scenario: component.model option is declared
- **WHEN** `PercolateProcessor.getSupportedOptions()` is invoked
- **THEN** the returned set contains the string `"percolate.component.model"`

#### Scenario: The parsed value reaches its consumer on its own
- **WHEN** `ProcessorOptions` is inspected
- **THEN** it declares the `percolate.component.model` key constant
- **AND** it declares no component model field, because the class generation receives the parsed value separately
