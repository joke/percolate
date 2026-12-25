package io.github.joke.percolate.reactor

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.reactor.test.Goals
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Weights
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/** {@link FluxSingle}: a Flux gives a Mono. */
@Tag('unit')
class FluxSingleSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeElement element = Mock()
    TypeMirror wanted = Mock(name: 'wanted')
    TypeMirror inner = Mock(name: 'inner')
    TypeMirror item = Mock(name: 'item')
    TypeMirror declared = Mock(name: 'declared')

    def 'a matching goal gives the rule single'() {
        IncomingValues inputs = Mock()
        def goal = Goals.demanding(TypeUse.nonNull(wanted, TypeUse.nonNull(inner)))

        when:
        def rules = new FluxSingle().rules(goal, ctx).toList()
        def rendered = CodeBlock.of('$L\n', rules[0].codegen.render(inputs))

        then:
        1 * ctx.isType(wanted, Reactors.MONO) >> true
        1 * ctx.typeElementNamed(Reactors.FLUX) >> element
        1 * ctx.declaredType(element, inner) >> declared
        1 * inputs.single() >> CodeBlock.of('x')
        0 * _

        expect:
        rules.size() == 1
        rules[0].label == 'single'
        rules[0].weight == Weights.CONTAINER
        rules[0].partial == false
        rules[0].premises == [Premise.from(TypeUse.nonNull(declared, TypeUse.nonNull(inner)))]
        rendered.toString() == 'x.single()\n'
    }

    def 'a goal for a different target gets no rule'() {
        when:
        def rules = new FluxSingle().rules(Goals.demanding(TypeUse.nonNull(wanted, TypeUse.nonNull(inner))), ctx).toList()

        then:
        1 * ctx.isType(wanted, Reactors.MONO) >> false
        0 * _

        expect:
        rules.empty
    }

    def 'without FLUX on the classpath there is no rule'() {
        when:
        def rules = new FluxSingle().rules(Goals.demanding(TypeUse.nonNull(wanted, TypeUse.nonNull(inner))), ctx).toList()

        then:
        1 * ctx.isType(wanted, Reactors.MONO) >> true
        1 * ctx.typeElementNamed(Reactors.FLUX) >> null
        0 * _

        expect:
        rules.empty
    }
}
