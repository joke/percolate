package io.github.joke.percolate.spi.builtins.temporal

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.Labels
import io.github.joke.percolate.spi.builtins.test.Demands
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

    TypeElement stringElement = Mock()
    TypeElement localDateElement = Mock()
    TypeElement localDateTimeElement = Mock()
    TypeElement offsetDateTimeElement = Mock()
    TypeElement zonedDateTimeElement = Mock()

    static IncomingValues memberInput(final CodeBlock single, final String dedupKey, final CodeBlock memberRef) {
        [single: { -> single }, member: { String key -> key == dedupKey ? memberRef : null }] as IncomingValues
    }

    def 'parsing String into LocalDate requests a hoisted formatter, stamps format consumed, and is partial'() {
        when:
        def specs = temporalFormat.expand(Demands.withFormat(localDateType, 'yyyy-MM-dd'), ctx)*.spec
        def spec = specs[0]
        def dedupKey = spec.memberRequests[0].dedupKey
        def rendered = spec.codegen.render(memberInput(CodeBlock.of('s'), dedupKey, CodeBlock.of('FMT'))).toString()

        then:
        1 * ctx.isType(localDateType, 'java.lang.String') >> false
        1 * ctx.isType(localDateType, 'java.time.LocalDate') >> true
        1 * ctx.typeElementNamed('java.lang.String') >> stringElement
        1 * stringElement.asType() >> stringType
        1 * stringType.kind
        1 * localDateType.kind
        // JavaPoet resolves the $T parse target through the mirror's own visitor.
        1 * localDateType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('java.time', 'LocalDate')
        0 * _

        expect:
        specs.size() == 1
        spec.partial
        spec.ports.size() == 1
        spec.ports[0].type.is(stringType)
        spec.outputType.is(localDateType)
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
        def specs = temporalFormat.expand(Demands.withFormat(stringType, 'yyyy-MM-dd'), ctx)*.spec
        def localDateSpec = specs.find { it.ports[0].type.is(localDateType) }
        def dedupKey = localDateSpec.memberRequests[0].dedupKey
        def rendered = localDateSpec.codegen.render(memberInput(CodeBlock.of('d'), dedupKey, CodeBlock.of('FMT'))).toString()

        then:
        1 * ctx.isType(stringType, 'java.lang.String') >> true
        1 * ctx.typeElementNamed('java.time.LocalDate') >> localDateElement
        1 * ctx.typeElementNamed('java.time.LocalDateTime') >> localDateTimeElement
        1 * ctx.typeElementNamed('java.time.OffsetDateTime') >> offsetDateTimeElement
        1 * ctx.typeElementNamed('java.time.ZonedDateTime') >> zonedDateTimeElement
        1 * localDateElement.asType() >> localDateType
        1 * localDateTimeElement.asType() >> localDateTimeType
        1 * offsetDateTimeElement.asType() >> offsetDateTimeType
        1 * zonedDateTimeElement.asType() >> zonedDateTimeType
        4 * stringType.kind
        1 * localDateType.kind
        1 * localDateTimeType.kind
        1 * offsetDateTimeType.kind
        1 * zonedDateTimeType.kind
        0 * _

        expect:
        specs.size() == 4
        specs*.ports*.get(0)*.type as Set ==
                [localDateType, localDateTimeType, offsetDateTimeType, zonedDateTimeType] as Set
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
        def first = temporalFormat.expand(Demands.withFormat(localDateType, 'yyyy-MM-dd'), ctx)*.spec
        def second = temporalFormat.expand(Demands.withFormat(localDateType, 'yyyy-MM-dd'), ctx)*.spec

        then:
        2 * ctx.isType(localDateType, 'java.lang.String') >> false
        2 * ctx.isType(localDateType, 'java.time.LocalDate') >> true
        2 * ctx.typeElementNamed('java.lang.String') >> stringElement
        2 * stringElement.asType() >> stringType
        2 * stringType.kind
        2 * localDateType.kind
        0 * _

        expect:
        first[0].memberRequests[0].dedupKey == second[0].memberRequests[0].dedupKey
    }

    def 'two demands with distinct patterns request formatters under distinct dedup keys'() {
        when:
        def first = temporalFormat.expand(Demands.withFormat(localDateType, 'yyyy-MM-dd'), ctx)*.spec
        def second = temporalFormat.expand(Demands.withFormat(localDateType, 'dd.MM.yyyy'), ctx)*.spec

        then:
        2 * ctx.isType(localDateType, 'java.lang.String') >> false
        2 * ctx.isType(localDateType, 'java.time.LocalDate') >> true
        2 * ctx.typeElementNamed('java.lang.String') >> stringElement
        2 * stringElement.asType() >> stringType
        2 * stringType.kind
        2 * localDateType.kind
        0 * _

        expect:
        first[0].memberRequests[0].dedupKey != second[0].memberRequests[0].dedupKey
    }

    def 'a demand with no format directive is not matched'() {
        when:
        def specs = temporalFormat.expand(Demands.forTarget(localDateType), ctx).toList()

        then:
        0 * _

        expect:
        specs.empty
    }

    def '@Map(format) on a non-temporal, non-String target is not matched (nothing to consume it)'() {
        TypeMirror intType = Mock()

        when:
        def specs = temporalFormat.expand(Demands.withFormat(intType, 'yyyy-MM-dd'), ctx).toList()

        then:
        1 * ctx.isType(intType, 'java.lang.String') >> false
        1 * ctx.isType(intType, 'java.time.LocalDate') >> false
        1 * ctx.isType(intType, 'java.time.LocalDateTime') >> false
        1 * ctx.isType(intType, 'java.time.OffsetDateTime') >> false
        1 * ctx.isType(intType, 'java.time.ZonedDateTime') >> false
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
        def step = temporalFormat.formatStep('java.time.LocalDate', stringType, temporalFormat.formatterRequest('p'),
                formatInput(), freshCtx)

        then:
        1 * freshCtx.typeElementNamed('java.time.LocalDate')
        0 * _

        expect:
        step.empty
    }

    def 'parseStep returns empty when the target is not a roster type'() {
        TypeMirror intType = Mock()

        when:
        def step = temporalFormat.parseStep(intType, temporalFormat.formatterRequest('p'), formatInput(), ctx)

        then:
        1 * ctx.isType(intType, 'java.time.LocalDate') >> false
        1 * ctx.isType(intType, 'java.time.LocalDateTime') >> false
        1 * ctx.isType(intType, 'java.time.OffsetDateTime') >> false
        1 * ctx.isType(intType, 'java.time.ZonedDateTime') >> false
        0 * _

        expect:
        step.empty
    }

    def 'parseStep returns empty when String itself is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def step = temporalFormat.parseStep(localDateType, temporalFormat.formatterRequest('p'), formatInput(), freshCtx)

        then:
        1 * freshCtx.isType(localDateType, 'java.time.LocalDate') >> true
        1 * freshCtx.typeElementNamed('java.lang.String')
        0 * _

        expect:
        step.empty
    }

    private static DirectiveInput formatInput() {
        DirectiveInput.scalar('format', 'p', Subjects.none())
    }
}
