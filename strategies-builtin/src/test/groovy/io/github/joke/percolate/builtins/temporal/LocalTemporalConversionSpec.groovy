package io.github.joke.percolate.builtins.temporal

import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.builtins.test.Steps
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.builtins.Labels
import io.github.joke.percolate.builtins.test.Goals
import io.github.joke.percolate.spi.conversion.Rule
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
        1 * ctx.isType(TypeUse.nonNull(localDateTimeType), 'java.time.LocalDateTime') >> true
        1 * ctx.typeNamed('java.time.LocalDate') >> Optional.of(TypeUse.nonNull(localDateType))
        1 * ctx.typeNamed('java.time.LocalDateTime') >> Optional.of(TypeUse.nonNull(localDateTimeType))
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
        1 * ctx.isType(TypeUse.nonNull(localDateType), 'java.time.LocalDateTime') >> false
        1 * ctx.isType(TypeUse.nonNull(localDateType), 'java.time.LocalDate') >> true
        1 * ctx.typeNamed('java.time.LocalDate') >> Optional.of(TypeUse.nonNull(localDateType))
        1 * ctx.typeNamed('java.time.LocalDateTime') >> Optional.of(TypeUse.nonNull(localDateTimeType))
        1 * localDateTimeType.kind
        1 * localDateType.kind
        1 * ctx.typeNamed('java.sql.Date') >> Optional.empty()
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
        1 * ctx.isType(TypeUse.nonNull(instantType), 'java.time.LocalDateTime') >> false
        1 * ctx.isType(TypeUse.nonNull(instantType), 'java.time.LocalDate') >> false
        1 * ctx.isType(TypeUse.nonNull(instantType), 'java.time.LocalTime') >> false
        0 * _

        expect:
        specs.empty
    }

    def 'demanding LocalTime reads a java.sql.Time by its own method'() {
        TypeMirror localTimeType = Mock()
        TypeMirror sqlTimeType = Mock()

        when:
        def specs = Steps.of(localTemporalConversion.conversions(Goals.forTarget(localTimeType), ctx))
        def rendered = specs[0].codegen.render(singleInput(CodeBlock.of('t'))).toString()

        then:
        1 * ctx.isType(TypeUse.nonNull(localTimeType), 'java.time.LocalDateTime') >> false
        1 * ctx.isType(TypeUse.nonNull(localTimeType), 'java.time.LocalDate') >> false
        1 * ctx.isType(TypeUse.nonNull(localTimeType), 'java.time.LocalTime') >> true
        1 * ctx.typeNamed('java.sql.Time') >> Optional.of(TypeUse.nonNull(sqlTimeType))
        1 * ctx.typeNamed('java.time.LocalTime') >> Optional.of(TypeUse.nonNull(localTimeType))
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

    def 'no step exists without the type of the source'() {
        when:
        def step = Steps.unwrap(localTemporalConversion.methodStep('java.sql.Date', 'java.time.LocalDate', 'toLocalDate', ctx))

        then:
        1 * ctx.typeNamed('java.sql.Date') >> Optional.empty()
        0 * _

        expect:
        step.empty
    }

    def 'no step exists without the type of the target'() {
        when:
        def step = Steps.unwrap(localTemporalConversion.methodStep('java.sql.Date', 'java.time.LocalDate', 'toLocalDate', ctx))

        then:
        1 * ctx.typeNamed('java.sql.Date') >> Optional.of(TypeUse.nonNull(localDateType))
        1 * ctx.typeNamed('java.time.LocalDate') >> Optional.empty()
        0 * _

        expect:
        step.empty
    }

    private static CodeContext singleInput(final CodeBlock value) {
        [value: { -> value }] as CodeContext
    }
}
