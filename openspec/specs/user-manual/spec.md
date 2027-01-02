# User Manual Spec

## Purpose

Defines the hosted, single-version Antora user manual for percolate. The manual is the integrated place a Java developer learns how to add percolate to a project (Maven and Gradle) and write a bean mapper, and it secondarily serves strategy authors via an Extending / SPI section. It builds as an Antora AsciiDoc site from `HEAD` alone — deliberately unversioned, with no version selector and no version segment in page URLs (no `mike`, `gh-pages`, committed HTML, or tag aggregation) — and deploys to GitHub Pages on every push to `main`. Install snippets name the latest release tag, derived at build time, so a single-version site still points readers at a published artifact. The documented feature set drives the end-to-end test set (see `e2e-test-architecture`), not the other way around: every feature section is backed by a compiled, behaviourally-asserted fixture, and every documented code example — input and generated output alike — is single-sourced via `include::` from that fixture, so a published snippet cannot silently drift from the code CI compiles. Each feature page is co-located in the module that owns its strategy, reaching the single Antora component via a collector `scan` import; `docs/` itself retains only the spine.

## Requirements

### Requirement: The user manual builds as an Antora site

The repository SHALL define an Antora documentation component under `docs/` (a `docs/antora.yml`
component descriptor and a `docs/modules/ROOT/` module with `nav.adoc` and `pages/`) plus a root
`antora-playbook.yml`, such that running the Antora site generator produces a static HTML site. A build
that contains an unresolved `include::`, a broken cross-reference, or a missing navigation target SHALL
fail rather than emit a silently incomplete site. The site generator's failure tolerance SHALL be
configured so that a reported problem at warning level or above causes a non-zero exit; reporting a
problem while exiting successfully SHALL NOT be permitted. A build that does not exit successfully SHALL
NOT publish.

#### Scenario: A clean tree builds a site
- **WHEN** the Antora site generator runs against `antora-playbook.yml` on a clean checkout
- **THEN** it exits successfully and emits a site whose landing page and navigation resolve

#### Scenario: A broken include fails the build
- **WHEN** a page references an `include::` target or `xref:` that does not resolve
- **THEN** the Antora build reports the failure and does not exit successfully

#### Scenario: A reported problem cannot pass silently
- **WHEN** the site generator logs a problem at warning level or above
- **THEN** the build exits non-zero rather than emitting a site and reporting success

#### Scenario: A failed docs build does not deploy
- **WHEN** the documentation build does not exit successfully
- **THEN** no site artifact is published to GitHub Pages and the previously published site remains in place

### Requirement: The site navbar carries no placeholder demo content

The site's top navbar SHALL NOT contain the stock `antora-ui-default` UI bundle's placeholder demo content
(the "Home" link, "Products" dropdown, "Services" dropdown, and "Download" button, each pointing at a dead
`href="#"`), nor the mobile burger control that toggled that content open (removed with it, since its
target no longer exists and the bundle's own toggle script dereferences that target unconditionally). The
real navbar brand link (site title) and the search box SHALL be preserved unchanged. No replacement nav item
SHALL be added in place of the removed placeholder content. The site carries no version selector at all
(see "The site is single-version and unversioned"), so this requirement has no interaction with one; the
bundle's version-dropdown partials are left on their stock, upstream-maintained path regardless.

#### Scenario: The built site's navbar has no placeholder demo links
- **WHEN** the Antora site is built and its rendered header is inspected
- **THEN** it contains no "Products" dropdown, no "Services" dropdown, no "Download" button, and no mobile
  burger control
- **AND** the site title/brand link and the search box are still present

#### Scenario: The navbar override does not touch version-dropdown chrome
- **WHEN** the UI bundle overlay used to remove the placeholder navbar is inspected
- **THEN** it replaces only the header partial containing the placeholder content, leaving the UI bundle's
  version-dropdown partials on their stock, unmodified path

### Requirement: The site is single-version and unversioned

The user manual SHALL be published as exactly one version — the current state of the default branch — with
no version selector and no version segment in page URLs. `antora-playbook.yml` SHALL source content only
from `HEAD`, and `docs/antora.yml` SHALL declare an unversioned component. The playbook SHALL NOT filter or
aggregate release tags, and the site SHALL NOT be assembled from a `gh-pages` branch, committed HTML, or
any non-git versioning tool.

#### Scenario: Only HEAD is aggregated
- **WHEN** the playbook's content sources are inspected
- **THEN** the sole source is this repository at `HEAD` with `start_path` pointing at `docs`
- **AND** no tag filter is configured

#### Scenario: Release tags do not produce additional versions
- **WHEN** the site is built in a repository that has release tags
- **THEN** exactly one version is produced and no tag appears as a selectable version

#### Scenario: Page URLs carry no version segment
- **WHEN** a built page's URL is inspected
- **THEN** it contains no version path segment between the component name and the page name

### Requirement: The site deploys to GitHub Pages only on release

The repository SHALL define `docs` and `deploy` jobs in `.github/workflows/release.yml` that run
only when the `release-please` job reports `release_created`, building the Antora site and
publishing it to GitHub Pages via `actions/upload-pages-artifact` and `actions/deploy-pages`. No
other trigger — including an ordinary push to `main` that does not cut a release, or an
updated-but-unmerged release PR — SHALL cause the docs site to build or deploy.

The `docs` and `deploy` jobs SHALL check out `ref: ${{ needs.release-please.outputs.tag_name }}`
(the release tag), not the `main` branch HEAD at pipeline time, so the published manual and its
install-snippet version reflect exactly the released commit. The `docs`/`deploy` job pair SHALL
check out full git history (`fetch-depth: 0`) so the latest release tag remains reachable for the
install-snippet version derivation (see "Install snippets advertise the latest released version").

The `deploy` job SHALL grant `pages: write` and `id-token: write` permissions and SHALL run in the
`github-pages` environment with `concurrency: group: pages` (matching its prior configuration in
`build.yml`). The advertised documentation URL SHALL stay consistent across `README.md` and
`.github/settings.yml`.

`.github/workflows/build.yml` SHALL NOT define a `docs` or `deploy` job: no docs build or Pages
deploy SHALL run on a pull request or an ordinary push to `main`.

#### Scenario: Ordinary merge does not build or deploy docs
- **WHEN** a commit merges into `main` without triggering `release_created`
- **THEN** no docs build runs and no Pages deployment occurs

#### Scenario: A release triggers a docs deploy
- **WHEN** the release-please job reports `release_created = true` for a merged release PR
- **THEN** the `docs` job builds the Antora site checked out at the release tag, and the `deploy`
  job publishes it to GitHub Pages

#### Scenario: Workflow has the permissions Pages requires
- **WHEN** the `deploy` job in `release.yml` is inspected
- **THEN** it declares `pages: write` and `id-token: write`, runs in the `github-pages` environment,
  and both `docs` and `deploy` check out with `fetch-depth: 0` at `tag_name`

#### Scenario: The advertised URL is consistent
- **WHEN** `README.md`'s documentation link and `.github/settings.yml`'s `homepage` are compared
- **THEN** both point at the same GitHub Pages base URL

#### Scenario: A failing docs build does not deploy or publish
- **WHEN** the Antora build fails during the `docs` job on a release
- **THEN** the `deploy` job does not run, the previously published site is left untouched, and the
  Maven Central `publish` job does not run either

#### Scenario: build.yml carries no docs job
- **WHEN** `.github/workflows/build.yml` is inspected
- **THEN** it defines no `docs` or `deploy` job; only `check` runs there

### Requirement: The manual covers the bean-mapping consumer topics

The manual SHALL contain pages that document, for a Java developer mapping beans: project integration with
**both Maven and Gradle**; a quick-start minimal mapper; basic mapper structure (which methods are
discovered versus skipped), including a worked example of an **abstract-class `@Mapper`** and a worked
example of **cross-supertype method discovery** (an unannotated interface's abstract and `default` methods,
implemented by an `@Mapper` abstract class that adds its own abstract and concrete methods); the `@Map`
annotation including `target`, `source`, `constant`, and `defaultValue`, and stating that a member is in
effect exactly when it is **written** — an empty string being a written value, distinct from omitting the
member; nested target and source path chains; **path access over getters, record accessors, and public
fields**; **collection mapping shown as a progression with a worked example per container mechanism** —
same-kind (`List<X>→List<Y>`), cross-kind conversion (`Set→List`), a stream intermediate (`Stream→Set`), and
presence composed inside/outside a container; **Optional mapping** (wrapping, unwrapping, and composed with
containers); **default values and JSpecify nullability crossings**; conversion methods; and default-method
conversions. Each feature section SHALL show a worked example, not a prose-only assertion of support.

The manual SHALL NOT document a sentinel constant as part of the presence rule.

#### Scenario: Integration documents both build tools
- **WHEN** the integration page is read
- **THEN** it shows adding percolate via the BOM, starter, and annotations for **both** Maven and Gradle

#### Scenario: The presence rule is documented without a sentinel
- **WHEN** the `@Map` page's presence discussion is read
- **THEN** it explains that a member is in effect when written, with an empty string being a written value
- **AND** it mentions no sentinel constant

### Requirement: Install snippets advertise the latest released version

The version rendered into the manual's dependency and install snippets SHALL be derived at build time from
the repository's latest release tag, not hand-maintained in a descriptor. It SHALL be the latest released
version rather than the in-development version, so that a snippet never advertises an unpublished artifact.
Where no release tag is reachable, the rendered value SHALL be visibly not a release version rather than a
plausible-looking one.

#### Scenario: The rendered version matches the latest release tag
- **WHEN** the site is built in a repository whose latest release tag is `v1.2.3`
- **THEN** the manual's install snippets render `1.2.3`

#### Scenario: An in-development version is never advertised
- **WHEN** the site is built from a commit past the latest release tag
- **THEN** the install snippets still render the latest released version, not a `-SNAPSHOT` version

#### Scenario: No hardcoded version remains in the component descriptor
- **WHEN** `docs/antora.yml` is inspected
- **THEN** it declares no literal version value for the install-snippet attribute

#### Scenario: @Map members are fully documented
- **WHEN** the `@Map` page is read
- **THEN** it documents `target`, `source`, `constant`, and `defaultValue`, and states the `UNSET`
  presence rule (an empty string is present, not absent)

#### Scenario: Collections are shown by worked example per mechanism
- **WHEN** the collections page is read
- **THEN** it shows a worked example with generated output for same-kind mapping (`List<X>→List<Y>`),
  cross-kind conversion (`Set→List`), a stream intermediate (`Stream→Set`), and presence composed with a
  container — not a prose-only table of supported kinds

#### Scenario: Optionals, defaults, and nullness are documented with examples
- **WHEN** the manual's navigation is read
- **THEN** it includes an Optionals page and a defaults-and-nullness page, each with a worked,
  single-sourced example

#### Scenario: Path access covers fields and records
- **WHEN** the path-access content is read
- **THEN** it shows percolate reading a getter, a record accessor, and a public field, in one section
  named for the user-facing capability

#### Scenario: Conversion and default-method topics are present
- **WHEN** the manual's navigation is read
- **THEN** it includes a conversion-methods page and a default-method-conversions page

#### Scenario: An abstract-class mapper is documented with a worked example
- **WHEN** the mapper-structure page's abstract-class section is read
- **THEN** it shows a real, compiled `@Mapper abstract class` example and the generated `*Impl` that
  `extends` it, single-sourced from a compiled fixture

#### Scenario: Cross-supertype method discovery is documented with a worked example
- **WHEN** the mapper-structure page's hierarchies section is read
- **THEN** it shows an unannotated interface with one abstract method and one `default` method, implemented
  by an `@Mapper` abstract class that adds its own abstract method and its own concrete method
- **AND** the shown complete generated impl implements both abstract methods (the inherited one and the
  class's own), while the `default` method and the concrete class method are not regenerated

### Requirement: Code examples are single-sourced from compiling fixtures

Every code example that demonstrates mapper behavior SHALL be brought into the manual via AsciiDoc
`include::` from a fixture that the build compiles, rather than inlined as literal prose. The fixture SHALL
be **owned by the module that compiles it** (under that module's `src/test/resources`) and reach the Antora
content catalog via the **antora-collector `scan`** import — not via a cross-tree Gradle `srcDir` that
reaches from one module into another module's or the docs tree. A change that breaks such a fixture SHALL
break the build, so a published example cannot silently diverge from compiled code.

#### Scenario: Behavioral examples are included, not inlined
- **WHEN** a page presents a mapper example that asserts runtime behavior
- **THEN** the example body is an `include::` of a fixture source file, not hand-inlined code

#### Scenario: A broken fixture breaks the build
- **WHEN** an included fixture no longer compiles
- **THEN** the build fails before the site is published

#### Scenario: Fixtures are owned by their module, not the docs tree
- **WHEN** a behavioural example's fixture is located
- **THEN** it resides in the owning module's test sources and reaches the site via the collector, with no
  cross-module `srcDir` reaching into the docs tree

### Requirement: Conversion-method and default-method examples are backed by end-to-end tests

The change SHALL add two end-to-end Spock specs that compile a real `@Mapper`: one using a second
single-parameter `@Mapper` method as a conversion bridge, and one using a `default` method as a conversion
bridge. Each SHALL assert that the generated mapper invokes the corresponding method. The manual's
conversion-methods and default-method-conversions examples SHALL `include::` the fixtures these tests
exercise.

#### Scenario: Conversion-method e2e proves the bridge is called
- **WHEN** the conversion-method end-to-end spec compiles its mapper
- **THEN** generation succeeds and the generated source invokes the conversion method

#### Scenario: Default-method e2e proves the default is called
- **WHEN** the default-method end-to-end spec compiles its mapper
- **THEN** generation succeeds and the generated source invokes the `default` conversion method

### Requirement: The documentation toolchain is a Gradle-provisioned Antora build

The site build SHALL be provisioned and run by the `org.antora` Gradle plugin on a managed Node runtime, so
a contributor builds the manual with `./gradlew antora` using the same toolchain CI uses, requiring no
system Node. The plugin SHALL declare the Antora version and SHALL install the `@antora/collector-extension`
via its `packages` map (in Antora's own Node context). `.mise.toml` SHALL NOT pin an Antora npm tool.

#### Scenario: Antora is provisioned by the Gradle plugin
- **WHEN** the root build is inspected
- **THEN** it applies `org.antora`, configures the Antora version, the playbook, and the collector extension
  in `packages`, and `.mise.toml` declares no Antora npm tool

#### Scenario: The manual builds via Gradle
- **WHEN** `./gradlew antora` runs
- **THEN** the plugin provisions Node, installs Antora and the collector, and produces the static site

### Requirement: Documented generated output is single-sourced from real generation

Where a page shows the code percolate generates for an example, that output SHALL be brought in via
`include::` from real generated source — produced by compiling the example with documentation tags enabled
— and never hand-typed as prose. The displayed region SHALL be selected by an AsciiDoc tag the generator
emits around **whole generated methods**, so a per-method snippet renders the **complete method** (its
signature and body), not a bare body fragment, and SHALL be brought in with indentation normalised to the
left margin (`indent=0`). Where a page instead shows a whole generated class listing, it SHALL be brought in
such that the generator's `// tag::`/`// end::` marker comments do not appear in the rendered snippet (for
example via `tags=**`). A page SHALL either single-source its shown output this way or show no output at all;
a hand-written block claimed to be generated code is not permitted. This SHALL hold for **every** page in the
manual, not a subset.

#### Scenario: Shown output comes from real generation
- **WHEN** a page shows the code generated for an example
- **THEN** the shown block is an `include::` (by tag) of generated source materialised from compiling that
  example, not hand-inlined code

#### Scenario: A per-method snippet shows the complete, correctly-indented method
- **WHEN** a page shows a single generated method via a tagged `include::`
- **THEN** the rendered snippet includes the method's signature line (not only its body statements)
- **AND** its first line begins at the left margin (no leaked in-class indentation)

#### Scenario: A whole-class listing carries no tag-marker noise
- **WHEN** a page shows a complete generated class listing single-sourced from real generation
- **THEN** no `// tag::…[]` or `// end::…[]` marker comment appears in the rendered snippet

#### Scenario: No hand-typed generated output remains on any page
- **WHEN** every page in the manual is inspected
- **THEN** no page hand-writes a block presented as percolate's generated output — the previously hand-typed
  output blocks (conversion-methods, collections, map-annotation, reactive, and the rest) are all replaced
  by materialised `include::`s

### Requirement: Documented generated output survives a build-cache hit

Generated example output that pages `include::` SHALL be produced by a task that declares the directory it
writes as a task output, so that a build-cache hit restores those files rather than silently skipping their
creation. A build in which the producing tasks are satisfied from the build cache SHALL yield the same
complete site as a build in which they execute.

#### Scenario: A cache-satisfied build still produces a complete site
- **WHEN** the tasks that materialise generated doc examples are satisfied from the build cache, with their
  project build directories otherwise absent
- **THEN** the materialised example files are present before the site is generated
- **AND** the site builds successfully with every generated `include::` resolved

#### Scenario: Materialisation directories are declared outputs
- **WHEN** a task that materialises generated documentation examples is inspected
- **THEN** the directory it writes is registered as a declared output of that task

### Requirement: Feature pages are co-located in their owning module

Each feature's documentation page SHALL live in the module that owns the feature's strategy — `reactor` for
reactive, `reactor-blocking` for the blocking bridge, `strategies-builtin` for the basic features, `spi` for
Extending, `processor` for compile-time switches — reaching the single Antora `percolate` component via a
collector `scan` import. The `docs/` tree SHALL retain only the spine: the introduction, getting-started,
mapper-structure, and the navigation. Relocating a page SHALL NOT change the rendered site.

#### Scenario: A feature page lives with its module
- **WHEN** the source of the reactive-containers page is located
- **THEN** it resides under the `reactor` module and is imported into the manual by the collector, not
  authored under `docs/`

#### Scenario: The docs tree holds only the spine
- **WHEN** `docs/modules/ROOT/pages/` is inspected
- **THEN** it contains only the introduction, getting-started, mapper-structure, and navigation — every
  feature page lives in its owning module

### Requirement: The manual documents each compile-time processor option

The manual SHALL contain a compile-time-switches reference, co-located in the `processor` module, that
documents each processor option (e.g. `docTags`, `locals.final`/`locals.var`, `parameters.final`,
`methods.final`, `classes.final`, `nullness.annotations.nullable`, `debug.graphs`) with a worked example and the
**generated output that shows the option's effect**, single-sourced from real generation. The
`classes.final` entry SHALL note that its default changed from the previously unconditional final class.

#### Scenario: Each switch shows its effect
- **WHEN** the compile-time-switches page is read
- **THEN** each documented option shows an example and its materialised generated output demonstrating the
  option's effect

#### Scenario: The three finality switches appear in the switches reference
- **WHEN** the compile-time-switches reference is inspected
- **THEN** it documents `-Apercolate.parameters.final`, `-Apercolate.methods.final`, and
  `-Apercolate.classes.final`, each with a worked example and its materialised generated output
- **AND** the `classes.final` entry states that the generated class defaults to non-final, a change from
  prior behavior

### Requirement: Every documented feature is backed by a behavioural example

Every feature section in the manual SHALL be backed by a compiled fixture that is behaviourally asserted
(see `e2e-test-architecture`). A documented capability without a compiled, behaviourally-tested example
SHALL NOT ship, and a supported capability with no documentation section SHALL be recorded as a
documentation gap or a removal candidate via the change's feature→example census.

#### Scenario: A documented feature has a behavioural example
- **WHEN** any feature section is inspected
- **THEN** its example is a compiled fixture exercised by a behavioural e2e in the owning module

#### Scenario: An undocumented capability is flagged
- **WHEN** the feature→example census is reviewed
- **THEN** every supported user-facing mechanism either has a documentation section with an example or is
  explicitly recorded as a gap or removal candidate

### Requirement: The manual documents temporal (date/time) mapping

The manual SHALL contain a temporal-mapping feature page, co-located in the `strategies-builtin` module that
owns the temporal strategies and reaching the Antora component via the collector `scan` import. The page SHALL
document, at a user level: (1) automatic conversion across `java.util.Date`, `java.sql.*`, and `java.time.*`
including the two-hub / zone-bridge behaviour and the no-truncation guarantee (a hub never silently drops a
time-of-day; a `00:00:00` only ever comes from a date-only source); (2) `@Map(format = "…")` for `String ↔
temporal` parsing and rendering; (3) `@Map(zone = "…")` and the `-Apercolate.time.zone` compile-time switch,
including the fallback to the consumer's runtime `ZoneId.systemDefault()`. The page SHALL be named by the
user-facing feature, not by any implementation class. Every input snippet and every generated-output snippet on
the page SHALL be single-sourced via `include::` from the backing fixture (input) and from real generated
output (produced under `-Apercolate.docTags`), never hand-typed.

#### Scenario: The temporal page is co-located and single-sourced
- **WHEN** the temporal-mapping page is inspected
- **THEN** it resides in the `strategies-builtin` module's sources and reaches the site via the collector
- **AND** each shown input and generated-output block is an `include::` of a compiled fixture / real generated
  source, with no hand-typed block claimed to be generated

#### Scenario: The temporal feature is backed by a behavioural example
- **WHEN** the temporal-mapping page's example is built
- **THEN** a compiled fixture instantiates the generated mapper and asserts its runtime behaviour (a temporal
  conversion and a `@Map(format = …)` round-trip), and the page includes the real generated output

#### Scenario: The time.zone switch appears in the switches reference
- **WHEN** the compile-time-switches reference is inspected
- **THEN** it documents `-Apercolate.time.zone` with an example and the generated effect (a frozen
  `ZoneId.of("…")` vs the default runtime `ZoneId.systemDefault()`)

### Requirement: Reactive container mapping has a compiled example in the reactor module

The manual SHALL document reactive container mapping with a behavioural example whose fixture is owned by
and compiled in the `reactor` module — the only module where `Flux`/`Mono` mappers compile — backed by an
end-to-end spec, and imported into the manual via the collector like every other example.

#### Scenario: A reactive example is present and compiled in reactor
- **WHEN** the manual's reactive container content is read
- **THEN** it `include::`s a `Flux`/`Mono` mapper fixture owned by the `reactor` module and exercised by a
  reactor end-to-end spec

### Requirement: The manual documents enum mapping

The manual SHALL contain an enum-mapping feature page under the Conversions section, co-located in the module that
owns the enum conversion strategy and reaching the Antora component via the collector `scan` import. The page SHALL
document, at a user level: (1) that enum-to-enum mapping is declared as an abstract conversion method
(`Target toX(Source s)` with both types `enum`) whose body percolate generates, and that bean members of the target
enum bridge through it automatically; (2) automatic same-name constant matching for mirrored enums, needing no
directive; (3) `@MapEnum(source = "…", target = "…")` for per-constant overrides where names differ, and that extra
target constants are allowed while an uncovered source constant fails the build; (4) the `-Apercolate.switch.style`
compile-time switch (`AUTO` / `CLASSIC` / `ARROW`), the Java 11 classic-statement vs Java 14+ modern-expression
output, and that the modern expression omits `default` so a forgotten constant fails to compile. The page SHALL be
named by the user-facing feature, not by any implementation class. Every input snippet and every generated-output
snippet on the page SHALL be single-sourced via `include::` from the backing fixture (input) and from real generated
output (produced under `-Apercolate.docTags`), never hand-typed.

#### Scenario: The enum-mapping page is co-located and single-sourced
- **WHEN** the enum-mapping page is inspected
- **THEN** it resides in the enum-conversion strategy's owning module sources and reaches the site via the collector
- **AND** each shown input and generated-output block is an `include::` of a compiled fixture / real generated
  source, with no hand-typed block claimed to be generated

#### Scenario: The enum feature is backed by a behavioural example
- **WHEN** the enum-mapping page's example is built
- **THEN** a compiled fixture instantiates the generated mapper and asserts its runtime behaviour (a same-name
  mapping and a `@MapEnum` override mapping), and the page includes the real generated output

#### Scenario: The switch.style switch appears in the switches reference
- **WHEN** the compile-time-switches reference is inspected
- **THEN** it documents `-Apercolate.switch.style` with an example and the generated effect (a classic switch
  statement on Java 11 vs a `default`-free modern switch expression on Java 14+)

### Requirement: The manual documents multi-parameter mapper methods

The manual SHALL document that a mapper method may declare any number of parameters, each an independently
named source root, with a worked example showing two parameters of **different** types feeding different
targets and an example of one sub-target assembled from **both** parameter roots. It SHALL state that two
parameters of the same type are legal because every source path names its root. It SHALL state the rule for the
source of a return value: one mapped parameter is the implicit source, and with two or more the author names it.

The section SHALL live in `mapper-structure.adoc`, alongside the existing method-shape material, and SHALL
follow the existing single-sourcing rule: every snippet included from a compiling fixture via `tag`
regions, never hand-written into the page.

#### Scenario: The manual shows a multi-parameter worked example

- **WHEN** the mapper-structure page is read
- **THEN** it shows a mapper declaring two parameters with `@Map` directives rooted at each
- **AND** it shows the generated implementation for that mapper

#### Scenario: Same-typed parameters are documented as legal

- **WHEN** the multi-parameter section is read
- **THEN** it states that two parameters of the same type are legal and shows an example naming each root

#### Scenario: The snippets are single-sourced from a compiling fixture

- **WHEN** the multi-parameter snippets are inspected
- **THEN** each is an `include::` of a tag region in a fixture compiled by the ordinary build, not literal
  page text

#### Scenario: The source of a return value is documented

- **WHEN** the multi-parameter section is read
- **THEN** it shows a method with two mapped parameters that names the source of its return value with `@Map(source = "…")`, and its generated implementation

### Requirement: The manual documents @Ambient parameters

The manual SHALL document `@Ambient`: what an ambient parameter is, that it is keyed by parameter name with
the type verified, that `@Ambient("key")` renames the key, that a consumer declares `@Ambient` on its own
parameter to receive the value, and that ambients flow into container and element lambdas. It SHALL show a
worked example of a conversion method receiving an ambient — the case that multi-argument conversion methods
now permit — together with the generated output.

The manual SHALL state the three ambient errors (duplicate key, key/type mismatch, unbound key) and that an
unbound key is an error rather than a silently-skipped conversion method.

The manual SHALL note that an `@Ambient` parameter may also be used as an ordinary `@Map` source, and that it is
never a source without a name.

#### Scenario: The manual shows an ambient worked example

- **WHEN** the `@Ambient` section is read
- **THEN** it shows a mapper declaring an `@Ambient` parameter and a conversion method consuming it
- **AND** it shows the generated implementation passing the ambient argument through

#### Scenario: The manual documents the ambient error cases

- **WHEN** the `@Ambient` section is read
- **THEN** it names the duplicate-key, key/type-mismatch, and unbound-key errors
- **AND** it states that an unbound key fails the compilation rather than quietly deselecting the method

#### Scenario: The ambient example is backed by a behavioural test

- **WHEN** the `@Ambient` example fixture is inspected
- **THEN** it is compiled by the ordinary build and exercised by a `@Tag('integration')` Spock specification
  asserting the mapped result, per the existing "Every documented feature is backed by a behavioural example"
  requirement

#### Scenario: The manual states that an ambient is never an implicit source

- **WHEN** the `@Ambient` section is read
- **THEN** it states that percolate uses an ambient parameter only if a `@Map` or an `@Ambient` parameter names it

### Requirement: Builder examples are backed by end-to-end tests

The builder-assembly page's examples SHALL be single-sourced from real compiling fixtures whose generated output is materialised by an end-to-end test, so shown source and shown generated output cannot drift from what percolate actually emits. A broken fixture SHALL break the build rather than render a stale page.

#### Scenario: Shown output comes from real generation
- **WHEN** the generated output shown on the builder-assembly page is compared with the fixture's compiled output
- **THEN** they are the same text, included by tag rather than hand-typed

#### Scenario: A broken builder fixture breaks the build
- **WHEN** a builder documentation fixture stops compiling or its mapper stops generating
- **THEN** the docs build fails rather than publishing a stale example

### Requirement: Setter examples are backed by end-to-end tests

The setter-assembly page's examples SHALL be single-sourced from real compiling fixtures whose generated output is materialised by an end-to-end test, so shown source and shown generated output cannot drift from what percolate actually emits. A broken fixture SHALL break the build rather than render a stale page.

The fixture set SHALL include a bean that no other assembly form can satisfy, so the page cannot pass through a constructor or a builder by accident.

#### Scenario: Shown output comes from real generation
- **WHEN** the generated output shown on the setter-assembly page is compared with the fixture's compiled output
- **THEN** they are the same text, included by tag rather than hand-typed

#### Scenario: The fixture cannot pass through another form
- **WHEN** the setter documentation fixture is inspected
- **THEN** at least one documented bean declares no matching all-arguments constructor and no builder

#### Scenario: A broken setter fixture breaks the build
- **WHEN** a setter documentation fixture stops compiling or its mapper stops generating
- **THEN** the docs build fails rather than publishing a stale example

### Requirement: The compile-time switches reference documents the helper member options

The compile-time switches reference page SHALL document `percolate.helpers.visibility` and `percolate.helpers.static` alongside the existing switches, listing their accepted values, their defaults, and their effect, each with a worked example and its materialised generated output.

The reference SHALL state that both options apply to every member percolate generates on a mapper, that a generated field stays `final` regardless, and that the defaults reproduce the previous output.

#### Scenario: Both switches appear in the reference table and body
- **WHEN** the compile-time switches page is read
- **THEN** `percolate.helpers.visibility` and `percolate.helpers.static` appear in the switch table
- **AND** a section documents each option's accepted values, its default, and its effect

#### Scenario: Each switch shows its effect on real output
- **WHEN** the helper-option sections are read
- **THEN** each shows materialised generated output demonstrating the option's effect

#### Scenario: The field finality note is present
- **WHEN** the helper-option sections are read
- **THEN** they state that a generated field remains `final` under every setting

### Requirement: The manual documents dependency injection

The manual SHALL contain a dependency injection page, co-located in the `processor` module and reachable from the navigation. The page SHALL show each component model with its generated class. The generated output SHALL be single-sourced from real generation.

#### Scenario: Each model has generated output
- **WHEN** the dependency injection page is read
- **THEN** it shows the generated class for `spring`, `jakarta`, `javax` and `cdi`
- **AND** each class is included from output that an end-to-end test wrote

#### Scenario: The page is reachable and module-owned
- **WHEN** the navigation and the source location of the page are inspected
- **THEN** the navigation contains an entry for dependency injection
- **AND** the page source is under `processor/src/docs/`

### Requirement: The dependency injection page states the limits of the models

The dependency injection page SHALL state that Dagger and Guice users write the binding from the mapper interface to the generated class. It SHALL state that a Dagger component must have the `@Singleton` scope to use the `jakarta` or `javax` model. It SHALL state that CDI mappers have the dependent scope.

#### Scenario: The limits are documented
- **WHEN** the dependency injection page is read
- **THEN** it states the binding step for Dagger and Guice, the scope requirement for Dagger, and the scope of CDI mappers

### Requirement: The compile-time switches reference documents component.model

The compile-time switches reference SHALL document `percolate.component.model` with its accepted tokens, its default, and its two error conditions. It SHALL link to the dependency injection page.

#### Scenario: The switch appears in the reference table and body
- **WHEN** the compile-time switches page is read
- **THEN** `percolate.component.model` appears in the switch table with the default `default`
- **AND** a section lists the accepted tokens and the errors for an unknown token and a missing annotation, and links to the dependency injection page

### Requirement: The manual documents generic base mappers

The mapper structure page SHALL show a mapper that inherits a method from a generic base type, with its generated class. The example SHALL be single-sourced from a compiled fixture and from real generation.

#### Scenario: The generic base mapper is documented
- **WHEN** the mapper structure page is read
- **THEN** it shows a generic base type, a mapper that supplies the type arguments, and the generated method with the resolved types

### Requirement: The manual documents used mappers

The manual SHALL contain a page for used mappers, co-located in the `processor` module and reachable from the navigation. It SHALL show a used mapper and a used handwritten class with the generated class. The code and the output SHALL be single-sourced from compiled fixtures and real generation.

#### Scenario: Both kinds of used type are shown
- **WHEN** the page is read
- **THEN** it shows a mapper that uses a different mapper and a handwritten class, and the generated class

### Requirement: The used mappers page states the rules

The used mappers page SHALL state which methods of a used type are available, the precedence rules, and that cyclic declarations are an error.

#### Scenario: The rules are documented
- **WHEN** the page is read
- **THEN** it states that the mapper itself wins, that the order of `uses` decides next, and that a closer type match wins between different signatures
- **AND** it states a solution for two mappers that need each other

### Requirement: The dependency injection page documents used types

The dependency injection page SHALL show the constructor of a mapper with used types for the `default` model and for one DI model. It SHALL state the conditions under which the `default` model can create a used type.

#### Scenario: The constructors are documented
- **WHEN** the dependency injection page is read
- **THEN** it shows both constructors of the `default` model and the one constructor of a DI model

### Requirement: The manual documents nullable conversion results

The nullness page SHALL state the rule that percolate generates no null check that throws. It SHALL show, with a compiled example and its generated output, a `null` value that passes through a conversion, and a `defaultValue`. It SHALL show the three solutions for a contradiction, and the effect of a `@Nullable` result on a list and on an `Optional`.

#### Scenario: The reader finds the guard
- **WHEN** a reader opens the nullness page
- **THEN** it shows a mapper whose conversion is skipped for `null`, and the generated code

#### Scenario: The reader resolves an error
- **WHEN** a reader looks for the error about a nullable source and a non-null target
- **THEN** the page shows a `defaultValue`, a `@Nullable` target, and a method that accepts `null`

#### Scenario: The reader finds the element rules
- **WHEN** a reader looks for `null` results in a list
- **THEN** the page states that `List<B>` is a compile error and that `List<@Nullable B>` keeps them

### Requirement: The manual documents a directive without a target

The page for the `@Map` annotation SHALL document that `target` is optional and that a directive without it describes the return value. The manual SHALL have a migration note for 2.0.0 that shows how to name the source of a return value. Each example SHALL be a compiled fixture.

#### Scenario: The annotation page is read
- **WHEN** the page for the `@Map` annotation is read
- **THEN** it shows a directive without a `target` and its generated implementation

#### Scenario: A mapper stops compiling after the update
- **WHEN** the author reads the migration note for this error
- **THEN** the note shows the directive that restores the mapping

### Requirement: The manual documents the selection by cost

The conversion-methods page SHALL state that the lowest cost wins, that the mapper itself and then the order of `uses` decide at equal cost, and that a remaining tie is a compile error. It SHALL show the error and a solution. The migration section SHALL name the changes for mapper authors and for strategy authors.

#### Scenario: The reader resolves an ambiguity
- **WHEN** a reader looks for the ambiguity error
- **THEN** the page shows two equal methods, the error text and a solution

#### Scenario: A strategy author migrates
- **WHEN** a reader looks for `priority()`
- **THEN** the migration section states that a weight replaces it

### Requirement: The manual gives the migration to explicit nullness

The manual SHALL contain a migration section for release 2.0.0. It SHALL list each mapping that threw or left out elements before and is a compile error now, with its replacement. It SHALL also list the mappings without null marking that are a compile error now, the mappings with a nullable element that are a compile error now, the containers that are copied now, and the new name of the option for additional annotations. For authors of strategies, it SHALL list the removed and the new parts of the SPI.

#### Scenario: The reader migrates a mapper
- **WHEN** a reader looks for a mapper that used `requireNonNull` or `orElseThrow` before
- **THEN** the section shows the conversion method that gives the same behaviour

#### Scenario: The reader migrates code without null marking
- **WHEN** a reader looks for a `@Nullable` value or an `Optional<T>` that feeds a target without null marking
- **THEN** the section states that it is a compile error, and shows the solutions and the option `percolate.nullness.default`

#### Scenario: The reader looks for the previous option
- **WHEN** a reader looks for `percolate.nullable.annotations`
- **THEN** the section gives the new name

#### Scenario: The reader migrates a list with nullable elements
- **WHEN** a reader looks for a `List<@Nullable A>` that feeds a list of non-null elements
- **THEN** the section states that it is a compile error, and shows the solutions

#### Scenario: The reader migrates a strategy
- **WHEN** an author of a strategy looks for `nullnessOf`, `elementNullness` or `DeclaredSource`
- **THEN** the section names the replacement

### Requirement: The manual documents how nullness is read

The nullness page SHALL give the order of the rules for one position, and the meaning of code without null marking for both values of `percolate.nullness.default`, each with generated code. The compile-time-switches page SHALL document the four `percolate.nullness` options.

#### Scenario: The reader has code without annotations
- **WHEN** a reader looks for code without null marking
- **THEN** the page shows the generated code of one mapper for `nonnull` and for `nullable`

#### Scenario: The reader uses older annotations
- **WHEN** a reader looks for an annotation that is permitted only on methods, fields and parameters
- **THEN** the page shows a compiled example that declares it with an option

### Requirement: The manual documents hidden annotations

The manual SHALL state which versions of the JDK hide the type annotations of compiled classes, and SHALL give the compiler argument for Gradle and for Maven. It SHALL document `percolate.nullness.unreadable` and its risk.

#### Scenario: The reader resolves the error
- **WHEN** a reader looks for the error about hidden annotations
- **THEN** the page shows the text of the error and the compiler argument

### Requirement: The manual documents the nullness of elements

The manual SHALL state what percolate does with a `null` element for a nullable and for a non-null target element, when it copies a container, and that no element disappears. It SHALL show the method that an author writes to leave out `null` elements, and the method for a type that percolate cannot convert. Each example SHALL be a compiled fixture.

#### Scenario: The reader wants to remove null elements
- **WHEN** a reader looks for a way to leave out the `null` elements of a list
- **THEN** the page shows a conversion method that does it, and the generated code that calls it

#### Scenario: The reader maps a Map
- **WHEN** a reader looks for a `Map` with nullable values and a target with non-null values
- **THEN** the page states that a method is necessary, and shows one

#### Scenario: The reader uses the default nullable
- **WHEN** a reader reads about `percolate.nullness.default=nullable`
- **THEN** the page states that a conversion method without a mark cannot feed a `Flux`, a `Mono` or a non-null element

### Requirement: The manual documents the copy of a container

The manual SHALL list the containers that percolate copies, the class of each copy, the types that it passes on, and that the elements are not copied. It SHALL show the method that an author writes to pass on a container without a copy.

#### Scenario: The reader wants the same list
- **WHEN** a reader looks for a way to pass on a list without a copy
- **THEN** the page shows a method that does it, and the generated code that calls it

### Requirement: The manual documents subtypes

The manual SHALL state that a value of a subtype feeds its supertype, that type arguments are invariant, and which method wins if more than one accepts the source.

#### Scenario: Two methods accept the source
- **WHEN** a reader looks for the method that percolate selects
- **THEN** the page states that the more specific parameter wins, and that two unrelated parameters are an error

### Requirement: The manual shows a strategy for each question

The Extending section SHALL show a conversion, a construction, a container, an accessor and a text form, each with a compiled example. The migration page SHALL show the conversion, the container and the accessor before and after 2.0.0.

#### Scenario: An author migrates a conversion
- **WHEN** an author has a conversion for version 1.3
- **THEN** the migration page shows the same kind of conversion for 2.0.0

### Requirement: The manual shows how the types decide a mapping

The manual SHALL have one page with the cases of `mapping-structure` in their order, with one compiled example for each case. It SHALL show the method for a flattened list. The migration page SHALL list each mapping that changes, and SHALL name the changes without a compile error first.

#### Scenario: A reader predicts a mapping
- **WHEN** a reader has two types and wants to know the result
- **THEN** the page gives the first case that applies and an example of it

#### Scenario: A reader flattens a list
- **WHEN** a reader looks for `List<List<A>>` to `Set<B>`
- **THEN** the page shows a method of the author for it

### Requirement: The manual shows how a target is built

The manual SHALL have one page that shows the forms of construction in their order, the rule for completeness, and `@Ignore`. It SHALL show a compiled example with its generated code for a record, a constructor with setters and a bean. It SHALL link to the pages for builders and setters, which SHALL do the same. These pages SHALL be a part of `strategies-builtin`. The migration page SHALL show a mapper with a forgotten property, and a class whose form changes.

#### Scenario: A reader forgets a property
- **WHEN** a reader gets the error for a property without a supply
- **THEN** the page shows both solutions

#### Scenario: The first example of the manual
- **WHEN** a reader copies the first example of the manual
- **THEN** it compiles

### Requirement: The manual documents the named conversion method

The conversion-methods page SHALL show `using` with a compiled example and its generated output. It SHALL show the selection between two equal methods and the conversion of a list with a list method. The page for `@Map` SHALL list the member and its conflicts. The solution for an ambiguity SHALL name `using`.

#### Scenario: The reader selects a method
- **WHEN** a reader looks for a way to select one of two equal methods
- **THEN** the page shows a binding with `using` and the generated call

#### Scenario: The reader converts a list
- **WHEN** a reader looks for an element conversion in a list
- **THEN** the page shows a list method that is named in `using`

### Requirement: The manual documents the mapping of subtypes

The manual SHALL have a page for `@MapSubtype` in the section for conversions, in the module of its strategy. It SHALL show the declaration, the order of the branches, both ways to declare a value without a branch, and sealed types. Each example SHALL come from a compiled mapper.

#### Scenario: Both kinds of source
- **WHEN** a developer reads the page
- **THEN** it shows one sealed source, and one source that needs an "otherwise"

#### Scenario: The limits
- **WHEN** a developer reads the page
- **THEN** it says that percolate does not find the subtypes itself, and that the `@Map` lines of the method do not apply to a branch

### Requirement: The switches reference documents the forms for subtypes

The reference of the compile-time switches SHALL say which code `percolate.switch.style` gives for `@MapSubtype` at each source level.

#### Scenario: The generated forms
- **WHEN** a developer reads the section for `percolate.switch.style`
- **THEN** it shows the `switch` for Java 21 and the `instanceof` form, and says that `arrow` has an effect for subtypes only from Java 21

### Requirement: The manual documents mapping annotations on methods with a body

The page about the structure of a mapper SHALL state that a mapping annotation on a method with a body is a compile error, and that `@Ambient` on a parameter is allowed there. The migration section for release 2.0.0 SHALL list the break with its solution. The page for authors of extensions SHALL state that a reader is also called for these methods.

#### Scenario: A reader of the migration section
- **WHEN** a mapper with `@Map` on a `default` method does not compile after the update to 2.0.0
- **THEN** the migration section names the case and says to remove the annotation or the body

### Requirement: The manual documents the mapping of equal names

The manual SHALL have a page for `@MapAll` in the module of its reader, next to the page for `@Map`. It SHALL show compiled examples with their generated code for one source, for two sources with a resolved duplicate, and for a nested target. It SHALL describe each member, also `over`. Each page that says that percolate does not map by name SHALL name `@MapAll` as the declaration for it.

#### Scenario: A class gets a new property
- **WHEN** a reader wants to know what occurs if a class gets a new property
- **THEN** the page says for the source and for the target if the mapper compiles, and which value is used

#### Scenario: A duplicate
- **WHEN** a reader gets the error for a property with two sources
- **THEN** the page shows the `@Map` that resolves it, says why the order does not decide, and refers to the page about changes for an object that always wins

#### Scenario: The limits
- **WHEN** a reader reads the page
- **THEN** it says that nested objects are not filled, and that the check of the source is off by default, with a link to its page

### Requirement: The manual documents the conversions of texts and numbers

The manual SHALL have a page for the built-in conversions of texts and numbers, in the module of their strategies. It SHALL have a table with the code for each type and direction, and compiled examples with their generated code. It SHALL say at the start that a wrong text throws at runtime. Each page that says that such a type needs a method, or has no literal, SHALL be correct.

#### Scenario: A check of the text
- **WHEN** a reader does not want an exception for a wrong text
- **THEN** the page shows a method for the pair, and says that it wins

#### Scenario: A property changes its type
- **WHEN** a reader wants to know what occurs if a source property changes from `long` to `String`
- **THEN** the page says that the mapper still compiles, and the page for `@MapAll` refers to it

#### Scenario: A missing conversion
- **WHEN** a reader searches for the conversion of a text to a `boolean`, or of a `BigDecimal` to an `int`
- **THEN** the page says that percolate does not have it, and gives the reason

### Requirement: The manual documents an own text form

The page about extensions SHALL show a compiled form for a type of a third party with all three answers, and a mapper that uses it for a source, a target and a `constant`. The migration page SHALL name the removal of `LiteralCoercion` and the changed meaning of a `defaultValue`.

#### Scenario: A strategy that used the removed class
- **WHEN** an author reads the migration page
- **THEN** it shows how a strategy gets a literal from the forms

#### Scenario: A default through a method
- **WHEN** a reader has a `defaultValue` for a `BigDecimal` and a method from `String` to `BigDecimal`
- **THEN** the migration page says that the method is not called for the default any more

### Requirement: The manual documents the conversion of a map

The page for collections SHALL show the conversion of a map with a compiled example and its generated output. The table of the containers and the page about the structure SHALL say that a `Map` is mapped entry by entry. It SHALL list the class that percolate creates for each target.

#### Scenario: Keys that become equal
- **WHEN** a reader wants to know what occurs if two keys become equal
- **THEN** the page says that the last entry of the source wins without an error, and that for a source without an order, such as a `HashMap`, it is not defined which entry this is

#### Scenario: The reader needs a check or a merge
- **WHEN** a reader wants a different result for equal keys
- **THEN** the page shows a method for the complete map

#### Scenario: The limits
- **WHEN** a reader looks for a target that is an interface of a third party or a class with a static factory, or for a sorted map with a comparator
- **THEN** the page says that a method is necessary

#### Scenario: A map that refuses null
- **WHEN** a reader uses a map that does not accept `null`
- **THEN** the page lists the classes for which percolate gives a warning, and says that the author is responsible for each other class

### Requirement: The manual documents modifiable and unmodifiable collections

The page for collections SHALL say that a created collection can be changed by default. It SHALL list the names of the annotations and SHALL say that the package has no effect. It SHALL show in one table when percolate copies, wraps, or passes on, with a compiled example and its generated output.

#### Scenario: The reader wants to know the rules
- **WHEN** a reader looks for the result of each combination of a source and a target with and without a mark
- **THEN** the table gives the result, also for `@UnmodifiableView`

#### Scenario: The limits
- **WHEN** a reader looks for what the annotations do not do
- **THEN** the page says that they cause no error, that the result of a method is used as it is, that the elements can still be changed, and which types have no wrapper

#### Scenario: Hidden annotations
- **WHEN** a reader uses a compiled class with such an annotation and a JDK that hides it
- **THEN** the page says that the result can then be changed, and names the compiler argument that helps

#### Scenario: The migration
- **WHEN** a reader updates a mapper whose types already have such an annotation
- **THEN** the migration page says that the result now refuses each change

### Requirement: The manual documents unmapped properties

The manual SHALL have one page for both sides. It SHALL show the levels with their defaults, the places that set them in their order, and `@Ignore` with a compiled example. It SHALL say what counts as a property of a source and when it is read.

#### Scenario: A source of a library
- **WHEN** a reader wants to know if a library adds a field to a source
- **THEN** the page shows how to set the level for one method, and what the error looks like

#### Scenario: An object that a path goes through
- **WHEN** a reader maps `order.customer.id` and wants a check of the other properties of the customer
- **THEN** the page says that they are not checked, and shows `@MapAll(source = "order.customer")` as the way to check them

#### Scenario: A patch
- **WHEN** a reader gets an error for a property of a patch at the level `IGNORE`
- **THEN** the page says that the object that is laid over a second one is checked at each level, and that a replaced value is not reported

#### Scenario: The limits
- **WHEN** a reader reads the page
- **THEN** it says that a method that gets a complete object hides new fields, that a calculated value is never asked for, and that a field with a different name than its accessor, as in a Protobuf message, is not found

#### Scenario: The errors for a wrong name
- **WHEN** a reader gets an error for an `@Ignore`
- **THEN** the page gives the reason for each case, and says that the level has no effect on it

### Requirement: The manual shows how to merge a change into an object

The manual SHALL have a page about an immutable object that gets the values of a patch, in the module of the reader of `@MapAll`. It SHALL start with a table that gives the declaration for each shape of the patch. It SHALL show each case of this table with a compiled example and its generated code.

#### Scenario: Equal names
- **WHEN** a reader has a `Customer` and a `CustomerPatch` that both have `firstName` and `lastName`
- **THEN** the page shows the `@MapAll` with `over`, and which values come from the current object

#### Scenario: One different name
- **WHEN** the patch has `surname` for the `lastName` of the customer
- **THEN** the page shows the additional `@Map`, and the error without it

#### Scenario: A complete nested object
- **WHEN** the patch is an `AddressPatch` with each property of `Customer.address`
- **THEN** the page shows one `@MapAll` for the customer and one with the target `address`, without `over`

#### Scenario: A nested object with more properties
- **WHEN** the address also has a `country`, which the patch does not have
- **THEN** the page shows an `over` for the nested target

#### Scenario: A property that belongs in a nested object
- **WHEN** the patch has `city`, which is a part of `Customer.address`
- **THEN** the page shows the `@Map` for `address.city` and the `@MapAll` for the other parts of the address

#### Scenario: A property of the patch that must not win
- **WHEN** the patch also has an `id` or a `version`
- **THEN** the page shows how the current value stays, and says that `@Ignore(target = "version")` gives the default of the class and not the current value

### Requirement: The page about changes states the rules and the limits

The page SHALL say that the names decide when the mapper is compiled, and that a `null` of the patch is a value. It SHALL say what occurs if a class gets a new property, and that a collection of the patch replaces the complete collection. It SHALL say that percolate has no delta updates, and give the reason.

#### Scenario: A delta update
- **WHEN** a reader has a patch in which an absent value means "not changed"
- **THEN** the page says that percolate cannot know if an absent value was removed or not sent, and shows a method that `using` names for one property

#### Scenario: A new property
- **WHEN** a reader wants to know what occurs if the patch, the customer or both get a new property
- **THEN** a table gives for each case if the mapper compiles, and which value is used

#### Scenario: A value that is not accepted
- **WHEN** a property is `@Nullable` in the patch only
- **THEN** the page shows the error and the solutions

#### Scenario: Lombok
- **WHEN** a reader uses Lombok for the class of the patch
- **THEN** the page refers to the section about Lombok, and does not ask for an order of the processors

### Requirement: The manual documents the reverse of a method

The user manual SHALL describe `@Reverse`: the selection of the first method, the derived declaration for each declaration, the own declarations that win, the errors and the limits. It SHALL say that a round trip can lose a value without a message. Its examples SHALL come from compiled fixtures.

#### Scenario: The limits
- **WHEN** a reader opens the page
- **THEN** it names a `List` that goes into a `Set`, a date `format` without a time, a `defaultValue` and a method of the author

#### Scenario: A break by a new method
- **WHEN** a reader opens the page
- **THEN** it says that a second candidate makes a `@Reverse` without a name fail, and that the name corrects this

### Requirement: The manual explains how to read an error

The user manual SHALL explain the parts of an error of the search, list each code with its meaning and its usual correction, and describe the notes. Its examples SHALL come from compiled fixtures.

#### Scenario: A code
- **WHEN** an author searches the manual for the code of an error
- **THEN** the manual explains it and shows a correction

#### Scenario: A missing note
- **WHEN** an author reads about notes
- **THEN** the manual says that `-nowarn` and classes from a jar give no note with a location

### Requirement: The manual documents a named method with several parameters

The conversion-methods page SHALL show `using` without a `source` with a compiled example and its generated output. It SHALL say that names select the arguments, compare this form with `@Ambient`, and state the rule for a `null` argument. The pages for `@Map` and for several parameters SHALL link to it.

#### Scenario: Two parameters
- **WHEN** a reader looks for a value that needs two parameters of the mapper method
- **THEN** the page shows a method with both parameters, the binding with `using`, and the generated call

#### Scenario: Using or ambient
- **WHEN** a reader compares both ways
- **THEN** the page says that `@Ambient` passes a value through all called methods, and `using` without a `source` gives the parameters to one method

#### Scenario: Overloads for subtypes
- **WHEN** a reader has a method for `Pet` and one for `Duck` with the same name
- **THEN** the page says that the declared type selects between them, and links to `@MapSubtype` for a selection by the value

### Requirement: The manual documents the names of compiled classes

The manual SHALL list for sources, records, constructors, methods with a body and abstract methods when their parameter names are known. It SHALL recommend `-parameters` with the configuration for Gradle and Maven, and SHALL say that an incremental build reads unchanged classes of the same project from their class files.

#### Scenario: The error about unknown names
- **WHEN** an author searches the manual for the text of the error
- **THEN** the manual explains it and shows the configuration for Gradle and Maven

#### Scenario: Only the incremental build fails
- **WHEN** a mapper inherits an abstract method of the same project, and only an incremental build fails
- **THEN** the manual gives the cause and the solution

### Requirement: The manual includes a page for extension authors

The manual SHALL contain a page about extensions in the `spi` module. Its worked example SHALL be a real, compiled strategy, such as the one of the `reactor` module, with a behavioural test. The page SHALL state that a third-party annotation is supported by a reader, without a change of percolate.

#### Scenario: Extending section is reachable and uses a real strategy
- **WHEN** the navigation of the manual is read
- **THEN** it contains a page about extensions whose worked example is a real `reactor` strategy with a compiled behavioural test

#### Scenario: Third-party annotation support is documented
- **WHEN** the page is read
- **THEN** it shows that a third-party annotation is supported by a `DirectiveReader`, with no change to percolate

### Requirement: The page for authors explains each role

The page SHALL start with the selection of a role by its question. It SHALL explain each role in a part of its own, with `RuleStrategy` as the advanced role after all others. It SHALL state that one registration is enough for a class with several roles, and that an extension SHALL NOT keep a type from one question to the next.

#### Scenario: An author with a simple conversion
- **WHEN** an author reads only the part about conversions
- **THEN** the part is complete, and names no kind of rule and no premise

#### Scenario: One class with two roles
- **WHEN** the example for an own annotation is read
- **THEN** it shows the reader and the conversion as two classes, and says that one class can have both roles

### Requirement: The page for authors explains refusals and rejections

The page SHALL state how a strategy refuses a goal with a reason and does not emit a diagnostic itself. It SHALL state when a reader rejects a declaration, and when it leaves the decision to a strategy.

#### Scenario: A declaration that is wrong in itself
- **WHEN** an author wants to report two members of an annotation that exclude each other
- **THEN** the page says that the reader rejects them

#### Scenario: A goal that cannot be served
- **WHEN** an author wants to report that a text is no value of a type
- **THEN** the page says that the strategy refuses the goal

### Requirement: The manual explains the code of an extension

The page for authors SHALL have one part about generated code. It SHALL show what a code can ask for, each of the three forms, and how to use a body as a lambda and as a block. It SHALL say when a container must state that its type is found from the place, with the example of a class that is created with a diamond. The parts about conversions, containers and text forms SHALL refer to it.

#### Scenario: A simple conversion
- **WHEN** an author reads the part about conversions
- **THEN** its example is complete with one value and one line of code, and the part about generated code is not necessary for it

#### Scenario: A container with its own class
- **WHEN** an author writes a container that is created with `new BoxImpl<>(…)`
- **THEN** the page shows the statement that it needs, and the error without it

### Requirement: The migration page shows each old form of code

The migration page SHALL show each removed interface for generated code and each removed factory of a rule, before and after. It SHALL do the same for the operations of a container and of a text form.

#### Scenario: A mapping with a lambda
- **WHEN** an author has code in a `ScopeCodegen`
- **THEN** the page shows the same mapping with the new contract

### Requirement: The manual separates the decisions of percolate from an extension

The page for authors SHALL list the decisions that percolate makes for each extension: a method of the author excludes a conversion for the same pair, two text forms are refused, an absent source is explained, and a method with `@OnlyByName` is not found by its types. It SHALL say that an extension needs no code for them. It SHALL show how a reader declares an inherited parameter.

#### Scenario: An own conversion
- **WHEN** an author reads the part about conversions
- **THEN** it says that a method of the author wins, and the example contains no check for it

#### Scenario: A mapper that no longer compiles
- **WHEN** a mapper has a `@Nullable` method for a pair that a conversion handled before 2.0.0
- **THEN** the migration page shows this case and its solutions, one of them `@OnlyByName`

### Requirement: The manual documents a method that is called only by its name

The page about conversion methods SHALL explain `@OnlyByName`, with a compiled example of a general method that would exclude a conversion. It SHALL say that `using` still calls the method, that an overriding method repeats the annotation, and what to do for a class of a library.

#### Scenario: A helper method
- **WHEN** an author has a general helper method with a `@Nullable` result
- **THEN** the page shows how the mapper keeps it without an effect on other mappings

### Requirement: The migration page shows each question that changes

The migration page SHALL name each question of `ResolveCtx` that no longer exists, and each one whose types or name changed, with its replacement. It SHALL say that `isAssignable` for two types without their nullness is `isAssignableType` now. The page for authors SHALL use only the questions that exist.

#### Scenario: A removed question
- **WHEN** an author of an extension searches the page for `typeElementNamed`, `declaredType`, `isList` or `types()`
- **THEN** the page shows the replacement, as code before and after

#### Scenario: A comparison without the nullness
- **WHEN** an author has a call of `isAssignable` with two `TypeMirror` values
- **THEN** the page says why it is not `isAssignable` with two `TypeUse` values, and names `isAssignableType`

#### Scenario: The examples of the page for authors
- **WHEN** the examples of the page are compiled in the build
- **THEN** none of them takes a type of the compiler out of a `TypeUse` to ask a question

### Requirement: The manual shows what a read states

The page for authors SHALL say that a `Read` states its member, what percolate uses it for, and when a read without a member is correct. The migration page SHALL show a `Read` before and after, and SHALL name a method such as `String isOpen()` as a case that can give a new message. The page about unmapped properties SHALL describe data without a naming convention.

#### Scenario: An author writes an accessor
- **WHEN** an author reads the compiled example of an accessor
- **THEN** the example states the method that it reads, and the text says that the check for unread properties uses it

#### Scenario: An accessor with a key
- **WHEN** an author reads each segment with `node.get("x")`
- **THEN** the page names the form of a read without a member

#### Scenario: A new message
- **WHEN** a mapper with the level `ERROR` reads `person.isOpen`, and percolate reports `person.open`
- **THEN** the migration page gives the reason and shows the solutions

### Requirement: The migration page names a method with is and a result that is no boolean

The migration page SHALL say that a method such as `String isOpen()` is a property with the name `isOpen`, that the check for unread source properties asks for it, and how to solve the new message.

#### Scenario: A new message
- **WHEN** a mapper with the level `ERROR` gets the new message that nothing reads `person.isOpen`
- **THEN** the migration page gives the reason, and shows a `@Map` and an `@Ignore`

### Requirement: The page for authors shows the packages of the SPI

The page for extension authors SHALL name each package of the SPI, what it is for, and the role that it belongs to.

#### Scenario: An author selects a role
- **WHEN** an author reads which role fits the question
- **THEN** the same table names the package of this role

#### Scenario: The shared packages
- **WHEN** an author looks for the package of `TypeUse`, `Codegen` or `MethodCandidate`
- **THEN** the page names it

### Requirement: The migration page shows the packages

The migration page SHALL list each package of the SPI with its types. It SHALL say that the built-in extensions are in a new package, that `SwitchStyle` is no part of the SPI, and that the name of the service does not change.

#### Scenario: An import that does not compile
- **WHEN** an author looks for `io.github.joke.percolate.spi.DirectiveReader`
- **THEN** the page names the package `io.github.joke.percolate.spi.directive`

#### Scenario: A file for the registration
- **WHEN** an author has the file `META-INF/services/io.github.joke.percolate.spi.Extension`
- **THEN** the page says that the name of the file stays

### Requirement: The page for authors explains the reverse of a branch

The page for extension authors SHALL say that the statement about the reverse applies to an option and to a branch, and what a branch without a statement gives.

#### Scenario: A reader with branches
- **WHEN** an author writes a reader that declares branches
- **THEN** the page says how the reader states their reverse, and that a branch without a statement is a compile error in a reverse

### Requirement: The manual explains the use with other processors

The user manual SHALL have a section about other annotation processors. It SHALL say that percolate and Lombok work in both orders on the processor path, and that a class that a different processor generates can be used in a mapper. It SHALL name the limits.

#### Scenario: Lombok
- **WHEN** a reader uses Lombok and percolate in one module
- **THEN** the section says that no order and no additional artifact is necessary

#### Scenario: The limits of the wait for Lombok
- **WHEN** a reader has a processor that generates mappers or classes with annotations of Lombok
- **THEN** the section names the two cases in which a member of Lombok can be missing without a message, and a solution for each

#### Scenario: A different processor that changes classes
- **WHEN** a reader uses a processor other than Lombok that adds members to an existing class
- **THEN** the section says that percolate does not wait for it, what can occur, and that this processor must be before percolate on the processor path
