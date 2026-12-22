# Proposal

## Why

The modules `lib/javapoet` and `processor` build two jars with the same file name. The `jar` task and the `shadowJar` task both write to `<module>-<version>.jar`. Thus `./gradlew :processor:jar` reports success, but it replaces the shaded jar with a plain jar that has no relocated classes. The command `./gradlew jar shadowJar` fails with an implicit dependency error.

## What Changes

- The plain jar of `lib/javapoet` and of `processor` gets the classifier `plain`.
- The shaded jar keeps its name and stays the only published main jar.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `javapoet-relocation`: the plain jar must not replace the relocated jar.
- `processor-dependency-shading`: the plain jar must not replace the shaded jar.

## Impact

- `lib/javapoet/build.gradle` and `processor/build.gradle`.
- Consumers see no change. The published artifacts, the POM and the Gradle metadata stay the same.
