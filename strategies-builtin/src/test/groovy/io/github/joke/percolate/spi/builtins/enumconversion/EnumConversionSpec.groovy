package io.github.joke.percolate.spi.builtins.enumconversion

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.BodyCodegen
import io.github.joke.percolate.spi.BodyRenderContext
import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Offer
import io.github.joke.percolate.spi.builtins.Labels
import io.github.joke.percolate.spi.PortType
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.SwitchStyle
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Demands
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.SourceVersion
import javax.lang.model.element.Element
import javax.lang.model.element.ElementKind
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror
import javax.lang.model.type.TypeVisitor

/**
 * {@link EnumConversion} unit-tested mock-only: {@code expand} declares the bounded type-variable port and weight
 * over the {@link ResolveCtx} seam only; the non-enum and uncovered-constant vetoes live in {@code sourceBound}
 * (design D6 of change {@code decouple-engine-from-strategy-semantics}), so {@code render} itself never fails —
 * the source-shape-dependent decisions (name-matching, {@code @MapEnum} precedence, classic-vs-arrow coverage)
 * live in the pure {@code buildMapping}/{@code renderArrow}/{@code renderClassic} helpers, tested directly on plain
 * data. A rendered {@code $T} placeholder bound to a mocked {@link TypeMirror} is never stringified here (it needs
 * a real compiler type to resolve, per the {@code AbsoluteTemporalConversion} precedent).
 */
@Tag('unit')
class EnumConversionSpec extends Specification {

    ResolveCtx ctx = Mock()
    EnumConversion enumConversion = new EnumConversion()
    TypeMirror targetType = Mock()

    // ---- expand ---------------------------------------------------------------------------------------------

    def 'expand yields no production when the demanded target is not an enum'() {
        when:
        def specs = enumConversion.expand(Demands.forTarget(targetType), ctx).toList()

        then:
        1 * ctx.isEnum(targetType) >> false
        0 * _

        expect:
        specs.empty
    }

    def 'expand declares one type-variable port at Weights.EXPENSIVE, so a declared method always wins'() {
        when:
        def specs = enumConversion.expand(Demands.forTarget(targetType, Nullability.NULLABLE), ctx)*.spec

        then:
        1 * ctx.isEnum(targetType) >> true
        1 * targetType.kind
        1 * targetType.toString() >> 'Status'
        0 * _

        expect:
        specs.size() == 1
        def spec = specs[0]
        spec.output.type.is(targetType)
        spec.output.nullness == Nullability.NON_NULL
        spec.weight == Weights.EXPENSIVE
        spec.weight > Weights.METHOD
        spec.ports.size() == 1
        spec.ports[0].name == 'value'
        spec.ports[0].use.nullness == Nullability.NON_NULL
        spec.ports[0].template == PortType.variable(0)
        spec.codegen instanceof BodyCodegen
        spec.label == 'enum' + Labels.ARROW + 'Status'
        spec.consumed.empty
    }

    // The @MapEnum entries that name a real target constant are stamped consumed on the spec, which is how the
    // directive-options rail later tells a declared-and-used override from a declared-but-inert one.
    def 'expand stamps the effective overrides onto the spec as consumed'() {
        TypeElement targetElement = Mock()
        def effective = enumOverride('NEW', 'CREATED')
        def inert = enumOverride('OLD', 'ARCHIVED')

        when:
        def spec = enumConversion.expand(Demands.withEnumOverrides(targetType, [effective, inert]), ctx)
                .toList().first().spec

        then:
        1 * ctx.isEnum(targetType) >> true
        1 * targetType.kind
        1 * targetType.toString() >> 'Status'
        1 * ctx.asTypeElement(targetType) >> Optional.of(targetElement)
        1 * ctx.membersOf(targetElement) >> { [constant('CREATED')].stream() }
        0 * _

        expect:
        spec.consumed == [effective] as Set
    }

    def 'expand\'s codegen carries the demand\'s @MapEnum overrides through to coverage on the classic tier'() {
        TypeMirror sourceType = Mock()
        TypeElement sourceElement = Mock()
        TypeElement targetElement = Mock()
        BodyRenderContext context = Mock()
        def demand = Demands.withEnumOverrides(targetType, [enumOverride('NEW', 'CREATED')])

        when:
        def spec = enumConversion.expand(demand, ctx).toList().first().spec
        def rendered = ((BodyCodegen) spec.codegen).render(context).toString()

        then:
        1 * ctx.isEnum(targetType) >> true
        1 * targetType.kind
        1 * targetType.toString() >> 'Status'
        2 * ctx.asTypeElement(targetType) >> Optional.of(targetElement)
        2 * ctx.membersOf(targetElement) >> { [constant('CREATED')].stream() }
        1 * context.resolveCtx() >> ctx
        1 * context.portType('value') >> sourceType
        1 * ctx.asTypeElement(sourceType) >> Optional.of(sourceElement)
        1 * ctx.membersOf(sourceElement) >> { [constant('NEW')].stream() }
        1 * ctx.option('percolate.switch.style') >> Optional.of('CLASSIC')
        1 * context.sourceVersion() >> SourceVersion.RELEASE_11
        1 * context.single() >> CodeBlock.of('v')
        1 * targetType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('com.example', 'Status')
        0 * _

        expect: 'NEW has no same-name match in the target — only the override covers it, so no coverage exception'
        rendered.contains('case NEW:')
        rendered.contains('return com.example.Status.CREATED;')
    }

    // ---- effectiveOverrides: only a real target constant is stamped consumed (design D3) ----------------------------

    def 'effectiveOverrides keeps only the overrides naming a real target constant'() {
        TypeElement targetElement = Mock()
        def valid = enumOverride('NEW', 'CREATED')
        def invalid = enumOverride('OLD', 'ARCHIVED')

        when:
        def kept = enumConversion.effectiveOverrides(targetType, [valid, invalid], ctx)

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(targetElement)
        1 * ctx.membersOf(targetElement) >> { [constant('CREATED')].stream() }
        0 * _

        expect:
        kept == [valid] as Set
    }

    // ---- resolveStyle -----------------------------------------------------------------------------------------

    def 'resolveStyle AUTO resolves to ARROW on Java 14 and newer'() {
        when:
        def fourteen = enumConversion.resolveStyle(Optional.empty(), SourceVersion.valueOf('RELEASE_14'))
        def seventeen = enumConversion.resolveStyle(Optional.empty(), SourceVersion.valueOf('RELEASE_17'))

        then:
        0 * _

        expect:
        fourteen == SwitchStyle.ARROW
        seventeen == SwitchStyle.ARROW
    }

    def 'resolveStyle AUTO resolves to CLASSIC below Java 14'() {
        when:
        def style = enumConversion.resolveStyle(Optional.empty(), SourceVersion.RELEASE_11)

        then:
        0 * _

        expect:
        style == SwitchStyle.CLASSIC
    }

    def 'resolveStyle honours an explicit CLASSIC or ARROW regardless of the target version'() {
        when:
        def classic = enumConversion.resolveStyle(Optional.of('CLASSIC'), SourceVersion.valueOf('RELEASE_17'))
        def arrow = enumConversion.resolveStyle(Optional.of('ARROW'), SourceVersion.RELEASE_11)

        then:
        0 * _

        expect:
        classic == SwitchStyle.CLASSIC
        arrow == SwitchStyle.ARROW
    }

    // ---- parseStyle / toStyle: the strategy parses the raw option value itself -----------------------------------

    def 'parseStyle degrades an absent value to AUTO'() {
        when:
        def style = enumConversion.parseStyle(Optional.empty())

        then:
        0 * _

        expect:
        style == SwitchStyle.AUTO
    }

    def 'parseStyle reads a present value through toStyle'() {
        when:
        def style = enumConversion.parseStyle(Optional.of('arrow'))

        then:
        0 * _

        expect:
        style == SwitchStyle.ARROW
    }

    def 'toStyle reads a recognised value case-insensitively'() {
        when:
        def classic = enumConversion.toStyle('classic')
        def arrow = enumConversion.toStyle('ARROW')
        def auto = enumConversion.toStyle('Auto')

        then:
        0 * _

        expect:
        classic == SwitchStyle.CLASSIC
        arrow == SwitchStyle.ARROW
        auto == SwitchStyle.AUTO
    }

    def 'toStyle degrades an unrecognised value to AUTO'() {
        when:
        def style = enumConversion.toStyle('sideways')

        then:
        0 * _

        expect:
        style == SwitchStyle.AUTO
    }

    // ---- buildMapping (task 6.2: name-match, then @MapEnum precedence) --------------------------------------------

    def 'buildMapping same-name-matches every source constant with an identically-named target constant'() {
        when:
        def mapping = enumConversion.buildMapping(['CREATED', 'FULFILLED'], ['CREATED', 'FULFILLED', 'ARCHIVED'], [])

        then:
        0 * _

        expect:
        mapping == [CREATED: 'CREATED', FULFILLED: 'FULFILLED']
    }

    def 'buildMapping leaves an unmatched, un-overridden source constant uncovered'() {
        when:
        def mapping = enumConversion.buildMapping(['NEW'], ['CREATED'], [])

        then:
        0 * _

        expect:
        mapping == [:]
    }

    def 'buildMapping applies a @MapEnum override with precedence over a coincidental same-name match'() {
        when:
        def mapping = enumConversion.buildMapping(['NEW'], ['NEW', 'CREATED'], [enumOverride('NEW', 'CREATED')])

        then:
        0 * _

        expect:
        mapping == [NEW: 'CREATED']
    }

    def 'buildMapping applies a @MapEnum override for a source with no same-name match at all'() {
        when:
        def mapping = enumConversion.buildMapping(['NEW'], ['CREATED'], [enumOverride('NEW', 'CREATED')])

        then:
        0 * _

        expect:
        mapping == [NEW: 'CREATED']
    }

    // ---- renderClassic: coverage is guaranteed by sourceBound before render ever runs ------------------------------

    def 'renderClassic renders a case per source constant, in order, plus a defensive default'() {
        when:
        def rendered = enumConversion.renderClassic(CodeBlock.of('v'), targetType, ['NEW', 'COMPLETED'],
                [NEW: 'CREATED', COMPLETED: 'FULFILLED']).toString()

        then:
        2 * targetType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('com.example', 'Status')
        0 * _

        expect:
        rendered == '''\
switch (v) {
  case NEW:
    return com.example.Status.CREATED;
  case COMPLETED:
    return com.example.Status.FULFILLED;
  default:
    throw new java.lang.IllegalStateException("Unexpected enum constant");
}
'''
    }

    // ---- renderArrow: coverage is always deferred to javac's exhaustiveness check -----------------------------------

    def 'renderArrow emits an arm only for a covered constant, leaving the gap for javac to reject'() {
        when:
        def rendered = enumConversion.renderArrow(CodeBlock.of('v'), targetType, ['NEW', 'CANCELLED'], [NEW: 'CREATED'])
                .toString()

        then:
        1 * targetType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('com.example', 'Status')
        0 * _

        expect:
        rendered == '''\
return switch (v) {
  case NEW -> com.example.Status.CREATED;
};
'''
    }

    // ---- render: dispatches by the effective style, and the classic/arrow coverage split holds end-to-end ----------

    def 'render defers coverage entirely to javac on the arrow tier — no throw for the same incomplete coverage'() {
        TypeMirror sourceType = Mock()
        TypeElement sourceElement = Mock()
        TypeElement targetElement = Mock()
        BodyRenderContext context = Mock()

        when:
        def rendered = enumConversion.render(context, targetType, []).toString()

        then:
        1 * context.resolveCtx() >> ctx
        1 * context.portType('value') >> sourceType
        1 * ctx.asTypeElement(sourceType) >> Optional.of(sourceElement)
        1 * ctx.membersOf(sourceElement) >> { [constant('NEW'), constant('CANCELLED')].stream() }
        1 * ctx.asTypeElement(targetType) >> Optional.of(targetElement)
        1 * ctx.membersOf(targetElement) >> { [constant('NEW')].stream() }
        1 * ctx.option('percolate.switch.style') >> Optional.of('ARROW')
        1 * context.sourceVersion() >> SourceVersion.RELEASE_17
        1 * context.single() >> CodeBlock.of('v')
        1 * targetType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('com.example', 'Status')
        0 * _

        expect:
        rendered == '''\
return switch (v) {
  case NEW -> com.example.Status.NEW;
};
'''
    }

    // AUTO on a 14+ target must be resolved to ARROW before dispatch — the raw option is never what chooses a tier.
    def 'render resolves an AUTO style against the target version, reaching the arrow tier on 17'() {
        TypeMirror sourceType = Mock()
        TypeElement sourceElement = Mock()
        TypeElement targetElement = Mock()
        BodyRenderContext context = Mock()

        when:
        def rendered = enumConversion.render(context, targetType, []).toString()

        then:
        1 * context.resolveCtx() >> ctx
        1 * context.portType('value') >> sourceType
        1 * ctx.asTypeElement(sourceType) >> Optional.of(sourceElement)
        1 * ctx.membersOf(sourceElement) >> { [constant('NEW')].stream() }
        1 * ctx.asTypeElement(targetType) >> Optional.of(targetElement)
        1 * ctx.membersOf(targetElement) >> { [constant('NEW')].stream() }
        1 * ctx.option('percolate.switch.style') >> Optional.empty()
        1 * context.sourceVersion() >> SourceVersion.RELEASE_17
        1 * context.single() >> CodeBlock.of('v')
        1 * targetType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('com.example', 'Status')
        0 * _

        expect:
        rendered == '''\
return switch (v) {
  case NEW -> com.example.Status.NEW;
};
'''
    }

    // The classic tier is chosen by the same resolveStyle call, from the target version rather than the style option.
    def 'render falls to the classic tier on a pre-14 target version'() {
        TypeMirror sourceType = Mock()
        TypeElement sourceElement = Mock()
        TypeElement targetElement = Mock()
        BodyRenderContext context = Mock()

        when:
        def rendered = enumConversion.render(context, targetType, []).toString()

        then:
        1 * context.resolveCtx() >> ctx
        1 * context.portType('value') >> sourceType
        1 * ctx.asTypeElement(sourceType) >> Optional.of(sourceElement)
        1 * ctx.membersOf(sourceElement) >> { [constant('NEW')].stream() }
        1 * ctx.asTypeElement(targetType) >> Optional.of(targetElement)
        1 * ctx.membersOf(targetElement) >> { [constant('NEW')].stream() }
        1 * ctx.option('percolate.switch.style') >> Optional.empty()
        1 * context.sourceVersion() >> SourceVersion.RELEASE_11
        1 * context.single() >> CodeBlock.of('v')
        1 * targetType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('com.example', 'Status')
        0 * _

        expect:
        rendered == '''\
switch (v) {
  case NEW:
    return com.example.Status.NEW;
  default:
    throw new java.lang.IllegalStateException("Unexpected enum constant");
}
'''
    }

    // ---- sourceBound: vetoes a non-enum source or an uncovered one before render ever runs (design D6) -------------

    def 'sourceBound refuses a non-enum source, naming it, without inspecting its constants'() {
        TypeMirror sourceType = Mock()

        when:
        def refusal = enumConversion.sourceBound(targetType, []).check(TypeUse.nonNull(sourceType), ctx)

        then:
        1 * ctx.isEnum(sourceType) >> false
        1 * sourceType.toString() >> 'Source'
        0 * _

        expect:
        verifyAll((Offer.Refusal) refusal.get()) {
            message == 'enum conversion requires an enum source, found Source'
            subject.is(Subjects.none())
        }
    }

    def 'sourceBound refuses an enum source with an uncovered constant, naming it'() {
        TypeMirror sourceType = Mock()
        TypeElement sourceElement = Mock()
        TypeElement targetElement = Mock()

        when:
        def refusal = enumConversion.sourceBound(targetType, []).check(TypeUse.nonNull(sourceType), ctx)

        then:
        1 * ctx.isEnum(sourceType) >> true
        1 * ctx.asTypeElement(sourceType) >> Optional.of(sourceElement)
        1 * ctx.membersOf(sourceElement) >> { [constant('NEW'), constant('CANCELLED')].stream() }
        1 * ctx.asTypeElement(targetType) >> Optional.of(targetElement)
        1 * ctx.membersOf(targetElement) >> { [constant('NEW')].stream() }
        0 * _

        expect:
        verifyAll((Offer.Refusal) refusal.get()) {
            message == 'no @MapEnum or same-name match covers source constant(s): CANCELLED'
            subject.is(Subjects.none())
        }
    }

    def 'sourceBound accepts an enum source whose constants are fully covered'() {
        TypeMirror sourceType = Mock()
        TypeElement sourceElement = Mock()
        TypeElement targetElement = Mock()

        when:
        def refusal = enumConversion.sourceBound(targetType, []).check(TypeUse.nonNull(sourceType), ctx)

        then:
        1 * ctx.isEnum(sourceType) >> true
        1 * ctx.asTypeElement(sourceType) >> Optional.of(sourceElement)
        1 * ctx.membersOf(sourceElement) >> { [constant('NEW')].stream() }
        1 * ctx.asTypeElement(targetType) >> Optional.of(targetElement)
        1 * ctx.membersOf(targetElement) >> { [constant('NEW')].stream() }
        0 * _

        expect:
        refusal.empty
    }

    // ---- enumConstantNames -------------------------------------------------------------------------------------

    def 'enumConstantNames returns only the declared enum constants, in order, excluding other members'() {
        TypeElement element = Mock()

        when:
        def names = enumConversion.enumConstantNames(ctx, targetType)

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(element)
        1 * ctx.membersOf(element) >> { [constant('NEW'), constant('COMPLETED'), nonConstantMember()].stream() }
        0 * _

        expect:
        names == ['NEW', 'COMPLETED']
    }

    def 'enumConstantNames is empty for a type with no backing element'() {
        when:
        def names = enumConversion.enumConstantNames(ctx, targetType)

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.empty()
        0 * _

        expect:
        names.empty
    }

    private static DirectiveInput enumOverride(final String source, final String target) {
        DirectiveInput.structured('enum', [source: source, target: target], Subjects.none())
    }

    private static Element constant(final String simpleName) {
        [getKind: { -> ElementKind.ENUM_CONSTANT }, getSimpleName: { -> name(simpleName) }] as Element
    }

    private static Element nonConstantMember() {
        [getKind: { -> ElementKind.METHOD }, getSimpleName: { -> name('values') }] as Element
    }

    private static Name name(final String value) {
        [toString: { -> value }] as Name
    }
}
