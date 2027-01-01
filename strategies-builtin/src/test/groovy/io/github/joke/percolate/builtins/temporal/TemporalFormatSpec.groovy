package io.github.joke.percolate.builtins.temporal

import io.github.joke.percolate.builtins.test.Steps
import io.github.joke.percolate.spi.type.Nullability
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.directive.DirectiveInput
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.conversion.Refusal
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.builtins.Labels
import io.github.joke.percolate.builtins.test.Goals
import io.github.joke.percolate.spi.conversion.Rule
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror
import javax.lang.model.type.TypeVisitor

/**
 * {@link TemporalFormat} unit-tested mock-only: {@code @Map(format = …)} parsing/rendering across the
 * {@code java.time} roster, backed by a hoisted shared {@code DateTimeFormatter} member request.
 */
@Tag('unit')
class TemporalFormatSpec extends Specification {

    ResolveCtx ctx = Mock()
    TemporalFormat temporalFormat = new TemporalFormat()

    TypeMirror stringType = Mock()
    TypeMirror localDateType = Mock()
    TypeMirror localDateTimeType = Mock()
    TypeMirror offsetDateTimeType = Mock()
    TypeMirror zonedDateTimeType = Mock()
    TypeMirror instantType = Mock()

    TypeElement stringElement = Mock()
    TypeElement localDateElement = Mock()
    TypeElement localDateTimeElement = Mock()
    TypeElement offsetDateTimeElement = Mock()
    TypeElement zonedDateTimeElement = Mock()
    TypeElement instantElement = Mock()

    static CodeContext memberInput(final CodeBlock single, final String dedupKey, final CodeBlock memberRef) {
        [value: { -> single }, member: { String key -> key == dedupKey ? memberRef : null }] as CodeContext
    }

    def 'parsing String into LocalDate requests a hoisted formatter, stamps format consumed, and is not partial'() {
        when:
        def specs = Steps.of(temporalFormat.conversions(Goals.withFormat(localDateType, 'yyyy-MM-dd', null, Nullability.NULLABLE), ctx))
        def spec = specs[0]
        def dedupKey = spec.memberRequests[0].dedupKey
        def rendered = spec.codegen.render(memberInput(CodeBlock.of('s'), dedupKey, CodeBlock.of('FMT'))).toString()

        then:
        1 * ctx.isType(TypeUse.nullable(localDateType), 'java.lang.String') >> false
        1 * ctx.isType(TypeUse.nullable(localDateType), 'java.time.Instant') >> false
        1 * ctx.isType(TypeUse.nullable(localDateType), 'java.time.LocalDate') >> true
        1 * ctx.typeNamed('java.lang.String') >> Optional.of(TypeUse.nonNull(stringType))
        1 * stringType.kind
        1 * localDateType.kind
        // JavaPoet resolves the $T parse target through the mirror's own visitor.
        1 * localDateType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('java.time', 'LocalDate')
        0 * _

        expect:
        specs.size() == 1
        !spec.partial
        spec.premises.size() == 1
        spec.premises[0].type.type.is(stringType)
        spec.kind == Rule.Kind.CONVERT
        spec.weight == Weights.STEP
        spec.consumed*.key == ['format']
        spec.memberRequests.size() == 1
        spec.memberRequests[0].fieldType.toString() == 'java.time.format.DateTimeFormatter'
        spec.memberRequests[0].initializer.toString().contains('DateTimeFormatter.ofPattern("yyyy-MM-dd")')

        and: 'the codegen parses the incoming String with the member resolved by dedup key'
        spec.label == "${stringType}${Labels.ARROW}${localDateType}"
        rendered == 'java.time.LocalDate.parse(s, FMT)'
    }

    def 'formatting a java.time value to String over-emits one candidate per roster type, all sharing the formatter dedup key'() {
        when:
        def specs = Steps.of(temporalFormat.conversions(Goals.withFormat(stringType, 'yyyy-MM-dd'), ctx))
        def localDateSpec = specs.find { it.premises[0].type.type.is(localDateType) }
        def dedupKey = localDateSpec.memberRequests[0].dedupKey
        def rendered = localDateSpec.codegen.render(memberInput(CodeBlock.of('d'), dedupKey, CodeBlock.of('FMT'))).toString()

        then:
        1 * ctx.isType(TypeUse.nonNull(stringType), 'java.lang.String') >> true
        1 * ctx.typeNamed('java.time.LocalDate') >> Optional.of(TypeUse.nonNull(localDateType))
        1 * ctx.typeNamed('java.time.LocalDateTime') >> Optional.of(TypeUse.nonNull(localDateTimeType))
        1 * ctx.typeNamed('java.time.OffsetDateTime') >> Optional.of(TypeUse.nonNull(offsetDateTimeType))
        1 * ctx.typeNamed('java.time.ZonedDateTime') >> Optional.of(TypeUse.nonNull(zonedDateTimeType))
        1 * ctx.typeNamed('java.time.Instant') >> Optional.of(TypeUse.nonNull(instantType))
        1 * ctx.option('percolate.time.zone') >> Optional.empty()
        1 * instantType.kind
        5 * stringType.kind
        1 * localDateType.kind
        1 * localDateTimeType.kind
        1 * offsetDateTimeType.kind
        1 * zonedDateTimeType.kind
        0 * _

        expect:
        specs.size() == 5
        specs*.premises*.get(0)*.type*.type as Set ==
                [localDateType, localDateTimeType, offsetDateTimeType, zonedDateTimeType, instantType] as Set
        specs.every { !it.partial }
        specs*.memberRequests*.get(0)*.dedupKey.unique().size() == 1

        and: 'the LocalDate candidate renders type.format(formatter)'
        rendered == 'd.format(FMT)'
        localDateSpec.weight == Weights.STEP
        localDateSpec.label == "${localDateType}${Labels.ARROW}${stringType}"
        localDateSpec.consumed*.key == ['format']
    }

    def 'two demands with the same pattern request formatters under the same dedup key'() {
        when:
        def first = Steps.of(temporalFormat.conversions(Goals.withFormat(localDateType, 'yyyy-MM-dd'), ctx))
        def second = Steps.of(temporalFormat.conversions(Goals.withFormat(localDateType, 'yyyy-MM-dd'), ctx))

        then:
        2 * ctx.isType(TypeUse.nonNull(localDateType), 'java.lang.String') >> false
        2 * ctx.isType(TypeUse.nonNull(localDateType), 'java.time.Instant') >> false
        2 * ctx.isType(TypeUse.nonNull(localDateType), 'java.time.LocalDate') >> true
        2 * ctx.typeNamed('java.lang.String') >> Optional.of(TypeUse.nonNull(stringType))
        2 * stringType.kind
        2 * localDateType.kind
        0 * _

        expect:
        first[0].memberRequests[0].dedupKey == second[0].memberRequests[0].dedupKey
    }

    def 'two demands with distinct patterns request formatters under distinct dedup keys'() {
        when:
        def first = Steps.of(temporalFormat.conversions(Goals.withFormat(localDateType, 'yyyy-MM-dd'), ctx))
        def second = Steps.of(temporalFormat.conversions(Goals.withFormat(localDateType, 'dd.MM.yyyy'), ctx))

        then:
        2 * ctx.isType(TypeUse.nonNull(localDateType), 'java.lang.String') >> false
        2 * ctx.isType(TypeUse.nonNull(localDateType), 'java.time.Instant') >> false
        2 * ctx.isType(TypeUse.nonNull(localDateType), 'java.time.LocalDate') >> true
        2 * ctx.typeNamed('java.lang.String') >> Optional.of(TypeUse.nonNull(stringType))
        2 * stringType.kind
        2 * localDateType.kind
        0 * _

        expect:
        first[0].memberRequests[0].dedupKey != second[0].memberRequests[0].dedupKey
    }

    def 'a demand with no format directive is not matched'() {
        when:
        def specs = Steps.of(temporalFormat.conversions(Goals.forTarget(localDateType), ctx))

        then:
        0 * _

        expect:
        specs.empty
    }

    def '@Map(format) on a non-temporal, non-String target is not matched (nothing to consume it)'() {
        TypeMirror intType = Mock()

        when:
        def specs = Steps.of(temporalFormat.conversions(Goals.withFormat(intType, 'yyyy-MM-dd'), ctx))

        then:
        1 * ctx.isType(TypeUse.nonNull(intType), 'java.lang.String') >> false
        1 * ctx.isType(TypeUse.nonNull(intType), 'java.time.Instant') >> false
        1 * ctx.isType(TypeUse.nonNull(intType), 'java.time.LocalDate') >> false
        1 * ctx.isType(TypeUse.nonNull(intType), 'java.time.LocalDateTime') >> false
        1 * ctx.isType(TypeUse.nonNull(intType), 'java.time.OffsetDateTime') >> false
        1 * ctx.isType(TypeUse.nonNull(intType), 'java.time.ZonedDateTime') >> false
        0 * _

        expect:
        specs.empty
    }

    def 'formatterRequest builds a DateTimeFormatter member request keyed by the pattern'() {
        when:
        def request = temporalFormat.formatterRequest('yyyy-MM-dd')

        then:
        0 * _

        expect:
        request.fieldType.toString() == 'java.time.format.DateTimeFormatter'
        request.initializer.toString() == 'java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd")'
        request.dedupKey == 'temporal-format:yyyy-MM-dd'
    }

    def 'formatStep returns empty when the roster source type is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def step = Steps.unwrap(temporalFormat.formatStep('java.time.LocalDate', TypeUse.nonNull(stringType), temporalFormat.formatterRequest('p'),
                formatInput(), freshCtx))

        then:
        1 * freshCtx.typeNamed('java.time.LocalDate') >> Optional.empty()
        0 * _

        expect:
        step.empty
    }

    def 'parseStep returns empty when the target is not a roster type'() {
        TypeMirror intType = Mock()

        when:
        def step = Steps.unwrap(temporalFormat.parseStep(TypeUse.nonNull(intType), temporalFormat.formatterRequest('p'), formatInput(), ctx))

        then:
        1 * ctx.isType(TypeUse.nonNull(intType), 'java.time.LocalDate') >> false
        1 * ctx.isType(TypeUse.nonNull(intType), 'java.time.LocalDateTime') >> false
        1 * ctx.isType(TypeUse.nonNull(intType), 'java.time.OffsetDateTime') >> false
        1 * ctx.isType(TypeUse.nonNull(intType), 'java.time.ZonedDateTime') >> false
        0 * _

        expect:
        step.empty
    }

    def 'parseStep returns empty when String itself is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def step = Steps.unwrap(temporalFormat.parseStep(TypeUse.nonNull(localDateType), temporalFormat.formatterRequest('p'), formatInput(), freshCtx))

        then:
        1 * freshCtx.isType(TypeUse.nonNull(localDateType), 'java.time.LocalDate') >> true
        1 * freshCtx.typeNamed('java.lang.String') >> Optional.empty()
        0 * _

        expect:
        step.empty
    }

    def 'formatInstantStep formats with the zone and stamps #keys consumed'() {
        when:
        def step = Steps.unwrap(temporalFormat.formatInstantStep(Goals.withFormat(stringType, 'p', declared, Nullability.NULLABLE), temporalFormat.formatterRequest('p'),
                formatInput(), ctx)).get()
        def rendered = CodeBlock.of('$L\n', step.codegen
                .render(memberInput(CodeBlock.of('i'), 'temporal-format:p', CodeBlock.of('FMT')))).toString().trim()

        then:
        1 * ctx.typeNamed('java.time.Instant') >> Optional.of(TypeUse.nonNull(instantType))
        optionReads * ctx.option('percolate.time.zone') >> Optional.empty()
        1 * instantType.kind
        1 * stringType.kind
        0 * _

        expect:
        rendered == "FMT.withZone(java.time.ZoneId.${zone}).format(i)"
        verifyAll(step) {
            !partial
            weight == Weights.STEP
            premises[0].type.type.is(instantType)
            label == "${instantType}${Labels.ARROW}${stringType}"
            consumed*.key as Set == keys
            memberRequests*.dedupKey == ['temporal-format:p']
        }

        where:
        declared | zone              | keys                      | optionReads
        null     | 'systemDefault()' | ['format'] as Set         | 1
        'Z'      | 'of("Z")'         | ['format', 'zone'] as Set | 0
    }

    def 'a String is parsed into an Instant with the zone, and the step is not partial'() {
        when:
        def specs = Steps.of(temporalFormat.conversions(Goals.withFormat(instantType, 'HH', 'Z', Nullability.NULLABLE), ctx))
        def rendered = CodeBlock.of('$L\n', specs[0].codegen
                .render(memberInput(CodeBlock.of('s'), 'temporal-format:HH', CodeBlock.of('FMT')))).toString().trim()

        then:
        1 * ctx.isType(TypeUse.nullable(instantType), 'java.lang.String') >> false
        1 * ctx.isType(TypeUse.nullable(instantType), 'java.time.Instant') >> true
        1 * ctx.typeNamed('java.lang.String') >> Optional.of(TypeUse.nonNull(stringType))
        1 * instantType.kind
        1 * stringType.kind
        0 * _

        expect:
        specs.size() == 1
        rendered == 'FMT.withZone(java.time.ZoneId.of("Z")).parse(s, java.time.Instant::from)'
        verifyAll(specs[0]) {
            !partial
            weight == Weights.STEP
            premises[0].type.type.is(stringType)
            label == "${stringType}${Labels.ARROW}${instantType}"
            consumed*.key as Set == ['format', 'zone'] as Set
            memberRequests*.dedupKey == ['temporal-format:HH']
        }
    }

    def 'a pattern that DateTimeFormatter does not take is refused for a text and for a temporal target: #toText'() {
        def input = formatInput()

        when:
        def answers = Steps.of(temporalFormat.refusal(TypeUse.nonNull(localDateType), toText, input, 'wrong', ctx))

        then:
        asked * ctx.isType(TypeUse.nonNull(localDateType), 'java.time.Instant') >> true
        0 * _

        expect:
        answers.size() == 1
        answers[0] instanceof Refusal

        where:
        toText | asked
        true   | 0
        false  | 1
    }

    def 'a wrong pattern is no concern of a target that no format reaches'() {
        TypeMirror intType = Mock()

        when:
        def answers = Steps.of(temporalFormat.refusal(TypeUse.nonNull(intType), false, formatInput(), 'wrong', ctx))

        then:
        1 * ctx.isType(TypeUse.nonNull(intType), 'java.time.Instant') >> false
        4 * ctx.isType(TypeUse.nonNull(intType)) { it.startsWith('java.time.') } >> false
        0 * _

        expect:
        answers.empty
    }

    def 'it declares the option of the zone'() {
        expect:
        temporalFormat.options()*.name.toList() == ['percolate.time.zone']
    }

    def 'formatInstantStep returns empty when Instant is not resolvable'() {
        when:
        def step = Steps.unwrap(temporalFormat.formatInstantStep(Goals.withFormat(stringType, 'p'),
                temporalFormat.formatterRequest('p'), formatInput(), ctx))

        then:
        1 * ctx.typeNamed('java.time.Instant') >> Optional.empty()
        0 * _

        expect:
        step.empty
    }

    def 'parseInstantStep returns empty when String is not resolvable'() {
        when:
        def step = Steps.unwrap(temporalFormat.parseInstantStep(Goals.withFormat(instantType, 'p'),
                temporalFormat.formatterRequest('p'), formatInput(), ctx))

        then:
        1 * ctx.typeNamed('java.lang.String') >> Optional.empty()
        0 * _

        expect:
        step.empty
    }

    def 'consumed is the format input, and the zone input if it is declared'() {
        def zone = DirectiveInput.scalar('zone', 'UTC', Subjects.none())

        when:
        def with = temporalFormat.consumed(formatInput(), Optional.of(zone))
        def without = temporalFormat.consumed(formatInput(), Optional.empty())

        then:
        0 * _

        expect:
        with == [formatInput(), zone] as Set
        without == [formatInput()] as Set
    }

    def 'a wrong pattern gives the reason at the format, and no rule'() {
        def goal = Goals.withFormat(stringType, '{')

        when:
        def answers = Steps.of(temporalFormat.conversions(goal, ctx))

        then:
        1 * ctx.isType(TypeUse.nonNull(stringType), 'java.lang.String') >> true
        0 * _

        expect:
        answers.size() == 1
        answers[0] instanceof Refusal
        answers[0].subject.is(Subjects.none())
        answers[0].reason.apply(null).get().startsWith('format "{" is not a pattern of ')
    }

    def 'a type of java.time other than Instant is temporal'() {
        when:
        def temporal = temporalFormat.isTemporal(TypeUse.nonNull(localDateType), ctx)

        then:
        1 * ctx.isType(TypeUse.nonNull(localDateType), 'java.time.Instant') >> false
        (1..4) * ctx.isType(TypeUse.nonNull(localDateType)) { it.startsWith('java.time.') } >> true
        0 * _

        expect:
        temporal
    }

    private static DirectiveInput formatInput() {
        DirectiveInput.scalar('format', 'p', Subjects.none())
    }
}
