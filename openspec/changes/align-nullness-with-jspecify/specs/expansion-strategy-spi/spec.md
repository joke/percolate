# Spec Delta

## MODIFIED Requirements

### Requirement: The produce demand gives the nullness of an element type

`ProduceDemand` SHALL give the nullness of an element type of the demanded container. The answer SHALL come from the single nullness rule of the processor, applied at the type that declares the mapper method. A strategy SHALL NOT read an annotation to find this nullness.

#### Scenario: An explicit annotation is found
- **WHEN** a strategy asks for the nullness of the element of `List<@Nullable B>`
- **THEN** the answer is `NULLABLE`

#### Scenario: A null-marked mapper
- **WHEN** a strategy asks for the nullness of the element of `List<B>` and the mapper is null-marked
- **THEN** the answer is `NON_NULL`

#### Scenario: A mapper without null marking
- **WHEN** a strategy asks for the nullness of the element of `List<B>` and nothing marks the mapper
- **THEN** the answer is the nullness that `percolate.nullness.default` selects
