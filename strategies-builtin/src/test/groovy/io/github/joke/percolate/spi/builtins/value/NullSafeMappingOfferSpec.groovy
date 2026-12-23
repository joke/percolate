package io.github.joke.percolate.spi.builtins.value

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
                Demands.withSource(target, Nullability.NULLABLE, source, Nullability.NULLABLE), ctx)*.spec

        then:
        0 * _

        expect:
        specs.size() == 1
        verifyAll(specs[0]) {
            label == 'nullSafe'
            weight == Weights.CONTAINER
            !partial
            outputType.is(this.target)
            outputNullness == Nullability.NULLABLE
            ports == [Port.byTypeOrDecline('source', this.source, Nullability.NULLABLE)]
            childScope.get().ownerBinding
            childScope.get().elementIn.is(this.source)
            childScope.get().elementOut.is(this.target)
        }
        render(specs[0]) == 'java.util.Optional.ofNullable(s).map(x -> f(x)).orElse(null)'
    }

    def 'an Optional source is mapped in the Optional, and weighs more if no conversion is necessary: #same'() {
        TypeMirror element = Mock()

        when:
        def specs = mapping.expand(
                Demands.withSource(target, Nullability.NULLABLE, source, Nullability.NON_NULL), ctx)*.spec

        then:
        1 * ctx.isOptional(source) >> true
        1 * ctx.typeArgument(source, 0) >> element
        1 * ctx.isSameType(element, target) >> same
        0 * _

        expect:
        specs.size() == 1
        verifyAll(specs[0]) {
            weight == expected
            !partial
            outputNullness == Nullability.NULLABLE
            ports == [Port.byTypeOrDecline('source', this.source, Nullability.NON_NULL)]
            childScope.get().ownerBinding
            childScope.get().elementIn.is(element)
        }
        render(specs[0]) == 's.map(x -> f(x)).orElse(null)'

        where:
        same  | expected
        false | Weights.CONTAINER + Weights.TIE_BREAK
        true  | Weights.CONTAINER + 3 * Weights.TIE_BREAK
    }

    def 'a #targetNullness target gets no offer, because null is not the value for an absent source'() {
        when:
        def offers = mapping.expand(
                Demands.withSource(target, targetNullness, source, Nullability.NULLABLE), ctx).toList()

        then:
        0 * _

        expect:
        offers.empty

        where:
        targetNullness << [Nullability.NON_NULL, Nullability.UNKNOWN]
    }

    def 'a source that is always present gets no offer'() {
        when:
        def offers = mapping.expand(
                Demands.withSource(target, Nullability.NULLABLE, source, Nullability.UNKNOWN), ctx).toList()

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
