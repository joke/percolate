package io.github.joke.percolate.reactor

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.OperationSpec
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.reactor.test.Demands
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/**
 * {@link JustOrEmpty} unit-tested mock-only over the {@link ResolveCtx} type-query seam: every seam question is
 * verified with its exact argument and stubbed on a mocked {@code ResolveCtx}, and every {@link TypeMirror}/
 * {@link TypeElement} is an opaque, never-interrogated token compared only by identity. No javac. Strict interaction
 * counts (each ending {@code 0 * _}) pin the guard chain precisely.
 */
@Tag('unit')
class JustOrEmptySpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror to = Mock()
    TypeMirror elementType = Mock()
    TypeElement optionalElement = Mock()
    TypeMirror optionalOfElement = Mock()

    def 'declines a target that is neither a Mono nor a Flux'() {
        when:
        def offers = new JustOrEmpty().expand(Demands.demanding(TypeUse.nonNull(to), TypeUse.nullable(elementType), 'x'), ctx).toList()

        then:
        1 * ctx.isType(to, Reactors.MONO) >> false
        1 * ctx.isType(to, Reactors.FLUX) >> false
        0 * _

        expect:
        offers.empty
    }

    def 'a Mono can come from an Optional and from a nullable value'() {
        JustOrEmpty strategy = Spy()
        def demand = Demands.demanding(TypeUse.nonNull(to))
        def optional = spec('a')
        def nullable = spec('b')

        when:
        def specs = strategy.expand(demand, ctx)*.spec

        then:
        1 * ctx.isType(to, Reactors.MONO) >> true
        1 * strategy.fromOptional(demand, ctx) >> Stream.of(optional)
        1 * strategy.fromNullable(demand, '$T.justOrEmpty($L)', ctx) >> Stream.of(nullable)
        1 * strategy._
        0 * _

        expect:
        specs == [optional, nullable]
    }

    def 'a Flux can come only from a nullable value'() {
        JustOrEmpty strategy = Spy()
        def demand = Demands.demanding(TypeUse.nonNull(to))
        def nullable = spec('b')

        when:
        def specs = strategy.expand(demand, ctx)*.spec

        then:
        1 * ctx.isType(to, Reactors.MONO) >> false
        1 * ctx.isType(to, Reactors.FLUX) >> true
        1 * strategy.fromNullable(demand, '$T.justOrEmpty($L)$Z.flux()', ctx) >> Stream.of(nullable)
        1 * strategy._
        0 * _

        expect:
        specs == [nullable]
    }

    def 'an Optional is no offer for a Mono that is an intermediate value'() {
        when:
        def specs = new JustOrEmpty().fromOptional(
                Demands.demanding(TypeUse.nonNull(to), TypeUse.nullable(optionalOfElement)), ctx).toList()

        then:
        0 * _

        expect:
        specs.empty
    }

    def 'an Optional is no offer for a source that is always present'() {
        when:
        def specs = new JustOrEmpty().fromOptional(
                Demands.demanding(TypeUse.nonNull(to), TypeUse.nonNull(elementType), 'x'), ctx).toList()

        then:
        1 * ctx.isOptional(elementType) >> false
        0 * _

        expect:
        specs.empty
    }

    def 'declines when java.util.Optional is not on the compile classpath'() {
        when:
        def specs = new JustOrEmpty().fromOptional(
                Demands.demanding(TypeUse.nonNull(to, TypeUse.nonNull(elementType)), TypeUse.nullable(optionalOfElement), 'x'), ctx).toList()

        then:
        1 * ctx.typeElementNamed('java.util.Optional') >> null
        0 * _

        expect:
        specs.empty
    }

    def 'bridges a concrete Optional<T> into a declared Mono<T>'() {
        when:
        def specs = new JustOrEmpty().fromOptional(
                Demands.demanding(TypeUse.nullable(to, TypeUse.nonNull(elementType)), TypeUse.nonNull(optionalOfElement), 'x'), ctx).toList()

        then:
        1 * ctx.isOptional(optionalOfElement) >> true
        1 * ctx.typeElementNamed('java.util.Optional') >> optionalElement
        1 * ctx.declaredType(optionalElement, elementType) >> optionalOfElement
        0 * _

        expect:
        specs.size() == 1
        verifyAll(specs[0]) {
            label == 'justOrEmpty'
            weight == Weights.CONTAINER
            childScope.empty
            ports == [new Port('optional', TypeUse.nonNull(optionalOfElement, TypeUse.nonNull(elementType)))]
            output == TypeUse.nonNull(to, TypeUse.nonNull(elementType))
        }
        rendered(specs[0]) == 'reactor.core.publisher.Mono.justOrEmpty(source)\n'
    }

    def 'bridges a nullable value with the format of the target'() {
        when:
        def specs = new JustOrEmpty().fromNullable(
                Demands.demanding(TypeUse.nullable(to, TypeUse.nonNull(elementType)), TypeUse.nullable(elementType)), '$T.justOrEmpty($L)$Z.flux()', ctx).toList()

        then:
        1 * ctx.isOptional(elementType) >> false
        2 * ctx.isSameType(elementType, elementType) >> true
        0 * _

        expect:
        specs.size() == 1
        verifyAll(specs[0]) {
            label == 'justOrEmpty'
            weight == Weights.CONTAINER + Weights.TIE_BREAK
            childScope.empty
            ports == [new Port('value', TypeUse.nullable(elementType))]
            output == TypeUse.nonNull(to, TypeUse.nonNull(elementType))
        }
        rendered(specs[0]) == 'reactor.core.publisher.Mono.justOrEmpty(source).flux()\n'
    }

    def 'a value of a subtype weighs one step more: #weights'() {
        TypeMirror sourceType = Mock()

        when:
        def specs = new JustOrEmpty().fromNullable(
                Demands.demanding(TypeUse.nonNull(to, TypeUse.nonNull(elementType)), TypeUse.nullable(sourceType)), 'x', ctx).toList()

        then:
        1 * ctx.isOptional(elementType) >> false
        questions * ctx.isSameType(sourceType, elementType) >> false
        questions * ctx.fits(TypeUse.nonNull(sourceType), TypeUse.nonNull(elementType)) >> true
        questions * ctx.isArray(sourceType) >> array
        (0..2) * ctx.isIterable(sourceType) >> false
        (0..2) * ctx.isOptional(sourceType) >> false
        (0..2) * ctx.isStream(sourceType) >> false
        (0..2) * ctx.isAssignableToNamed(sourceType, 'java.util.Map') >> false
        0 * _

        expect:
        specs*.weight == weights

        where:
        array | questions | weights
        false | 2         | [Weights.CONTAINER + Weights.TIE_BREAK + Weights.STEP]
        true  | 1         | []
    }

    def 'a source that is not nullable is no offer for the form with a value'() {
        when:
        def specs = new JustOrEmpty()
                .fromNullable(Demands.demanding(TypeUse.nonNull(to), TypeUse.nonNull(elementType)), 'x', ctx)
                .toList()

        then:
        0 * _

        expect:
        specs.empty
    }

    def 'a nullable element is no offer for the form with a value, because it would disappear'() {
        when:
        def specs = new JustOrEmpty()
                .fromNullable(Demands.demanding(TypeUse.nonNull(to), TypeUse.nullable(elementType), 'x', true), 'x', ctx)
                .toList()

        then:
        0 * _

        expect:
        specs.empty
    }

    def 'an Optional element is no offer for the form with a value, because Java selects the other overload'() {
        when:
        def specs = new JustOrEmpty().fromNullable(
                Demands.demanding(TypeUse.nonNull(to, TypeUse.nonNull(elementType)), TypeUse.nullable(elementType)), 'x', ctx).toList()

        then:
        1 * ctx.isOptional(elementType) >> true
        0 * _

        expect:
        specs.empty
    }

    private static String rendered(final OperationSpec spec) {
        def inputs = [single: { -> CodeBlock.of('source') }] as IncomingValues
        CodeBlock.of('$L\n', (spec.codegen as OperationCodegen).render(inputs)).toString()
    }

    private OperationSpec spec(final String label) {
        OperationSpec.of(label, Mock(OperationCodegen), 1, [], TypeUse.nonNull(to))
    }
}
