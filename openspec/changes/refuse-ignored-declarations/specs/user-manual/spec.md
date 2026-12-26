## ADDED Requirements

### Requirement: The manual documents mapping annotations on methods with a body

The page about the structure of a mapper SHALL state that a mapping annotation on a method with a body is a compile error, and that `@Ambient` on a parameter is allowed there. The migration section for release 2.0.0 SHALL list the break with its solution. The page for authors of extensions SHALL state that a reader is also called for these methods.

#### Scenario: A reader of the migration section
- **WHEN** a mapper with `@Map` on a `default` method does not compile after the update to 2.0.0
- **THEN** the migration section names the case and says to remove the annotation or the body
