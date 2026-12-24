package io.github.joke.percolate.spi.builtins.temporal

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.Labels
import io.github.joke.percolate.spi.builtins.test.Demands
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror
import javax.lang.model.type.TypeVisitor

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
        def specs = absoluteTemporalConversion.expand(Demands.forTarget(instantType), ctx)*.spec
        def rendered = specs.find { it.ports[0].use.type.is(dateType) }.codegen.render(singleInput(CodeBlock.of('d')))
                .toString()

        then:
        1 * ctx.isType(instantType, 'java.time.Instant') >> true
        4 * ctx.typeElementNamed('java.time.Instant') >> instantElement
        1 * ctx.typeElementNamed('java.util.Date') >> dateElement
        1 * ctx.typeElementNamed('java.sql.Timestamp') >> timestampElement
        1 * ctx.typeElementNamed('java.time.OffsetDateTime') >> offsetDateTimeElement
        1 * ctx.typeElementNamed('java.time.ZonedDateTime') >> zonedDateTimeElement
        1 * dateElement.asType() >> dateType
        1 * timestampElement.asType() >> timestampType
        1 * offsetDateTimeElement.asType() >> offsetDateTimeType
        1 * zonedDateTimeElement.asType() >> zonedDateTimeType
        4 * instantElement.asType() >> instantType
        1 * dateType.kind
        1 * timestampType.kind
        1 * offsetDateTimeType.kind
        1 * zonedDateTimeType.kind
        4 * instantType.kind
        0 * _

        expect:
        specs.size() == 4
        specs.every { it.ports.size() == 1 && it.output.type.is(instantType) && it.weight == Weights.STEP }
        specs*.ports*.get(0)*.use*.type as Set == [dateType, timestampType, offsetDateTimeType, zonedDateTimeType] as Set
        rendered == 'd.toInstant()'
        specs.find { it.ports[0].use.type.is(dateType) }.label == "${dateType}${Labels.ARROW}${instantType}"
    }

    def 'demanding Date offers a Date.from(Instant) step, no zone'() {
        when:
        def specs = absoluteTemporalConversion.expand(Demands.forTarget(dateType), ctx)*.spec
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
        specs[0].ports.size() == 1
        specs[0].ports[0].use.type.is(instantType)
        specs[0].output.type.is(dateType)
        specs[0].weight == Weights.STEP
        specs[0].consumed.empty
        specs[0].label == "${instantType}${Labels.ARROW}${dateType}"
        rendered == 'java.util.Date.from(i)'
    }

    def 'demanding Timestamp offers a Timestamp.from(Instant) step'() {
        when:
        def specs = absoluteTemporalConversion.expand(Demands.forTarget(timestampType), ctx)*.spec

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
        specs[0].ports[0].use.type.is(instantType)
        specs[0].output.type.is(timestampType)
        specs[0].label == "${instantType}${Labels.ARROW}${timestampType}"
    }

    def 'demanding OffsetDateTime offers an atOffset(ZoneOffset.UTC) step — fixed, no configured zone read'() {
        when:
        def specs = absoluteTemporalConversion.expand(Demands.forTarget(offsetDateTimeType), ctx)*.spec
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
        specs[0].ports[0].use.type.is(instantType)
        specs[0].output.type.is(offsetDateTimeType)
        specs[0].weight == Weights.STEP
        specs[0].label == "${instantType}${Labels.ARROW}${offsetDateTimeType}"
        rendered == 'i.atOffset(java.time.ZoneOffset.UTC)'

        and: 'a spoke conversion is directive-blind and stamps no option'
        specs[0].consumed.empty
    }

    def 'demanding ZonedDateTime offers an atZone(ZoneOffset.UTC) step — fixed, no configured zone read'() {
        when:
        def specs = absoluteTemporalConversion.expand(Demands.forTarget(zonedDateTimeType), ctx)*.spec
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
        specs[0].ports[0].use.type.is(instantType)
        specs[0].output.type.is(zonedDateTimeType)
        specs[0].weight == Weights.STEP
        specs[0].label == "${instantType}${Labels.ARROW}${zonedDateTimeType}"
        rendered == 'i.atZone(java.time.ZoneOffset.UTC)'
    }

    def 'a partial temporal type (e.g. LocalTime) is not matched at all'() {
        TypeMirror localTimeType = Mock()

        when:
        def specs = absoluteTemporalConversion.expand(Demands.forTarget(localTimeType), ctx).toList()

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

    def 'toInstantByMethod returns empty when the spoke type is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def step = absoluteTemporalConversion.toInstantByMethod('java.util.Date', freshCtx)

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
        def step = absoluteTemporalConversion.toInstantByMethod('java.util.Date', freshCtx)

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
        def steps = absoluteTemporalConversion.toInstantSteps(freshCtx).toList()

        then:
        1 * freshCtx.typeElementNamed('java.util.Date')
        1 * freshCtx.typeElementNamed('java.sql.Timestamp') >> timestampElement
        1 * freshCtx.typeElementNamed('java.time.OffsetDateTime') >> offsetDateTimeElement
        1 * freshCtx.typeElementNamed('java.time.ZonedDateTime') >> zonedDateTimeElement
        4 * freshCtx.typeElementNamed('java.time.Instant') >> instantElement
        1 * timestampElement.asType() >> timestampType
        1 * offsetDateTimeElement.asType() >> offsetDateTimeType
        1 * zonedDateTimeElement.asType() >> zonedDateTimeType
        3 * instantElement.asType() >> instantType
        1 * timestampType.kind
        1 * offsetDateTimeType.kind
        1 * zonedDateTimeType.kind
        3 * instantType.kind
        0 * _

        expect:
        steps.size() == 3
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
        def step = absoluteTemporalConversion.fromInstantByFactory(dateType, freshCtx)

        then:
        1 * freshCtx.typeElementNamed('java.time.Instant')
        0 * _

        expect:
        step.empty
    }

    def 'fromInstantAtFixedOffset returns empty when Instant is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def step = absoluteTemporalConversion.fromInstantAtFixedOffset(offsetDateTimeType, freshCtx, 'atOffset')

        then:
        1 * freshCtx.typeElementNamed('java.time.Instant')
        0 * _

        expect:
        step.empty
    }

    def 'fromInstantStep dispatches a method-spoke target to the factory form, sourced from Instant'() {
        when:
        def step = absoluteTemporalConversion.fromInstantStep(dateType, ctx)

        then:
        1 * ctx.isType(dateType, 'java.util.Date') >> true
        1 * ctx.typeElementNamed('java.time.Instant') >> instantElement
        1 * instantElement.asType() >> instantType
        1 * instantType.kind
        1 * dateType.kind
        0 * _

        expect:
        step.get().inputType.is(instantType)
    }

    def 'fromInstantStep dispatches a non-spoke, non-fixed-offset target to empty'() {
        TypeMirror stringType = Mock()

        when:
        def step = absoluteTemporalConversion.fromInstantStep(stringType, ctx)

        then:
        1 * ctx.isType(stringType, 'java.util.Date') >> false
        1 * ctx.isType(stringType, 'java.sql.Timestamp') >> false
        1 * ctx.isType(stringType, 'java.time.OffsetDateTime') >> false
        1 * ctx.isType(stringType, 'java.time.ZonedDateTime') >> false
        0 * _

        expect:
        step.empty
    }

    def 'conversions dispatches an Instant target to the four toInstantSteps'() {
        when:
        def steps = absoluteTemporalConversion.conversions(instantType, ctx).toList()

        then:
        1 * ctx.isType(instantType, 'java.time.Instant') >> true
        1 * ctx.typeElementNamed('java.util.Date') >> dateElement
        1 * ctx.typeElementNamed('java.sql.Timestamp') >> timestampElement
        1 * ctx.typeElementNamed('java.time.OffsetDateTime') >> offsetDateTimeElement
        1 * ctx.typeElementNamed('java.time.ZonedDateTime') >> zonedDateTimeElement
        4 * ctx.typeElementNamed('java.time.Instant') >> instantElement
        1 * dateElement.asType() >> dateType
        1 * timestampElement.asType() >> timestampType
        1 * offsetDateTimeElement.asType() >> offsetDateTimeType
        1 * zonedDateTimeElement.asType() >> zonedDateTimeType
        4 * instantElement.asType() >> instantType
        1 * dateType.kind
        1 * timestampType.kind
        1 * offsetDateTimeType.kind
        1 * zonedDateTimeType.kind
        4 * instantType.kind
        0 * _

        expect:
        steps.size() == 4
    }

    def 'conversions dispatches a non-Instant target through fromInstantStep'() {
        when:
        def steps = absoluteTemporalConversion.conversions(dateType, ctx).toList()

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
}
