package io.github.joke.percolate.builtins.temporal

import io.github.joke.percolate.spi.conversion.ConversionStep
import io.github.joke.percolate.builtins.test.Steps
import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.builtins.Labels
import io.github.joke.percolate.builtins.test.Goals
import io.github.joke.percolate.spi.conversion.Rule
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

    static CodeContext singleInput(final CodeBlock value) {
        [value: { -> value }] as CodeContext
    }

    def 'demanding Instant offers a toInstant() step from every absolute spoke'() {
        when:
        def specs = Steps.of(absoluteTemporalConversion.conversions(Goals.forTarget(instantType), ctx))
        def rendered = specs.find { it.premises[0].type.type.is(dateType) }.codegen.render(singleInput(CodeBlock.of('d')))
                .toString()

        then:
        1 * ctx.isType(TypeUse.nonNull(instantType), 'java.time.Instant') >> true
        3 * ctx.typeNamed('java.time.Instant') >> Optional.of(TypeUse.nonNull(instantType))
        1 * ctx.typeNamed('java.util.Date') >> Optional.of(TypeUse.nonNull(dateType))
        1 * ctx.typeNamed('java.time.OffsetDateTime') >> Optional.of(TypeUse.nonNull(offsetDateTimeType))
        1 * ctx.typeNamed('java.time.ZonedDateTime') >> Optional.of(TypeUse.nonNull(zonedDateTimeType))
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
        1 * ctx.isType(TypeUse.nonNull(dateType), 'java.time.Instant') >> false
        1 * ctx.isType(TypeUse.nonNull(dateType), 'java.util.Date') >> true
        1 * ctx.typeNamed('java.time.Instant') >> Optional.of(TypeUse.nonNull(instantType))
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
        1 * ctx.isType(TypeUse.nonNull(timestampType), 'java.time.Instant') >> false
        1 * ctx.isType(TypeUse.nonNull(timestampType), 'java.util.Date') >> false
        1 * ctx.isType(TypeUse.nonNull(timestampType), 'java.sql.Timestamp') >> true
        1 * ctx.typeNamed('java.time.Instant') >> Optional.of(TypeUse.nonNull(instantType))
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
        1 * ctx.isType(TypeUse.nonNull(offsetDateTimeType), 'java.time.Instant') >> false
        1 * ctx.isType(TypeUse.nonNull(offsetDateTimeType), 'java.util.Date') >> false
        1 * ctx.isType(TypeUse.nonNull(offsetDateTimeType), 'java.sql.Timestamp') >> false
        1 * ctx.isType(TypeUse.nonNull(offsetDateTimeType), 'java.time.OffsetDateTime') >> true
        1 * ctx.typeNamed('java.time.Instant') >> Optional.of(TypeUse.nonNull(instantType))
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
        1 * ctx.isType(TypeUse.nonNull(zonedDateTimeType), 'java.time.Instant') >> false
        1 * ctx.isType(TypeUse.nonNull(zonedDateTimeType), 'java.util.Date') >> false
        1 * ctx.isType(TypeUse.nonNull(zonedDateTimeType), 'java.sql.Timestamp') >> false
        1 * ctx.isType(TypeUse.nonNull(zonedDateTimeType), 'java.time.OffsetDateTime') >> false
        1 * ctx.isType(TypeUse.nonNull(zonedDateTimeType), 'java.time.ZonedDateTime') >> true
        1 * ctx.typeNamed('java.time.Instant') >> Optional.of(TypeUse.nonNull(instantType))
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
        1 * ctx.isType(TypeUse.nonNull(localTimeType), 'java.time.Instant') >> false
        1 * ctx.isType(TypeUse.nonNull(localTimeType), 'java.util.Date') >> false
        1 * ctx.isType(TypeUse.nonNull(localTimeType), 'java.sql.Timestamp') >> false
        1 * ctx.isType(TypeUse.nonNull(localTimeType), 'java.time.OffsetDateTime') >> false
        1 * ctx.isType(TypeUse.nonNull(localTimeType), 'java.time.ZonedDateTime') >> false
        0 * _

        expect:
        specs.empty
    }

    def 'a source without an instant is offered no step to the Instant'() {
        TypeMirror sqlDateType = Mock()
        def goal = Goals.demanding(TypeUse.nonNull(instantType), TypeUse.nonNull(sqlDateType))

        when:
        def without = absoluteTemporalConversion.isWithoutInstant(goal, TypeUse.nonNull(instantType), ctx)

        then:
        1 * ctx.isAssignableToNamed(TypeUse.nonNull(sqlDateType), 'java.sql.Date') >> false
        1 * ctx.isAssignableToNamed(TypeUse.nonNull(sqlDateType), 'java.sql.Time') >> true
        1 * ctx.isType(TypeUse.nonNull(instantType), 'java.time.Instant') >> true
        0 * _

        expect:
        without
    }

    def 'a source with an instant is offered the step'() {
        def goal = Goals.demanding(TypeUse.nonNull(instantType), TypeUse.nonNull(dateType))

        when:
        def without = absoluteTemporalConversion.isWithoutInstant(goal, TypeUse.nonNull(instantType), ctx)

        then:
        1 * ctx.isAssignableToNamed(TypeUse.nonNull(dateType), 'java.sql.Date') >> false
        1 * ctx.isAssignableToNamed(TypeUse.nonNull(dateType), 'java.sql.Time') >> false
        0 * _

        expect:
        !without
    }

    def 'an SQL source has no effect on a target that is not the Instant'() {
        TypeMirror sqlDateType = Mock()
        def goal = Goals.demanding(TypeUse.nonNull(dateType), TypeUse.nonNull(sqlDateType))

        when:
        def without = absoluteTemporalConversion.isWithoutInstant(goal, TypeUse.nonNull(dateType), ctx)

        then:
        1 * ctx.isAssignableToNamed(TypeUse.nonNull(sqlDateType), 'java.sql.Date') >> true
        1 * ctx.isType(TypeUse.nonNull(dateType), 'java.time.Instant') >> false
        0 * _

        expect:
        !without
    }

    def 'toInstantByMethod returns empty when the spoke type is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def step = Steps.unwrap(absoluteTemporalConversion.toInstantByMethod('java.util.Date', freshCtx))

        then:
        1 * freshCtx.typeNamed('java.util.Date') >> Optional.empty()
        0 * _

        expect:
        step.empty
    }

    def 'toInstantByMethod returns empty when Instant itself is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def step = Steps.unwrap(absoluteTemporalConversion.toInstantByMethod('java.util.Date', freshCtx))

        then:
        1 * freshCtx.typeNamed('java.util.Date') >> Optional.of(TypeUse.nonNull(dateType))
        1 * freshCtx.typeNamed('java.time.Instant') >> Optional.empty()
        0 * _

        expect:
        step.empty
    }

    def 'toInstantSteps skips a spoke that fails to resolve, keeping the rest'() {
        ResolveCtx freshCtx = Mock()

        when:
        def steps = Steps.of(absoluteTemporalConversion.toInstantSteps(freshCtx))

        then:
        1 * freshCtx.typeNamed('java.util.Date') >> Optional.empty()
        1 * freshCtx.typeNamed('java.time.OffsetDateTime') >> Optional.of(TypeUse.nonNull(offsetDateTimeType))
        1 * freshCtx.typeNamed('java.time.ZonedDateTime') >> Optional.of(TypeUse.nonNull(zonedDateTimeType))
        2 * freshCtx.typeNamed('java.time.Instant') >> Optional.of(TypeUse.nonNull(instantType))
        1 * offsetDateTimeType.kind
        1 * zonedDateTimeType.kind
        2 * instantType.kind
        0 * _

        expect:
        steps.size() == 2
    }

    def 'isMethodSpoke is true only for Date/Timestamp'() {
        when:
        def dateSpoke = absoluteTemporalConversion.isMethodSpoke(TypeUse.nonNull(dateType), ctx)
        def offsetSpoke = absoluteTemporalConversion.isMethodSpoke(TypeUse.nonNull(offsetDateTimeType), ctx)

        then:
        1 * ctx.isType(TypeUse.nonNull(dateType), 'java.util.Date') >> true
        1 * ctx.isType(TypeUse.nonNull(offsetDateTimeType), 'java.util.Date') >> false
        1 * ctx.isType(TypeUse.nonNull(offsetDateTimeType), 'java.sql.Timestamp') >> false
        0 * _

        expect:
        dateSpoke
        !offsetSpoke
    }

    def 'fixedOffsetMethodName maps OffsetDateTime to atOffset, ZonedDateTime to atZone, else empty'() {
        when:
        def offsetMethod = absoluteTemporalConversion.fixedOffsetMethodName(TypeUse.nonNull(offsetDateTimeType), ctx)
        def zonedMethod = absoluteTemporalConversion.fixedOffsetMethodName(TypeUse.nonNull(zonedDateTimeType), ctx)
        def dateMethod = absoluteTemporalConversion.fixedOffsetMethodName(TypeUse.nonNull(dateType), ctx)

        then:
        1 * ctx.isType(TypeUse.nonNull(offsetDateTimeType), 'java.time.OffsetDateTime') >> true
        1 * ctx.isType(TypeUse.nonNull(zonedDateTimeType), 'java.time.OffsetDateTime') >> false
        1 * ctx.isType(TypeUse.nonNull(zonedDateTimeType), 'java.time.ZonedDateTime') >> true
        1 * ctx.isType(TypeUse.nonNull(dateType), 'java.time.OffsetDateTime') >> false
        1 * ctx.isType(TypeUse.nonNull(dateType), 'java.time.ZonedDateTime') >> false
        0 * _

        expect:
        offsetMethod == Optional.of('atOffset')
        zonedMethod == Optional.of('atZone')
        dateMethod.empty
    }

    def 'fromInstantByFactory returns empty when Instant is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def step = Steps.unwrap(absoluteTemporalConversion.fromInstantByFactory(TypeUse.nonNull(dateType), freshCtx))

        then:
        1 * freshCtx.typeNamed('java.time.Instant') >> Optional.empty()
        0 * _

        expect:
        step.empty
    }

    def 'fromInstantAtFixedOffset returns empty when Instant is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def step = Steps.unwrap(absoluteTemporalConversion.fromInstantAtFixedOffset(TypeUse.nonNull(offsetDateTimeType), freshCtx, 'atOffset'))

        then:
        1 * freshCtx.typeNamed('java.time.Instant') >> Optional.empty()
        0 * _

        expect:
        step.empty
    }

    def 'fromInstantStep dispatches a method-spoke target to the factory form, sourced from Instant'() {
        when:
        def step = Steps.unwrap(absoluteTemporalConversion.fromInstantStep(TypeUse.nonNull(dateType), ctx))

        then:
        1 * ctx.isType(TypeUse.nonNull(dateType), 'java.util.Date') >> true
        1 * ctx.typeNamed('java.time.Instant') >> Optional.of(TypeUse.nonNull(instantType))
        1 * instantType.kind
        1 * dateType.kind
        0 * _

        expect:
        step.get().premises[0].type.type.is(instantType)
    }

    def 'fromInstantStep dispatches a non-spoke, non-fixed-offset target to empty'() {
        TypeMirror stringType = Mock()

        when:
        def step = Steps.unwrap(absoluteTemporalConversion.fromInstantStep(TypeUse.nonNull(stringType), ctx))

        then:
        1 * ctx.isType(TypeUse.nonNull(stringType), 'java.util.Date') >> false
        1 * ctx.isType(TypeUse.nonNull(stringType), 'java.sql.Timestamp') >> false
        1 * ctx.isType(TypeUse.nonNull(stringType), 'java.time.OffsetDateTime') >> false
        1 * ctx.isType(TypeUse.nonNull(stringType), 'java.time.ZonedDateTime') >> false
        0 * _

        expect:
        step.empty
    }

    def 'conversions dispatches an Instant target to the three toInstantSteps'() {
        when:
        def steps = Steps.of(absoluteTemporalConversion.steps(TypeUse.nonNull(instantType), ctx))

        then:
        1 * ctx.isType(TypeUse.nonNull(instantType), 'java.time.Instant') >> true
        1 * ctx.typeNamed('java.util.Date') >> Optional.of(TypeUse.nonNull(dateType))
        1 * ctx.typeNamed('java.time.OffsetDateTime') >> Optional.of(TypeUse.nonNull(offsetDateTimeType))
        1 * ctx.typeNamed('java.time.ZonedDateTime') >> Optional.of(TypeUse.nonNull(zonedDateTimeType))
        3 * ctx.typeNamed('java.time.Instant') >> Optional.of(TypeUse.nonNull(instantType))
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
        def steps = Steps.of(absoluteTemporalConversion.steps(TypeUse.nonNull(dateType), ctx))

        then:
        1 * ctx.isType(TypeUse.nonNull(dateType), 'java.time.Instant') >> false
        1 * ctx.isType(TypeUse.nonNull(dateType), 'java.util.Date') >> true
        1 * ctx.typeNamed('java.time.Instant') >> Optional.of(TypeUse.nonNull(instantType))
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
        ConversionStep step = ConversionStep.from(TypeUse.nonNull(dateType), 'x', Mock(Codegen))

        when:
        def rules = Steps.of(strategy.conversions(goal, ctx))

        then:
        1 * strategy.steps(TypeUse.nonNull(instantType), ctx) >> Stream.of(step)
        1 * strategy.isWithoutInstant(goal, TypeUse.nonNull(instantType), ctx) >> true
        1 * strategy._
        0 * _

        expect:
        rules.empty
    }
}
