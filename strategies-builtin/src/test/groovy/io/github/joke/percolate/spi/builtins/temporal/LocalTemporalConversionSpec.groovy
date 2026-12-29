package io.github.joke.percolate.spi.builtins.temporal

import io.github.joke.percolate.spi.builtins.test.Steps
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.Labels
import io.github.joke.percolate.spi.builtins.test.Goals
import io.github.joke.percolate.spi.Rule
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/**
 * {@link LocalTemporalConversion} unit-tested mock-only over the {@link ResolveCtx} type-query seam: the local
 * family's {@code LocalDate ⇄ LocalDateTime} hop is driven entirely by stubbed seam questions. No javac.
 */
@Tag('unit')
class LocalTemporalConversionSpec extends Specification {

    ResolveCtx ctx = Mock()
    LocalTemporalConversion localTemporalConversion = new LocalTemporalConversion()

    TypeMirror localDateType = Mock()
    TypeMirror localDateTimeType = Mock()

    TypeElement localDateElement = Mock()
    TypeElement localDateTimeElement = Mock()

    def 'demanding LocalDateTime from LocalDate uses atStartOfDay() — the source inherently has no time'() {
        when:
        def specs = Steps.of(localTemporalConversion.conversions(Goals.forTarget(localDateTimeType), ctx))
        def rendered = specs[0].codegen.render(singleInput(CodeBlock.of('d'))).toString()

        then:
        1 * ctx.isType(localDateTimeType, 'java.time.LocalDateTime') >> true
        1 * ctx.typeElementNamed('java.time.LocalDate') >> localDateElement
        1 * ctx.typeElementNamed('java.time.LocalDateTime') >> localDateTimeElement
        1 * localDateElement.asType() >> localDateType
        1 * localDateTimeElement.asType() >> localDateTimeType
        1 * localDateType.kind
        1 * localDateTimeType.kind
        0 * _

        expect:
        specs.size() == 1
        specs[0].premises.size() == 1
        specs[0].premises[0].type.type.is(localDateType)
        specs[0].kind == Rule.Kind.CONVERT
        specs[0].weight == Weights.STEP
        specs[0].label == "${localDateType}${Labels.ARROW}${localDateTimeType}"
        rendered == 'd.atStartOfDay()'
    }

    def 'demanding LocalDate from LocalDateTime uses toLocalDate() — a requested narrowing, not a hub truncation'() {
        when:
        def specs = Steps.of(localTemporalConversion.conversions(Goals.forTarget(localDateType), ctx))
        def rendered = specs[0].codegen.render(singleInput(CodeBlock.of('dt'))).toString()

        then:
        1 * ctx.isType(localDateType, 'java.time.LocalDateTime') >> false
        1 * ctx.isType(localDateType, 'java.time.LocalDate') >> true
        1 * ctx.typeElementNamed('java.time.LocalDate') >> localDateElement
        1 * ctx.typeElementNamed('java.time.LocalDateTime') >> localDateTimeElement
        1 * localDateElement.asType() >> localDateType
        1 * localDateTimeElement.asType() >> localDateTimeType
        1 * localDateTimeType.kind
        1 * localDateType.kind
        1 * ctx.typeElementNamed('java.sql.Date')
        1 * ctx.typeElementNamed('java.time.LocalDate')
        0 * _

        expect:
        specs.size() == 1
        specs[0].premises[0].type.type.is(localDateTimeType)
        specs[0].weight == Weights.STEP
        specs[0].label == "${localDateTimeType}${Labels.ARROW}${localDateType}"
        rendered == 'dt.toLocalDate()'
    }

    def 'a non-local temporal target is not matched'() {
        TypeMirror instantType = Mock()

        when:
        def specs = Steps.of(localTemporalConversion.conversions(Goals.forTarget(instantType), ctx))

        then:
        1 * ctx.isType(instantType, 'java.time.LocalDateTime') >> false
        1 * ctx.isType(instantType, 'java.time.LocalDate') >> false
        1 * ctx.isType(instantType, 'java.time.LocalTime') >> false
        0 * _

        expect:
        specs.empty
    }

    def 'demanding LocalTime reads a java.sql.Time by its own method'() {
        TypeMirror localTimeType = Mock()
        TypeMirror sqlTimeType = Mock()
        TypeElement localTimeElement = Mock()
        TypeElement sqlTimeElement = Mock()

        when:
        def specs = Steps.of(localTemporalConversion.conversions(Goals.forTarget(localTimeType), ctx))
        def rendered = specs[0].codegen.render(singleInput(CodeBlock.of('t'))).toString()

        then:
        1 * ctx.isType(localTimeType, 'java.time.LocalDateTime') >> false
        1 * ctx.isType(localTimeType, 'java.time.LocalDate') >> false
        1 * ctx.isType(localTimeType, 'java.time.LocalTime') >> true
        1 * ctx.typeElementNamed('java.sql.Time') >> sqlTimeElement
        1 * ctx.typeElementNamed('java.time.LocalTime') >> localTimeElement
        1 * sqlTimeElement.asType() >> sqlTimeType
        1 * localTimeElement.asType() >> localTimeType
        1 * sqlTimeType.kind
        1 * localTimeType.kind
        0 * _

        expect:
        specs.size() == 1
        specs[0].premises[0].type.type.is(sqlTimeType)
        specs[0].weight == Weights.STEP
        specs[0].label == "${sqlTimeType}${Labels.ARROW}${localTimeType}"
        rendered == 't.toLocalTime()'
    }

    def 'no SQL step exists without the type of the source'() {
        when:
        def step = Steps.unwrap(localTemporalConversion.sqlStep('java.sql.Date', 'java.time.LocalDate', 'toLocalDate', ctx))

        then:
        1 * ctx.typeElementNamed('java.sql.Date')
        1 * ctx.typeElementNamed('java.time.LocalDate') >> localDateElement
        0 * _

        expect:
        step.empty
    }

    def 'no SQL step exists without the type of the target'() {
        when:
        def step = Steps.unwrap(localTemporalConversion.sqlStep('java.sql.Date', 'java.time.LocalDate', 'toLocalDate', ctx))

        then:
        1 * ctx.typeElementNamed('java.sql.Date') >> localDateElement
        1 * ctx.typeElementNamed('java.time.LocalDate')
        0 * _

        expect:
        step.empty
    }

    def 'atStartOfDayStep returns empty when LocalDate is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def step = Steps.unwrap(localTemporalConversion.atStartOfDayStep(freshCtx))

        then:
        1 * freshCtx.typeElementNamed('java.time.LocalDate')
        1 * freshCtx.typeElementNamed('java.time.LocalDateTime') >> localDateTimeElement
        0 * _

        expect:
        step.empty
    }

    def 'atStartOfDayStep returns empty when LocalDateTime is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def step = Steps.unwrap(localTemporalConversion.atStartOfDayStep(freshCtx))

        then:
        1 * freshCtx.typeElementNamed('java.time.LocalDate') >> localDateElement
        1 * freshCtx.typeElementNamed('java.time.LocalDateTime')
        0 * _

        expect:
        step.empty
    }

    def 'toLocalDateStep returns empty when LocalDate is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def step = Steps.unwrap(localTemporalConversion.toLocalDateStep(freshCtx))

        then:
        1 * freshCtx.typeElementNamed('java.time.LocalDate')
        1 * freshCtx.typeElementNamed('java.time.LocalDateTime') >> localDateTimeElement
        0 * _

        expect:
        step.empty
    }

    def 'toLocalDateStep returns empty when LocalDateTime is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def step = Steps.unwrap(localTemporalConversion.toLocalDateStep(freshCtx))

        then:
        1 * freshCtx.typeElementNamed('java.time.LocalDate') >> localDateElement
        1 * freshCtx.typeElementNamed('java.time.LocalDateTime')
        0 * _

        expect:
        step.empty
    }

    private static IncomingValues singleInput(final CodeBlock value) {
        [single: { -> value }] as IncomingValues
    }
}
