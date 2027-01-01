# Tasks

> Start only after #117 is merged, and with no other open branch (see the risks in the design).

Each group ends with a signed-off commit. Before it, `./gradlew :<module>:check --no-configuration-cache` passes for each module that the group changes.

## 1. The built-in extensions

- [ ] 1.1 Move `SwitchStyle` to `io.github.joke.percolate.spi.builtins`, next to `SwitchStyles`, with a `//` comment in place of the Javadoc (design D6). Verify with `SwitchStylesSpec` and `EnumConversionSpec`, and that `spi` contains no `SwitchStyle`.
- [ ] 1.2 Move `io.github.joke.percolate.spi.builtins` to `io.github.joke.percolate.builtins` in the main and test sources of `strategies-builtin`, with the specs, the fixtures, each `package-info.java` of the test sources, the service file and the names in strings (design D3, D8). Commit it apart from 1.1. Verify that a search for `spi.builtins` and `spi/builtins` outside of `openspec/` finds only `architecture-tests`, and that the numbers of unit tests and integration tests are equal to those before the move.
- [ ] 1.3 Change `BUILTINS` in `Packages`, and move the violators in `archRulesTest` to `io.github.joke.percolate.builtins.violators`. Put it in the commit of 1.2. Verify with `:architecture-tests:check`, and that the search of 1.2 finds nothing.
- [ ] 1.4 Verify with `git diff` that an expected text changed only its package names or the order of routes from different modules (design D4).

## 2. The rule for the SPI

- [ ] 2.1 Add a negative fixture in a subpackage of `io.github.joke.percolate.spi` that depends on the engine, and a feature in `ModuleLayeringRulesSpec`. Verify that the feature fails with the rule of today.
- [ ] 2.2 Let `spi-depends-on-neither-side` examine the SPI with its subpackages, and keep one constant for the SPI in `Packages` (design D5). Verify that the feature of 2.1 passes, and with `checkArchRules` of `spi`.

## 3. The packages of the SPI

- [ ] 3.1 Move the types to the packages of design D1, with their specs, and change the imports in all modules, in the test sources and in the stubs of `archRulesTest`. Make no member `public` for it. Verify that all modules compile, and that the package `io.github.joke.percolate.spi` contains exactly the seven types of the design.
- [ ] 3.2 Verify that each package of `spi` and of `strategies-builtin` has a `package-info.class` with `@NullMarked` in the main classes, and that each package of `strategies-builtin/src/test/java` and `spi/src/test/java` has its hand-written file.
- [ ] 3.3 Verify with `git diff -M` that the commit contains only moves, `package` lines, imports, names in strings and the format of the imports.

## 4. The Javadoc

- [ ] 4.1 Correct the Javadoc of the types in design D7. Verify that a search in `spi/src/main` for `design D`, `of change`, `the stage`, `the composer` and `the core` finds nothing.
- [ ] 4.2 Read the Javadoc of each other type of the SPI for a reason that only the engine needs, and for a `{@link}` that needs an import only for the Javadoc. Verify with `:spi:javadoc`, without a new warning.

## 5. The manual

- [ ] 5.1 Add the package to each row of the table "Select a role" in `extending.adoc`, and name the packages `code`, `method` and `type` after it. Verify that the text names each package of design D1.
- [ ] 5.2 Add a section about the packages to the migration page: the table of design D1, the new package of the built-in extensions, `SwitchStyle`, and that the service keeps its name. Verify that it names each public type of `spi` exactly one time.
- [ ] 5.3 Verify both pages with the Antora build. It fails in a linked worktree, so run it in the main directory or in a clone.

## 6. Full verification

- [ ] 6.1 Verify with `git diff` against the start of the change that no generated code in an expected text changed.
- [ ] 6.2 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 6.3 Commit with `/commit-commands:commit`, signed off. Verify with `git log -1` that the sign-off exists.

## Workflow follow-up

- Archive this change after verification.
- Correct the Purpose paragraph of `expansion-strategy-spi` and `builtin-strategy-unit-tests` by hand if it names an old package. A delta cannot change it.
