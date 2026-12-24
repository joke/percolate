package io.github.joke.percolate.spi.builtins.value

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.OperationSpec
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Demands
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/**
 * What {@link NullSafeMapping} offers for a demand, unit-tested over the {@link ResolveCtx} seam. The generated code is
 * covered by {@link NullSafeMappingSpec}.
 */
@Tag('unit')
class NullSafeMappingOfferSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror target = Mock()
    TypeMirror source = Mock()
    NullSafeMapping mapping = new NullSafeMapping()

    def 'a nullable source is mapped only if it is present'() {
        when:
        def specs = mapping.expand(
                Demands.demanding(TypeUse.nullable(target), TypeUse.nullable(source)), ctx)*.spec

        then:
        0 * _

        expect:
        specs.size() == 1
        verifyAll(specs[0]) {
            label == 'nullSafe'
            weight == Weights.CONTAINER
            !partial
            output == TypeUse.nullable(this.target)
            ports == [Port.byTypeOrDecline('source', TypeUse.nullable(this.source))]
            childScope.get().ownerBinding
            childScope.get().elementIn.type.is(this.source)
            childScope.get().elementOut.type.is(this.target)
        }
        render(specs[0]) == 'java.util.Optional.ofNullable(s).map(x -> f(x)).orElse(null)'
    }

    def 'an Optional source is mapped in the Optional, and weighs more if no conversion is necessary: #same'() {
        TypeMirror element = Mock()

        when:
        def specs = mapping.expand(
                Demands.demanding(TypeUse.nullable(target), TypeUse.nonNull(source, TypeUse.nonNull(element))), ctx)*.spec

        then:
        1 * ctx.isOptional(source) >> true
        1 * ctx.isSameType(element, target) >> same
        0 * _

        expect:
        specs.size() == 1
        verifyAll(specs[0]) {
            weight == expected
            !partial
            output.nullness == Nullability.NULLABLE
            ports == [Port.byTypeOrDecline('source', TypeUse.nonNull(this.source, TypeUse.nonNull(element)))]
            childScope.get().ownerBinding
            childScope.get().elementIn.type.is(element)
        }
        render(specs[0]) == 's.map(x -> f(x)).orElse(null)'

        where:
        same  | expected
        false | Weights.CONTAINER + Weights.TIE_BREAK
        true  | Weights.CONTAINER + 3 * Weights.TIE_BREAK
    }

    def 'a non-null target gets no offer, because null is not the value for an absent source'() {
        when:
        def offers = mapping.expand(
                Demands.demanding(TypeUse.nonNull(target), TypeUse.nullable(source)), ctx).toList()

        then:
        0 * _

        expect:
        offers.empty
    }

    def 'a source that is always present gets no offer'() {
        when:
        def offers = mapping.expand(
                Demands.demanding(TypeUse.nullable(target), TypeUse.nonNull(source)), ctx).toList()

        then:
        1 * ctx.isOptional(source) >> false
        0 * _

        expect:
        offers.empty
    }

    def 'a target without a source gets no offer'() {
        when:
        def offers = mapping.expand(Demands.forTarget(target, Nullability.NULLABLE), ctx).toList()

        then:
        0 * _

        expect:
        offers.empty
    }

    private static String render(final OperationSpec spec) {
        CodeBlock.of('$L\n', spec.codegen.weave(CodeBlock.of('s'), 'x', CodeBlock.of('f(x)'))).toString().trim()
    }
}
