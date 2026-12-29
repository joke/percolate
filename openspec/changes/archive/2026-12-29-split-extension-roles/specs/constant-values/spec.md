# Spec Delta

## MODIFIED Requirements

### Requirement: ConstantValue registers via ServiceLoader

`ConstantValue` SHALL be annotated `@AutoService(Extension.class)` and SHALL be discoverable through the standard `ServiceLoader<Extension>` lookup alongside the other built-ins, with no kind-ordering.

#### Scenario: ConstantValue is service-loadable
- **WHEN** `ServiceLoader.load(Extension.class)` is enumerated on the strategies-builtin classpath
- **THEN** an instance of `ConstantValue` is present
