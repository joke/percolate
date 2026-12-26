package io.github.joke.percolate.spi.builtins.enumconversion

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.BodyCodegen
import io.github.joke.percolate.spi.BodyRenderContext
import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.Place
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Refusal
import io.github.joke.percolate.spi.builtins.Labels
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.SwitchStyle
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Goals
import io.github.joke.percolate.spi.Rule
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
 * {@link EnumConversion} unit-tested mock-only: the rule or the refusal comes from the source of the goal over the
 * {@link ResolveCtx} seam only, so {@code render} itself never fails — the source-dependent decisions (name-matching, {@code @MapEnum} precedence, classic-vs-arrow coverage)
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
        def specs = enumConversion.rules(
                Goals.demanding(TypeUse.nonNull(targetType), TypeUse.nonNull(Mock(TypeMirror))), ctx).toList()

        then:
        1 * ctx.isEnum(targetType) >> false
        0 * _

        expect:
        specs.empty
    }

    def 'a goal without a source gets no answer'() {
        when:
        def answers = enumConversion.rules(Goals.forTarget(targetType), ctx).toList()

        then:
        1 * ctx.isEnum(targetType) >> true
        0 * _

        expect:
        answers.empty
    }

    def 'an enum source gives one rule of statements at Weights.EXPENSIVE, so a declared method always wins'() {
        TypeMirror sourceType = Mock()
        def goal = Goals.demanding(TypeUse.nullable(targetType), TypeUse.nullable(sourceType))

        when:
        def answers = enumConversion.rules(goal, ctx).toList()

        then:
        1 * ctx.isEnum(targetType) >> true
        1 * ctx.isEnum(sourceType) >> true
        2 * ctx.asTypeElement(sourceType) >> Optional.empty()
        2 * ctx.asTypeElement(targetType) >> Optional.empty()
        1 * targetType.kind
        1 * targetType.toString() >> 'Status'
        0 * _

        expect:
        answers.size() == 1
        verifyAll(answers[0]) {
            kind == Rule.Kind.CONVERT
            label == 'enum' + Labels.ARROW + 'Status'
            weight == Weights.EXPENSIVE
            weight > Weights.STEP
            premises == [Premise.source(TypeUse.nonNull(sourceType))]
            codegen instanceof BodyCodegen
            consumed.empty
        }
    }

    def 'a source that is no enum is refused, with its name'() {
        TypeMirror sourceType = Mock()
        Place place = Mock()

        when:
        def answers = enumConversion.rules(
                Goals.demanding(TypeUse.nonNull(targetType), TypeUse.nonNull(sourceType)), ctx).toList()
        def text = answers[0].text.apply(place)

        then:
        1 * ctx.isEnum(targetType) >> true
        1 * ctx.isEnum(sourceType) >> false
        1 * sourceType.toString() >> 'Source'
        0 * _

        expect:
        answers[0] instanceof Refusal
        answers[0].subject.is(Subjects.none())
        text == Optional.of('enum conversion requires an enum source, found Source')
    }

    // The @MapEnum entries that name a real target constant are stamped consumed on the rule, which is how the
    // engine later tells a used entry from one without an effect.
    def 'the conversion stamps the effective entries as consumed, and its code renders the overrides'() {
        TypeElement sourceElement = Mock()
        TypeElement targetElement = Mock()
        BodyRenderContext context = Mock()
        TypeMirror sourceType = Mock()
        def effective = enumOverride('NEW', 'CREATED')
        def inert = enumOverride('OLD', 'ARCHIVED')

        when:
        def rule = enumConversion.conversion(TypeUse.nonNull(sourceType), targetType, [effective, inert], ctx)
        def rendered = rule.codegen.render(context).toString()

        then:
        1 * ctx.asTypeElement(sourceType) >> Optional.of(sourceElement)
        1 * ctx.membersOf(sourceElement) >> { [constant('NEW')].stream() }
        2 * ctx.asTypeElement(targetType) >> Optional.of(targetElement)
        2 * ctx.membersOf(targetElement) >> { [constant('CREATED')].stream() }
        1 * targetType.kind
        1 * targetType.toString() >> 'Status'
        1 * ctx.option('percolate.switch.style') >> Optional.of('CLASSIC')
        1 * context.sourceVersion() >> SourceVersion.RELEASE_11
        1 * context.single() >> CodeBlock.of('v')
        1 * targetType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('com.example', 'Status')
        0 * _

        expect:
        rule.consumed == [effective] as Set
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
        BodyRenderContext context = Mock()

        when:
        def rendered = enumConversion.render(context, targetType, ['NEW', 'CANCELLED'], [NEW: 'NEW'], ctx).toString()

        then:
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
        BodyRenderContext context = Mock()

        when:
        def rendered = enumConversion.render(context, targetType, ['NEW'], [NEW: 'NEW'], ctx).toString()

        then:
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
        BodyRenderContext context = Mock()

        when:
        def rendered = enumConversion.render(context, targetType, ['NEW'], [NEW: 'NEW'], ctx).toString()

        then:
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

    // ---- refusalOf: a source that is no enum, or has a constant without a target ----------------------------------

    def 'refusalOf refuses an enum source with a constant without a target, and names it'() {
        TypeMirror sourceType = Mock()
        TypeElement sourceElement = Mock()
        TypeElement targetElement = Mock()
        Place place = Mock()

        when:
        def refusal = enumConversion.refusalOf(sourceType, ctx, targetType, [])
        def text = refusal.get().text.apply(place)

        then:
        1 * ctx.isEnum(sourceType) >> true
        1 * ctx.asTypeElement(sourceType) >> Optional.of(sourceElement)
        1 * ctx.membersOf(sourceElement) >> { [constant('NEW'), constant('CANCELLED')].stream() }
        1 * ctx.asTypeElement(targetType) >> Optional.of(targetElement)
        1 * ctx.membersOf(targetElement) >> { [constant('NEW')].stream() }
        0 * _

        expect:
        refusal.get().subject.is(Subjects.none())
        text == Optional.of('no @MapEnum or same-name match covers source constant(s): CANCELLED')
    }

    def 'refusalOf accepts an enum source whose constants all have a target'() {
        TypeMirror sourceType = Mock()
        TypeElement sourceElement = Mock()
        TypeElement targetElement = Mock()

        when:
        def refusal = enumConversion.refusalOf(sourceType, ctx, targetType, [])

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
