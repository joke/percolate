# Tasks

Load the convention skills and `percolate-testing-conventions` before you write code. The earlier changes of the branch replace most of the engine. Before you start, compare this plan with the code, and correct it where a name or a rule is different.

## 1. The query

- [x] 1.1 Add rows to the behaviour matrix: `Box<A>` to `Box<C>`, a class with a generic base class as a source and as a target, a class of a different package with package-private members, two setters with different types in both orders, a private and a static method of the mapper, an abstract class, an inner class and a checked exception. Let the runner accept types of a second package. Verify that the present outcomes are recorded.
- [ ] 1.2 Add the query of design D1 to `ResolveCtx`. Verify with compile tests for a generic class, a generic base class, two levels of inheritance, `Box<@Nullable A>` and a raw type.
- [ ] 1.3 Add the rule of design D2. Verify with one test for each modifier, in the same package and in a different one, for a member and for its class.

## 2. The users of the query

- [ ] 2.1 Use the query for accessors and for the names of `binding-tree`. Verify with the rows of the matrix and with the text for a name that is not accessible (design D3).
- [ ] 2.2 Use the query for all forms of construction, and consider each setter (design D4). Verify with the rows, and with a Lombok builder in a different package.
- [ ] 2.3 Refuse classes that cannot be created. Verify with one test for each reason of the requirement.
- [ ] 2.4 Exclude private and static methods of the mapper from the index. Verify with the rows.
- [ ] 2.5 Verify with a search that no strategy reads members through javac types.

## 3. Documentation

- [ ] 3.1 Document generic beans and base classes, and remove the statement that such a property is not supported. Verify with a compiled example.

## 4. Full verification

- [ ] 4.1 Run `./gradlew check --no-configuration-cache` and verify that it passes. NEVER continue if there are violations.
- [ ] 4.2 Commit with `/commit-commands:commit`, signed off, as `fix!` with a `BREAKING CHANGE` footer for the SPI.
