# Spec Delta

## ADDED Requirements

### Requirement: The plain jar does not replace the shaded jar

The build of `processor` SHALL write the plain jar and the shaded jar to different files. The shaded jar SHALL keep the main file name, without a classifier. The plain jar SHALL NOT be a published artifact.

#### Scenario: The plain jar is built after the shaded jar
- **WHEN** the shaded jar exists and the plain jar of `processor` is built
- **THEN** the main jar file still contains the relocated classes

#### Scenario: Both jars are built in one command
- **WHEN** all plain jars and all shaded jars are built in one Gradle command
- **THEN** the build succeeds

#### Scenario: The metadata lists only the shaded jar
- **WHEN** the Gradle module metadata of `processor` is inspected
- **THEN** no variant lists the plain jar
