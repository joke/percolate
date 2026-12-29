package io.github.joke.percolate.spi.builtins.temporal

import io.github.joke.percolate.spi.ConversionStep
import io.github.joke.percolate.spi.builtins.test.Steps
import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.Labels
import io.github.joke.percolate.spi.builtins.test.Goals
import io.github.joke.percolate.spi.Rule
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror
import javax.lang.model.type.TypeVisitor
import java.util.stream.Stream

/**
 * {@link AbsoluteTemporalConversion} unit-tested mock-only over the {@link ResolveCtx} type-query seam: the four
 * absolute-family spoke↔{@code Instant} hops are driven entirely by stubbed seam questions over opaque
 * {@link TypeMirror} tokens. No javac.
 */
@Tag('unit')
class AbsoluteTemporalConversionSpec extends Specification {

    ResolveCtx ctx = Mock()
    AbsoluteTemporalConversion absoluteTemporalConversion = new AbsoluteTemporalConversion()

    TypeMirror instantType = Mock()
    TypeMirror dateType = Mock()
    TypeMirror timestampType = Mock()
    TypeMirror offsetDateTimeType = Mock()
    TypeMirror zonedDateTimeType = Mock()

    TypeElement instantElement = Mock()
    TypeElement dateElement = Mock()
    TypeElement timestampElement = Mock()
    TypeElement offsetDateTimeElement = Mock()
    TypeElement zonedDateTimeElement = Mock()

    static IncomingValues singleInput(final CodeBlock value) {
        [single: { -> value }] as IncomingValues
    }

    def 'demanding Instant offers a toInstant() step from every absolute spoke'() {
        when:
        def specs = Steps.of(absoluteTemporalConversion.conversions(Goals.forTarget(instantType), ctx))
        def rendered = specs.find { it.premises[0].type.type.is(dateType) }.codegen.render(singleInput(CodeBlock.of('d')))
                .toString()

        then:
        1 * ctx.isType(instantType, 'java.time.Instant') >> true
        3 * ctx.typeElementNamed('java.time.Instant') >> instantElement
        1 * ctx.typeElementNamed('java.util.Date') >> dateElement
        1 * ctx.typeElementNamed('java.time.OffsetDateTime') >> offsetDateTimeElement
        1 * ctx.typeElementNamed('java.time.ZonedDateTime') >> zonedDateTimeElement
        1 * dateElement.asType() >> dateType
        1 * offsetDateTimeElement.asType() >> offsetDateTimeType
        1 * zonedDateTimeElement.asType() >> zonedDateTimeType
        3 * instantElement.asType() >> instantType
        1 * dateType.kind
        1 * offsetDateTimeType.kind
        1 * zonedDateTimeType.kind
        3 * instantType.kind
        0 * _

        expect:
        specs.size() == 3
        specs.every { it.kind == Rule.Kind.CONVERT }
        specs.every { it.premises.size() == 1 && it.weight == Weights.STEP }
        specs*.premises*.get(0)*.type*.type as Set == [dateType, offsetDateTimeType, zonedDateTimeType] as Set
        rendered == 'd.toInstant()'
        specs.find { it.premises[0].type.type.is(dateType) }.label == "${dateType}${Labels.ARROW}${instantType}"
    }

    def 'demanding Date offers a Date.from(Instant) step, no zone'() {
        when:
        def specs = Steps.of(absoluteTemporalConversion.conversions(Goals.forTarget(dateType), ctx))
        def rendered = specs[0].codegen.render(singleInput(CodeBlock.of('i'))).toString()

        then:
        1 * ctx.isType(dateType, 'java.time.Instant') >> false
        1 * ctx.isType(dateType, 'java.util.Date') >> true
        1 * ctx.typeElementNamed('java.time.Instant') >> instantElement
        1 * instantElement.asType() >> instantType
        // JavaPoet resolves the $T target through the mirror's own visitor.
        1 * dateType.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('java.util', 'Date')
        1 * instantType.kind
        1 * dateType.kind
        0 * _

        expect:
        specs.size() == 1
        specs[0].premises.size() == 1
        specs[0].premises[0].type.type.is(instantType)
        specs[0].weight == Weights.STEP
        specs[0].consumed.empty
        specs[0].label == "${instantType}${Labels.ARROW}${dateType}"
        rendered == 'java.util.Date.from(i)'
    }

    def 'demanding Timestamp offers a Timestamp.from(Instant) step'() {
        when:
        def specs = Steps.of(absoluteTemporalConversion.conversions(Goals.forTarget(timestampType), ctx))

        then:
        1 * ctx.isType(timestampType, 'java.time.Instant') >> false
        1 * ctx.isType(timestampType, 'java.util.Date') >> false
        1 * ctx.isType(timestampType, 'java.sql.Timestamp') >> true
        1 * ctx.typeElementNamed('java.time.Instant') >> instantElement
        1 * instantElement.asType() >> instantType
        1 * instantType.kind
        1 * timestampType.kind
        0 * _

        expect:
        specs.size() == 1
        specs[0].premises[0].type.type.is(instantType)
        specs[0].label == "${instantType}${Labels.ARROW}${timestampType}"
    }

    def 'demanding OffsetDateTime offers an atOffset(ZoneOffset.UTC) step — fixed, no configured zone read'() {
        when:
        def specs = Steps.of(absoluteTemporalConversion.conversions(Goals.forTarget(offsetDateTimeType), ctx))
        def rendered = specs[0].codegen.render(singleInput(CodeBlock.of('i'))).toString()

        then:
        1 * ctx.isType(offsetDateTimeType, 'java.time.Instant') >> false
        1 * ctx.isType(offsetDateTimeType, 'java.util.Date') >> false
        1 * ctx.isType(offsetDateTimeType, 'java.sql.Timestamp') >> false
        1 * ctx.isType(offsetDateTimeType, 'java.time.OffsetDateTime') >> true
        1 * ctx.typeElementNamed('java.time.Instant') >> instantElement
        1 * instantElement.asType() >> instantType
        1 * instantType.kind
        1 * offsetDateTimeType.kind
        0 * _

        expect:
        specs.size() == 1
        specs[0].premises[0].type.type.is(instantType)
        specs[0].weight == Weights.STEP
        specs[0].label == "${instantType}${Labels.ARROW}${offsetDateTimeType}"
        rendered == 'i.atOffset(java.time.ZoneOffset.UTC)'

        and: 'a spoke conversion is directive-blind and stamps no option'
        specs[0].consumed.empty
    }

    def 'demanding ZonedDateTime offers an atZone(ZoneOffset.UTC) step — fixed, no configured zone read'() {
        when:
        def specs = Steps.of(absoluteTemporalConversion.conversions(Goals.forTarget(zonedDateTimeType), ctx))
        def rendered = specs[0].codegen.render(singleInput(CodeBlock.of('i'))).toString()

        then:
        1 * ctx.isType(zonedDateTimeType, 'java.time.Instant') >> false
        1 * ctx.isType(zonedDateTimeType, 'java.util.Date') >> false
        1 * ctx.isType(zonedDateTimeType, 'java.sql.Timestamp') >> false
        1 * ctx.isType(zonedDateTimeType, 'java.time.OffsetDateTime') >> false
        1 * ctx.isType(zonedDateTimeType, 'java.time.ZonedDateTime') >> true
        1 * ctx.typeElementNamed('java.time.Instant') >> instantElement
        1 * instantElement.asType() >> instantType
        1 * instantType.kind
        1 * zonedDateTimeType.kind
        0 * _

        expect:
        specs.size() == 1
        specs[0].premises[0].type.type.is(instantType)
        specs[0].weight == Weights.STEP
        specs[0].label == "${instantType}${Labels.ARROW}${zonedDateTimeType}"
        rendered == 'i.atZone(java.time.ZoneOffset.UTC)'
    }

    def 'a partial temporal type (e.g. LocalTime) is not matched at all'() {
        TypeMirror localTimeType = Mock()

        when:
        def specs = Steps.of(absoluteTemporalConversion.conversions(Goals.forTarget(localTimeType), ctx))

        then:
        1 * ctx.isType(localTimeType, 'java.time.Instant') >> false
        1 * ctx.isType(localTimeType, 'java.util.Date') >> false
        1 * ctx.isType(localTimeType, 'java.sql.Timestamp') >> false
        1 * ctx.isType(localTimeType, 'java.time.OffsetDateTime') >> false
        1 * ctx.isType(localTimeType, 'java.time.ZonedDateTime') >> false
        0 * _

        expect:
        specs.empty
    }

    def 'a source without an instant is offered no step to the Instant'() {
        TypeMirror sqlDateType = Mock()
        def goal = Goals.demanding(TypeUse.nonNull(instantType), TypeUse.nonNull(sqlDateType))

        when:
        def without = absoluteTemporalConversion.isWithoutInstant(goal, instantType, ctx)

        then:
        1 * ctx.isAssignableToNamed(sqlDateType, 'java.sql.Date') >> false
        1 * ctx.isAssignableToNamed(sqlDateType, 'java.sql.Time') >> true
        1 * ctx.isType(instantType, 'java.time.Instant') >> true
        0 * _

        expect:
        without
    }

    def 'a source with an instant is offered the step'() {
        def goal = Goals.demanding(TypeUse.nonNull(instantType), TypeUse.nonNull(dateType))

        when:
        def without = absoluteTemporalConversion.isWithoutInstant(goal, instantType, ctx)

        then:
        1 * ctx.isAssignableToNamed(dateType, 'java.sql.Date') >> false
        1 * ctx.isAssignableToNamed(dateType, 'java.sql.Time') >> false
        0 * _

        expect:
        !without
    }

    def 'an SQL source has no effect on a target that is not the Instant'() {
        TypeMirror sqlDateType = Mock()
        def goal = Goals.demanding(TypeUse.nonNull(dateType), TypeUse.nonNull(sqlDateType))

        when:
        def without = absoluteTemporalConversion.isWithoutInstant(goal, dateType, ctx)

        then:
        1 * ctx.isAssignableToNamed(sqlDateType, 'java.sql.Date') >> true
        1 * ctx.isType(dateType, 'java.time.Instant') >> false
        0 * _

        expect:
        !without
    }

    def 'toInstantByMethod returns empty when the spoke type is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def step = Steps.unwrap(absoluteTemporalConversion.toInstantByMethod('java.util.Date', freshCtx))

        then:
        1 * freshCtx.typeElementNamed('java.util.Date')
        1 * freshCtx.typeElementNamed('java.time.Instant')
        0 * _

        expect:
        step.empty
    }

    def 'toInstantByMethod returns empty when Instant itself is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def step = Steps.unwrap(absoluteTemporalConversion.toInstantByMethod('java.util.Date', freshCtx))

        then:
        1 * freshCtx.typeElementNamed('java.util.Date') >> dateElement
        1 * freshCtx.typeElementNamed('java.time.Instant')
        0 * _

        expect:
        step.empty
    }

    def 'toInstantSteps skips a spoke that fails to resolve, keeping the rest'() {
        ResolveCtx freshCtx = Mock()

        when:
        def steps = Steps.of(absoluteTemporalConversion.toInstantSteps(freshCtx))

        then:
        1 * freshCtx.typeElementNamed('java.util.Date')
        1 * freshCtx.typeElementNamed('java.time.OffsetDateTime') >> offsetDateTimeElement
        1 * freshCtx.typeElementNamed('java.time.ZonedDateTime') >> zonedDateTimeElement
        3 * freshCtx.typeElementNamed('java.time.Instant') >> instantElement
        1 * offsetDateTimeElement.asType() >> offsetDateTimeType
        1 * zonedDateTimeElement.asType() >> zonedDateTimeType
        2 * instantElement.asType() >> instantType
        1 * offsetDateTimeType.kind
        1 * zonedDateTimeType.kind
        2 * instantType.kind
        0 * _

        expect:
        steps.size() == 2
    }

    def 'isMethodSpoke is true only for Date/Timestamp'() {
        when:
        def dateSpoke = absoluteTemporalConversion.isMethodSpoke(dateType, ctx)
        def offsetSpoke = absoluteTemporalConversion.isMethodSpoke(offsetDateTimeType, ctx)

        then:
        1 * ctx.isType(dateType, 'java.util.Date') >> true
        1 * ctx.isType(offsetDateTimeType, 'java.util.Date') >> false
        1 * ctx.isType(offsetDateTimeType, 'java.sql.Timestamp') >> false
        0 * _

        expect:
        dateSpoke
        !offsetSpoke
    }

    def 'fixedOffsetMethodName maps OffsetDateTime to atOffset, ZonedDateTime to atZone, else empty'() {
        when:
        def offsetMethod = absoluteTemporalConversion.fixedOffsetMethodName(offsetDateTimeType, ctx)
        def zonedMethod = absoluteTemporalConversion.fixedOffsetMethodName(zonedDateTimeType, ctx)
        def dateMethod = absoluteTemporalConversion.fixedOffsetMethodName(dateType, ctx)

        then:
        1 * ctx.isType(offsetDateTimeType, 'java.time.OffsetDateTime') >> true
        1 * ctx.isType(zonedDateTimeType, 'java.time.OffsetDateTime') >> false
        1 * ctx.isType(zonedDateTimeType, 'java.time.ZonedDateTime') >> true
        1 * ctx.isType(dateType, 'java.time.OffsetDateTime') >> false
        1 * ctx.isType(dateType, 'java.time.ZonedDateTime') >> false
        0 * _

        expect:
        offsetMethod == Optional.of('atOffset')
        zonedMethod == Optional.of('atZone')
        dateMethod.empty
    }

    def 'fromInstantByFactory returns empty when Instant is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def step = Steps.unwrap(absoluteTemporalConversion.fromInstantByFactory(dateType, freshCtx))

        then:
        1 * freshCtx.typeElementNamed('java.time.Instant')
        0 * _

        expect:
        step.empty
    }

    def 'fromInstantAtFixedOffset returns empty when Instant is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def step = Steps.unwrap(absoluteTemporalConversion.fromInstantAtFixedOffset(offsetDateTimeType, freshCtx, 'atOffset'))

        then:
        1 * freshCtx.typeElementNamed('java.time.Instant')
        0 * _

        expect:
        step.empty
    }

    def 'fromInstantStep dispatches a method-spoke target to the factory form, sourced from Instant'() {
        when:
        def step = Steps.unwrap(absoluteTemporalConversion.fromInstantStep(dateType, ctx))

        then:
        1 * ctx.isType(dateType, 'java.util.Date') >> true
        1 * ctx.typeElementNamed('java.time.Instant') >> instantElement
        1 * instantElement.asType() >> instantType
        1 * instantType.kind
        1 * dateType.kind
        0 * _

        expect:
        step.get().premises[0].type.type.is(instantType)
    }

    def 'fromInstantStep dispatches a non-spoke, non-fixed-offset target to empty'() {
        TypeMirror stringType = Mock()

        when:
        def step = Steps.unwrap(absoluteTemporalConversion.fromInstantStep(stringType, ctx))

        then:
        1 * ctx.isType(stringType, 'java.util.Date') >> false
        1 * ctx.isType(stringType, 'java.sql.Timestamp') >> false
        1 * ctx.isType(stringType, 'java.time.OffsetDateTime') >> false
        1 * ctx.isType(stringType, 'java.time.ZonedDateTime') >> false
        0 * _

        expect:
        step.empty
    }

    def 'conversions dispatches an Instant target to the three toInstantSteps'() {
        when:
        def steps = Steps.of(absoluteTemporalConversion.steps(instantType, ctx))

        then:
        1 * ctx.isType(instantType, 'java.time.Instant') >> true
        1 * ctx.typeElementNamed('java.util.Date') >> dateElement
        1 * ctx.typeElementNamed('java.time.OffsetDateTime') >> offsetDateTimeElement
        1 * ctx.typeElementNamed('java.time.ZonedDateTime') >> zonedDateTimeElement
        3 * ctx.typeElementNamed('java.time.Instant') >> instantElement
        1 * dateElement.asType() >> dateType
        1 * offsetDateTimeElement.asType() >> offsetDateTimeType
        1 * zonedDateTimeElement.asType() >> zonedDateTimeType
        3 * instantElement.asType() >> instantType
        1 * dateType.kind
        1 * offsetDateTimeType.kind
        1 * zonedDateTimeType.kind
        3 * instantType.kind
        0 * _

        expect:
        steps.size() == 3
    }

    def 'conversions dispatches a non-Instant target through fromInstantStep'() {
        when:
        def steps = Steps.of(absoluteTemporalConversion.steps(dateType, ctx))

        then:
        1 * ctx.isType(dateType, 'java.time.Instant') >> false
        1 * ctx.isType(dateType, 'java.util.Date') >> true
        1 * ctx.typeElementNamed('java.time.Instant') >> instantElement
        1 * instantElement.asType() >> instantType
        1 * instantType.kind
        1 * dateType.kind
        0 * _

        expect:
        steps.size() == 1
    }

    def 'the rules leave out the step to the Instant for a source without one'() {
        TypeMirror sqlDateType = Mock()
        def goal = Goals.demanding(TypeUse.nonNull(instantType), TypeUse.nonNull(sqlDateType))
        AbsoluteTemporalConversion strategy = Spy()
        ConversionStep step = ConversionStep.from(dateType, 'x', Mock(OperationCodegen))

        when:
        def rules = Steps.of(strategy.conversions(goal, ctx))

        then:
        1 * strategy.steps(instantType, ctx) >> Stream.of(step)
        1 * strategy.isWithoutInstant(goal, instantType, ctx) >> true
        1 * strategy._
        0 * _

        expect:
        rules.empty
    }
}
