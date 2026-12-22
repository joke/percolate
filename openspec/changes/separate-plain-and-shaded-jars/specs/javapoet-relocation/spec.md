# Spec Delta

## ADDED Requirements

### Requirement: The plain jar does not replace the relocated jar

The build of `percolate-javapoet` SHALL write the plain jar and the relocated jar to different files. The relocated jar SHALL keep the main file name, without a classifier. The plain jar SHALL NOT be a published artifact.

#### Scenario: The plain jar is built after the relocated jar
- **WHEN** the relocated jar exists and the plain jar of `percolate-javapoet` is built
- **THEN** the main jar file still contains the relocated classes

#### Scenario: Both jars are built in one command
- **WHEN** all plain jars and all relocated jars are built in one Gradle command
- **THEN** the build succeeds

#### Scenario: The metadata lists only the relocated jar
- **WHEN** the Gradle module metadata of `percolate-javapoet` is inspected
- **THEN** no variant lists the plain jar
