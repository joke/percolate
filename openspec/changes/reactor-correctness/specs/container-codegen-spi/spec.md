# Spec Delta

## ADDED Requirements

### Requirement: A target sequence can read a source sequence itself

A sequence MAY read a source sequence of a different kind into its own intermediate type. Percolate SHALL then map the elements on that intermediate type, and SHALL open the source with its own operation if the target does not read it. A sequence reads no source itself by default.

#### Scenario: A sequence that reads the source
- **WHEN** a `List<A>` feeds a `Flux<C>`
- **THEN** the `Flux` reads the list, and the elements are converted on the `Flux`

#### Scenario: A sequence that does not read the source
- **WHEN** a `List<A>` feeds a `Set<C>`
- **THEN** the elements are converted on the stream of the list
