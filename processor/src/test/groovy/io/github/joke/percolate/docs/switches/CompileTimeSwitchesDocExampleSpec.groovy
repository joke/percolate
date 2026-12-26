package io.github.joke.percolate.docs.switches

import com.google.testing.compile.Compilation
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

/**
 * Backs the manual's Compile-time-switches reference, co-located here because every option is a
 * {@code processor}-owned feature (design D4). Unlike the other doc-e2e (which assert runtime behaviour and
 * materialise real {@code compileTestJava} output), these options are purely about *generated-text shape* — so
 * this spec runs the real {@link io.github.joke.percolate.processor.PercolateProcessor} through the real
 * {@code compile-testing} harness once per option combination (needed to compare a switch on vs off, which an
 * ordinary single-configuration {@code compileTestJava} run cannot express), asserts the rendered difference
 * directly, and materialises each real generated file to {@code build/generated-doc-examples/switches/} for the
 * page's {@code include::}s — the same "spec is the sole materialiser" discipline the original real-compile doc
 * pattern used (see {@code openspec/changes/archive/2026-06-27-single-source-manual-examples/design.md}, D2).
 */
@Tag('integration')
class CompileTimeSwitchesDocExampleSpec extends Specification {

    private static final JavaFileObject PRODUCT_MAPPER = forResource('examples/switches/ProductMapper.java')
    private static final JavaFileObject NULLABLE_MAPPER = forResource('examples/switches/NullableMapper.java')
    private static final JavaFileObject CUSTOM_NULLABLE = forResource('examples/switches/CustomNullable.java')
    private static final JavaFileObject LEGACY_MAPPER = forResource('examples/switches/LegacyMapper.java')
    private static final JavaFileObject LEGACY_NON_NULL = forResource('examples/switches/LegacyNonNull.java')
    private static final JavaFileObject ZONED_MAPPER = forResource('examples/switches/ZonedMapper.java')
    private static final JavaFileObject ENUM_SWITCH_MAPPER = forResource('examples/switches/EnumSwitchMapper.java')
    private static final JavaFileObject SUBTYPE_SWITCH_MAPPER =
            forResource('examples/switches/SubtypeSwitchMapper.java')

    def 'percolate.docTags brackets each whole generated method in include-tags, off by default'() {
        when:
        Compilation off = PercolateCompiler.compile(PRODUCT_MAPPER)
        Compilation on = PercolateCompiler.compileWith(['-Apercolate.docTags=true'], PRODUCT_MAPPER)

        def offContent = sourceOf(off, 'examples.switches.ProductMapperImpl')
        def onContent = sourceOf(on, 'examples.switches.ProductMapperImpl')

        then:
        0 * _

        expect:
        off.errors().empty
        on.errors().empty
        !offContent.contains('tag::map[]')
        onContent.contains('tag::map[]')
        onContent.contains('end::map[]')
        // whole-method bracketing (change doc-tag-whole-methods): the opening tag precedes the method
        // signature and the closing tag follows it, so an include renders the complete method, not just its body
        onContent.indexOf('tag::map[]') < onContent.indexOf('ProductView map(')
        onContent.indexOf('ProductView map(') < onContent.indexOf('end::map[]')

        and:
        materialise('doctags-off/ProductMapperImpl.java', offContent)
        materialise('doctags-on/ProductMapperImpl.java', onContent)
    }

    def 'percolate.locals.final prefixes every hoisted local declaration with final'() {
        when:
        Compilation compilation = PercolateCompiler.compileWith(
                ['-Apercolate.docTags=true', '-Apercolate.locals.final=true'], PRODUCT_MAPPER)

        def content = sourceOf(compilation, 'examples.switches.ProductMapperImpl')

        then:
        0 * _

        expect:
        compilation.errors().empty
        content.contains('final String name = product.getName();')
        content.contains('final int price = product.getPrice();')

        and:
        materialise('locals-final/ProductMapperImpl.java', content)
    }

    def 'percolate.locals.var renders every hoisted local as var instead of its explicit type'() {
        when:
        Compilation compilation = PercolateCompiler.compileWith(
                ['-Apercolate.docTags=true', '-Apercolate.locals.var=true'], PRODUCT_MAPPER)

        def content = sourceOf(compilation, 'examples.switches.ProductMapperImpl')

        then:
        0 * _

        expect:
        compilation.errors().empty
        content.contains('var name = product.getName();')
        content.contains('var price = product.getPrice();')

        and:
        materialise('locals-var/ProductMapperImpl.java', content)
    }

    def 'percolate.classes.final declares the generated class final, off by default'() {
        when:
        Compilation off = PercolateCompiler.compileWith(['-Apercolate.docTags=true'], PRODUCT_MAPPER)
        Compilation on = PercolateCompiler.compileWith(
                ['-Apercolate.docTags=true', '-Apercolate.classes.final=true'], PRODUCT_MAPPER)

        def offContent = sourceOf(off, 'examples.switches.ProductMapperImpl')
        def onContent = sourceOf(on, 'examples.switches.ProductMapperImpl')

        then:
        0 * _

        expect:
        off.errors().empty
        on.errors().empty
        offContent.contains('public class ProductMapperImpl')
        !offContent.contains('public final class ProductMapperImpl')
        onContent.contains('public final class ProductMapperImpl')

        and:
        materialise('classes-final-off/ProductMapperImpl.java', offContent)
        materialise('classes-final-on/ProductMapperImpl.java', onContent)
    }

    def 'percolate.methods.final declares each generated method final, off by default'() {
        when:
        Compilation off = PercolateCompiler.compileWith(['-Apercolate.docTags=true'], PRODUCT_MAPPER)
        Compilation on = PercolateCompiler.compileWith(
                ['-Apercolate.docTags=true', '-Apercolate.methods.final=true'], PRODUCT_MAPPER)

        def offContent = sourceOf(off, 'examples.switches.ProductMapperImpl')
        def onContent = sourceOf(on, 'examples.switches.ProductMapperImpl')

        then:
        0 * _

        expect:
        off.errors().empty
        on.errors().empty
        !offContent.contains('public final ProductView map(')
        onContent.contains('public final ProductView map(')

        and:
        materialise('methods-final-off/ProductMapperImpl.java', offContent)
        materialise('methods-final-on/ProductMapperImpl.java', onContent)
    }

    def 'percolate.parameters.final declares each generated method parameter final, off by default'() {
        when:
        Compilation off = PercolateCompiler.compileWith(['-Apercolate.docTags=true'], PRODUCT_MAPPER)
        Compilation on = PercolateCompiler.compileWith(
                ['-Apercolate.docTags=true', '-Apercolate.parameters.final=true'], PRODUCT_MAPPER)

        def offContent = sourceOf(off, 'examples.switches.ProductMapperImpl')
        def onContent = sourceOf(on, 'examples.switches.ProductMapperImpl')

        then:
        0 * _

        expect:
        off.errors().empty
        on.errors().empty
        !offContent.contains('map(final Product')
        onContent.contains('map(final Product')

        and:
        materialise('parameters-final-off/ProductMapperImpl.java', offContent)
        materialise('parameters-final-on/ProductMapperImpl.java', onContent)
    }

    def 'percolate.nullness.annotations.nullable registers an older @Nullable that is permitted only on members'() {
        when:
        Compilation unregistered = PercolateCompiler.compileWith(
                ['-Apercolate.docTags=true'], NULLABLE_MAPPER, CUSTOM_NULLABLE)
        Compilation registered = PercolateCompiler.compileWith(
                [
                        '-Apercolate.docTags=true',
                        '-Apercolate.nullness.annotations.nullable=examples.switches.CustomNullable'],
                NULLABLE_MAPPER, CUSTOM_NULLABLE)

        def unregisteredContent = sourceOf(unregistered, 'examples.switches.NullableMapperImpl')
        def registeredContent = sourceOf(registered, 'examples.switches.NullableMapperImpl')

        then:
        0 * _

        expect:
        unregistered.errors().empty
        registered.errors().empty
        !unregisteredContent.contains('Optional')
        registeredContent.contains('Optional.ofNullable(form.getTrackingCode())')

        and:
        materialise('nullable-unregistered/NullableMapperImpl.java', unregisteredContent)
        materialise('nullable-registered/NullableMapperImpl.java', registeredContent)
    }

    def 'percolate.nullness.annotations.nonnull registers an older non-null annotation'() {
        def options = ['-Apercolate.docTags=true', '-Apercolate.nullness.default=nullable']

        when:
        Compilation unregistered = PercolateCompiler.compileWith(options, LEGACY_MAPPER, LEGACY_NON_NULL)
        Compilation registered = PercolateCompiler.compileWith(
                options + '-Apercolate.nullness.annotations.nonnull=examples.switches.LegacyNonNull',
                LEGACY_MAPPER, LEGACY_NON_NULL)

        def unregisteredContent = sourceOf(unregistered, 'examples.switches.LegacyMapperImpl')
        def registeredContent = sourceOf(registered, 'examples.switches.LegacyMapperImpl')

        then:
        0 * _

        expect:
        unregistered.errors().empty
        registered.errors().empty
        unregisteredContent.contains('Optional.ofNullable(order)')
        !registeredContent.contains('Optional')

        and:
        materialise('nonnull-unregistered/LegacyMapperImpl.java', unregisteredContent)
        materialise('nonnull-registered/LegacyMapperImpl.java', registeredContent)
    }

    def 'percolate.debug.graphs writes one GraphViz .dot file per method scope'() {
        when:
        Compilation off = PercolateCompiler.compile(PRODUCT_MAPPER)
        Compilation on = PercolateCompiler.compileWith(['-Apercolate.debug.graphs=true'], PRODUCT_MAPPER)

        def dot = anyDotFile(on)
        def content = dot.get().getCharContent(true).toString()

        then:
        0 * _

        expect:
        off.errors().empty
        on.errors().empty
        !anyDotFile(off).present
        dot.present
        content.contains('digraph')

        and:
        materialise('debug-graphs/excerpt.dot', content.readLines().take(12).join('\n'))
    }

    def 'percolate.time.zone freezes the zone bridge to a project-wide default; unset defers to systemDefault()'() {
        when:
        Compilation unset = PercolateCompiler.compileWith(['-Apercolate.docTags=true'], ZONED_MAPPER)
        Compilation set = PercolateCompiler.compileWith(
                ['-Apercolate.docTags=true', '-Apercolate.time.zone=Europe/Berlin'], ZONED_MAPPER)

        def unsetContent = sourceOf(unset, 'examples.switches.ZonedMapperImpl')
        def setContent = sourceOf(set, 'examples.switches.ZonedMapperImpl')

        then:
        0 * _

        expect:
        unset.errors().empty
        set.errors().empty
        unsetContent.contains('ZoneId.systemDefault()')
        !unsetContent.contains('Europe/Berlin')
        setContent.contains('ZoneId.of("Europe/Berlin")')

        and:
        materialise('time-zone-unset/ZonedMapperImpl.java', unsetContent)
        materialise('time-zone-set/ZonedMapperImpl.java', setContent)
    }

    def 'percolate.switch.style selects a classic switch statement or a default-free modern switch expression'() {
        when:
        Compilation classic = PercolateCompiler.compileWith(
                ['-Apercolate.docTags=true', '-Apercolate.switch.style=classic'], ENUM_SWITCH_MAPPER)
        Compilation arrow = PercolateCompiler.compileWith(
                ['-Apercolate.docTags=true', '-Apercolate.switch.style=arrow'], ENUM_SWITCH_MAPPER)

        def classicContent = sourceOf(classic, 'examples.switches.EnumSwitchMapperImpl')
        def arrowContent = sourceOf(arrow, 'examples.switches.EnumSwitchMapperImpl')

        then:
        0 * _

        expect:
        classic.errors().empty
        arrow.errors().empty
        classicContent.contains('switch (s)')
        classicContent.contains('case NEW:')
        classicContent.contains('default:')
        arrowContent.contains('case NEW ->')
        !arrowContent.contains('default')

        and:
        materialise('switch-style-classic/EnumSwitchMapperImpl.java', classicContent)
        materialise('switch-style-arrow/EnumSwitchMapperImpl.java', arrowContent)
    }

    def 'percolate.switch.style selects a switch over subtypes only from Java 21'() {
        when:
        Compilation types = PercolateCompiler.compileWith(
                ['--release', '21', '-Apercolate.docTags=true'], SUBTYPE_SWITCH_MAPPER)
        Compilation tests = PercolateCompiler.compileWith(
                ['--release', '17', '-Apercolate.docTags=true', '-Apercolate.switch.style=arrow'],
                SUBTYPE_SWITCH_MAPPER)

        def typesContent = sourceOf(types, 'examples.switches.SubtypeSwitchMapperImpl')
        def testsContent = sourceOf(tests, 'examples.switches.SubtypeSwitchMapperImpl')

        then:
        0 * _

        expect:
        types.errors().empty
        tests.errors().empty
        typesContent.contains('return switch (pet) {')
        testsContent.contains('if (pet instanceof Dog dog) {')

        and:
        materialise('subtype-switch/SubtypeSwitchMapperImpl.java', typesContent)
        materialise('subtype-instanceof/SubtypeSwitchMapperImpl.java', testsContent)
    }

    private static Optional<JavaFileObject> anyDotFile(final Compilation compilation) {
        compilation.generatedFiles().stream()
                .filter(file -> file.name.endsWith('.dot'))
                .findFirst()
    }

    private static String sourceOf(final Compilation compilation, final String qualifiedName) {
        def generated = compilation.generatedSourceFile(qualifiedName)
        assert generated.present
        generated.get().getCharContent(true).toString()
    }

    private static JavaFileObject forResource(final String path) {
        JavaFileObjects.forResource(path)
    }

    private static void materialise(final String relativePath, final String content) {
        def file = new File("build/generated-doc-examples/switches/${relativePath}")
        file.parentFile.mkdirs()
        file.text = content
    }
}
