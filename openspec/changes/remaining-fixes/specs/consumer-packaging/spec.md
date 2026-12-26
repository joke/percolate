## ADDED Requirements

### Requirement: The smoke module covers the reactive modules

The smoke module SHALL also depend via `annotationProcessor` on `project(':reactor')` and `project(':reactor-blocking')`, compile one reactive `@Mapper` beside its first one, and run it, so that the two modules are proven to load from the processor path.

#### Scenario: A reactive mapper in a consumer build
- **WHEN** `./gradlew check` runs
- **THEN** a mapper with a `Mono` and a `Flux` is generated and runs
