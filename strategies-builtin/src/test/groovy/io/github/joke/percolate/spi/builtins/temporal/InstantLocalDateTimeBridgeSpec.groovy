package io.github.joke.percolate.spi.builtins.temporal

import io.github.joke.percolate.spi.builtins.test.Steps
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.TypeUse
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
 * {@link InstantLocalDateTimeBridge} unit-tested mock-only: the single zone-consuming hop between the two temporal
 * hubs, driven from {@code Goal}/{@code ResolveCtx} only (myopic — no graph access). {@code MappingZoneSpec}
 * covers the precedence of the zones.
 */
@Tag('unit')
class InstantLocalDateTimeBridgeSpec extends Specification {

    ResolveCtx ctx = Mock()
    InstantLocalDateTimeBridge instantLocalDateTimeBridge = new InstantLocalDateTimeBridge()

    TypeMirror instantType = Mock()
    TypeMirror localDateTimeType = Mock()

    TypeElement instantElement = Mock()
    TypeElement localDateTimeElement = Mock()

    def 'a present @Map(zone) wins, is frozen, and is stamped consumed'() {
        when:
        def specs = Steps.of(instantLocalDateTimeBridge.conversions(Goals.withZone(localDateTimeType, 'Europe/Berlin'), ctx))
                
        def rendered = specs[0].codegen.render(singleInput(CodeBlock.of('i'))).toString()

        then:
        1 * ctx.isType(localDateTimeType, 'java.time.LocalDateTime') >> true
        1 * ctx.typeElementNamed('java.time.Instant') >> instantElement
        1 * ctx.typeElementNamed('java.time.LocalDateTime') >> localDateTimeElement
        1 * instantElement.asType() >> instantType
        1 * localDateTimeElement.asType() >> localDateTimeType
        1 * instantType.kind
        1 * localDateTimeType.kind
        0 * _

        expect:
        specs.size() == 1
        specs[0].premises[0].type.type.is(instantType)
        specs[0].consumed*.key == ['zone']
        specs[0].kind == Rule.Kind.CONVERT
        specs[0].weight == Weights.STEP
        specs[0].label == "${instantType}${Labels.ARROW}${localDateTimeType}"
        rendered == 'i.atZone(java.time.ZoneId.of("Europe/Berlin")).toLocalDateTime()'
    }

    def 'absent directive zone falls back to the configured processor option, frozen, not stamped'() {
        when:
        def specs = Steps.of(instantLocalDateTimeBridge.conversions(Goals.forTarget(localDateTimeType, Nullability.NULLABLE), ctx))
        def rendered = specs[0].codegen.render(singleInput(CodeBlock.of('i'))).toString()

        then:
        1 * ctx.isType(localDateTimeType, 'java.time.LocalDateTime') >> true
        1 * ctx.typeElementNamed('java.time.Instant') >> instantElement
        1 * ctx.typeElementNamed('java.time.LocalDateTime') >> localDateTimeElement
        1 * instantElement.asType() >> instantType
        1 * localDateTimeElement.asType() >> localDateTimeType
        1 * instantType.kind
        1 * localDateTimeType.kind
        1 * ctx.option('percolate.time.zone') >> Optional.of('UTC')
        0 * _

        expect:
        specs.size() == 1
        specs[0].consumed.empty
        rendered == 'i.atZone(java.time.ZoneId.of("UTC")).toLocalDateTime()'
    }

    def 'absent directive zone and absent processor option defers to generated systemDefault()'() {
        when:
        def specs = Steps.of(instantLocalDateTimeBridge.conversions(Goals.forTarget(localDateTimeType), ctx))
        def rendered = specs[0].codegen.render(singleInput(CodeBlock.of('i'))).toString()

        then:
        1 * ctx.isType(localDateTimeType, 'java.time.LocalDateTime') >> true
        1 * ctx.typeElementNamed('java.time.Instant') >> instantElement
        1 * ctx.typeElementNamed('java.time.LocalDateTime') >> localDateTimeElement
        1 * instantElement.asType() >> instantType
        1 * localDateTimeElement.asType() >> localDateTimeType
        1 * instantType.kind
        1 * localDateTimeType.kind
        1 * ctx.option('percolate.time.zone') >> Optional.empty()
        0 * _

        expect:
        specs.size() == 1
        specs[0].consumed.empty
        rendered == 'i.atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()'
    }

    def 'demanding Instant from LocalDateTime crosses the bridge the other way'() {
        when:
        def specs = Steps.of(instantLocalDateTimeBridge.conversions(Goals.forTarget(instantType), ctx))
        def rendered = specs[0].codegen.render(singleInput(CodeBlock.of('dt'))).toString()

        then:
        1 * ctx.isType(instantType, 'java.time.LocalDateTime') >> false
        1 * ctx.isType(instantType, 'java.time.Instant') >> true
        1 * ctx.typeElementNamed('java.time.Instant') >> instantElement
        1 * ctx.typeElementNamed('java.time.LocalDateTime') >> localDateTimeElement
        1 * instantElement.asType() >> instantType
        1 * localDateTimeElement.asType() >> localDateTimeType
        1 * localDateTimeType.kind
        1 * instantType.kind
        1 * ctx.option('percolate.time.zone') >> Optional.empty()
        0 * _

        expect:
        specs.size() == 1
        specs[0].premises[0].type.type.is(localDateTimeType)
        specs[0].weight == Weights.STEP
        specs[0].label == "${localDateTimeType}${Labels.ARROW}${instantType}"
        specs[0].consumed.empty
        rendered == 'dt.atZone(java.time.ZoneId.systemDefault()).toInstant()'
    }

    // The reverse crossing reads the same @Map(zone) member, freezes it, and stamps it consumed.
    def 'a present @Map(zone) also drives, and is consumed by, the LocalDateTime to Instant crossing'() {
        when:
        def specs = Steps.of(instantLocalDateTimeBridge.conversions(Goals.withZone(instantType, 'Europe/Berlin'), ctx))
        def rendered = specs[0].codegen.render(singleInput(CodeBlock.of('dt'))).toString()

        then:
        1 * ctx.isType(instantType, 'java.time.LocalDateTime') >> false
        1 * ctx.isType(instantType, 'java.time.Instant') >> true
        1 * ctx.typeElementNamed('java.time.Instant') >> instantElement
        1 * ctx.typeElementNamed('java.time.LocalDateTime') >> localDateTimeElement
        1 * instantElement.asType() >> instantType
        1 * localDateTimeElement.asType() >> localDateTimeType
        1 * localDateTimeType.kind
        1 * instantType.kind
        0 * _

        expect:
        specs.size() == 1
        specs[0].consumed*.key == ['zone']
        rendered == 'dt.atZone(java.time.ZoneId.of("Europe/Berlin")).toInstant()'
    }

    def 'a non-bridging target is not matched'() {
        TypeMirror stringType = Mock()

        when:
        def specs = Steps.of(instantLocalDateTimeBridge.conversions(Goals.forTarget(stringType), ctx))

        then:
        1 * ctx.isType(stringType, 'java.time.LocalDateTime') >> false
        1 * ctx.isType(stringType, 'java.time.Instant') >> false
        0 * _

        expect:
        specs.empty
    }

    def 'toLocalDateTimeSpec returns empty when Instant is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def spec = instantLocalDateTimeBridge.toLocalDateTimeSpec(Goals.forTarget(localDateTimeType), TypeUse.nonNull(localDateTimeType), freshCtx)

        then:
        1 * freshCtx.typeElementNamed('java.time.Instant')
        1 * freshCtx.typeElementNamed('java.time.LocalDateTime') >> localDateTimeElement
        0 * _

        expect:
        spec.empty
    }

    def 'toLocalDateTimeSpec returns empty when LocalDateTime is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def spec = instantLocalDateTimeBridge.toLocalDateTimeSpec(Goals.forTarget(localDateTimeType), TypeUse.nonNull(localDateTimeType), freshCtx)

        then:
        1 * freshCtx.typeElementNamed('java.time.Instant') >> instantElement
        1 * freshCtx.typeElementNamed('java.time.LocalDateTime')
        0 * _

        expect:
        spec.empty
    }

    def 'toInstantSpec returns empty when Instant is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def spec = instantLocalDateTimeBridge.toInstantSpec(Goals.forTarget(instantType), TypeUse.nonNull(instantType), freshCtx)

        then:
        1 * freshCtx.typeElementNamed('java.time.Instant')
        1 * freshCtx.typeElementNamed('java.time.LocalDateTime') >> localDateTimeElement
        0 * _

        expect:
        spec.empty
    }

    def 'toInstantSpec returns empty when LocalDateTime is not resolvable'() {
        ResolveCtx freshCtx = Mock()

        when:
        def spec = instantLocalDateTimeBridge.toInstantSpec(Goals.forTarget(instantType), TypeUse.nonNull(instantType), freshCtx)

        then:
        1 * freshCtx.typeElementNamed('java.time.Instant') >> instantElement
        1 * freshCtx.typeElementNamed('java.time.LocalDateTime')
        0 * _

        expect:
        spec.empty
    }

    private static IncomingValues singleInput(final CodeBlock value) {
        [single: { -> value }] as IncomingValues
    }
}
