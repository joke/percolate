package io.github.joke.percolate.builtins.temporal

import io.github.joke.percolate.builtins.test.Steps
import io.github.joke.percolate.spi.type.Nullability
import io.github.joke.percolate.spi.type.TypeUse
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
        1 * ctx.isType(TypeUse.nonNull(localDateTimeType), 'java.time.LocalDateTime') >> true
        1 * ctx.typeNamed('java.time.Instant') >> Optional.of(TypeUse.nonNull(instantType))
        1 * ctx.typeNamed('java.time.LocalDateTime') >> Optional.of(TypeUse.nonNull(localDateTimeType))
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
        1 * ctx.isType(TypeUse.nullable(localDateTimeType), 'java.time.LocalDateTime') >> true
        1 * ctx.typeNamed('java.time.Instant') >> Optional.of(TypeUse.nonNull(instantType))
        1 * ctx.typeNamed('java.time.LocalDateTime') >> Optional.of(TypeUse.nonNull(localDateTimeType))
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
        1 * ctx.isType(TypeUse.nonNull(localDateTimeType), 'java.time.LocalDateTime') >> true
        1 * ctx.typeNamed('java.time.Instant') >> Optional.of(TypeUse.nonNull(instantType))
        1 * ctx.typeNamed('java.time.LocalDateTime') >> Optional.of(TypeUse.nonNull(localDateTimeType))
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
        1 * ctx.isType(TypeUse.nonNull(instantType), 'java.time.LocalDateTime') >> false
        1 * ctx.isType(TypeUse.nonNull(instantType), 'java.time.Instant') >> true
        1 * ctx.typeNamed('java.time.Instant') >> Optional.of(TypeUse.nonNull(instantType))
        1 * ctx.typeNamed('java.time.LocalDateTime') >> Optional.of(TypeUse.nonNull(localDateTimeType))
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
        1 * ctx.isType(TypeUse.nonNull(instantType), 'java.time.LocalDateTime') >> false
        1 * ctx.isType(TypeUse.nonNull(instantType), 'java.time.Instant') >> true
        1 * ctx.typeNamed('java.time.Instant') >> Optional.of(TypeUse.nonNull(instantType))
        1 * ctx.typeNamed('java.time.LocalDateTime') >> Optional.of(TypeUse.nonNull(localDateTimeType))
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
        1 * ctx.isType(TypeUse.nonNull(stringType), 'java.time.LocalDateTime') >> false
        1 * ctx.isType(TypeUse.nonNull(stringType), 'java.time.Instant') >> false
        0 * _

        expect:
        specs.empty
    }

    def 'no crossing exists without one of the two types: #missing'() {
        ResolveCtx freshCtx = Mock()

        when:
        def step = instantLocalDateTimeBridge.crossing(
                Goals.forTarget(instantType), 'a.Source', 'a.Target', 'toInstant', freshCtx)

        then:
        1 * freshCtx.typeNamed('a.Source') >> source
        asked * freshCtx.typeNamed('a.Target') >> Optional.empty()
        0 * _

        expect:
        step.empty

        where:
        missing      | source                                        | asked
        'the source' | Optional.empty()                              | 0
        'the target' | Optional.of(TypeUse.nonNull(Stub(TypeMirror))) | 1
    }

    private static CodeContext singleInput(final CodeBlock value) {
        [value: { -> value }] as CodeContext
    }
}
