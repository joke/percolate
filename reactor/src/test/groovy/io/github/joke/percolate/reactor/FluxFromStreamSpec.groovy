package io.github.joke.percolate.reactor

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.reactor.test.Goals
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.Place
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Refusal
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Weights
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/** {@link FluxFromStream}: a Stream gives a Flux, which cannot contain null. */
@Tag('unit')
class FluxFromStreamSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeElement element = Mock()
    TypeMirror wanted = Mock(name: 'wanted')
    TypeMirror inner = Mock(name: 'inner')
    TypeMirror item = Mock(name: 'item')
    TypeMirror declared = Mock(name: 'declared')

    def 'a Stream gives a Flux'() {
        IncomingValues inputs = Mock()

        when:
        def rules = new FluxFromStream().rules(Goals.demanding(TypeUse.nonNull(wanted, TypeUse.nonNull(inner))), ctx)
                .toList()
        def rendered = CodeBlock.of('$L\n', rules[0].codegen.render(inputs))

        then:
        1 * ctx.isType(wanted, Reactors.FLUX) >> true
        1 * ctx.typeElementNamed('java.util.stream.Stream') >> element
        1 * ctx.declaredType(element, inner) >> declared
        1 * inputs.single() >> CodeBlock.of('x')
        0 * _

        expect:
        rules*.label == ['fromStream']
        rules*.weight == [Weights.CONTAINER]
        rules[0].premises == [Premise.from(TypeUse.nonNull(declared, TypeUse.nonNull(inner)))]
        rendered.toString() == 'reactor.core.publisher.Flux.fromStream(x)\n'
    }

    def 'a goal for a different target gets no answer'() {
        when:
        def answers = new FluxFromStream().rules(Goals.demanding(TypeUse.nonNull(wanted)), ctx).toList()

        then:
        1 * ctx.isType(wanted, Reactors.FLUX) >> false
        0 * _

        expect:
        answers.empty
    }

    def 'a Flux of elements that can be null is refused'() {
        Place place = Mock()

        when:
        def answers = new FluxFromStream().rules(
                Goals.demanding(TypeUse.nonNull(wanted, TypeUse.nullable(inner))), ctx).toList()
        def text = answers[0].text.apply(place)

        then:
        1 * ctx.isType(wanted, Reactors.FLUX) >> true
        1 * place.declared >> true
        1 * place.description() >> 'the return value'
        0 * _

        expect:
        answers[0] instanceof Refusal
        text == Optional.of('the elements of the return value can be null, but a Flux cannot contain null. Remove' +
                ' @Nullable from the element type, and use a conversion whose result is not @Nullable')
    }

    def 'an intermediate value gets no text'() {
        Place place = Mock()

        when:
        def text = new FluxFromStream().nullableElements(place)

        then:
        1 * place.declared >> false
        0 * _

        expect:
        text.empty
    }
}
