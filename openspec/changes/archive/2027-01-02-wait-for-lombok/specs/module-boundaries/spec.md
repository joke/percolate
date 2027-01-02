# Spec Delta

## MODIFIED Requirements

### Requirement: The engine reads no annotations at all

No class in the engine SHALL call `getAnnotationMirrors()`, `getAnnotation(Class)`, or otherwise inspect an
annotation, also not in the graph, expansion or generation packages. Annotation reading belongs to the directive
readers, the single nullability resolver and the detection of Lombok, all outside the engine.

An import-based rule cannot catch a match by name, so this is stated apart from the rule above.

#### Scenario: The engine calls no annotation-reading API
- **WHEN** the architecture test analyses the engine packages
- **THEN** it finds no call to `getAnnotationMirrors()` or `getAnnotation(Class)`

#### Scenario: The nullability resolver is unaffected
- **WHEN** the architecture test analyses the nullability resolver
- **THEN** its annotation reading is permitted, because it lies outside the engine packages

#### Scenario: A name-matched annotation is caught
- **WHEN** an engine class matches an annotation by simple name without importing it
- **THEN** the architecture test fails, because the rule targets the reading API rather than the import

#### Scenario: The detection of Lombok is unaffected
- **WHEN** the architecture test analyses the detection of Lombok, in the package `processor.lombok`, which looks only for
  annotations of Lombok to decide about the round and interprets no mapping
- **THEN** its annotation reading is permitted, because it lies outside the engine packages
