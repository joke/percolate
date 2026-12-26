# Spec Delta

## ADDED Requirements

### Requirement: A source path names the parameter and not its key

A source path SHALL use the name of an `@Ambient` parameter. The key SHALL only connect it with the parameters of conversion methods.

#### Scenario: A parameter with a key
- **WHEN** a method has the parameter `@Ambient("tenant") Context ctx`, and a binding declares the source `ctx.id`
- **THEN** the generated code reads the value from `ctx`
