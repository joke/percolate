package io.github.joke.percolate.reactorblocking

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.reactorblocking.test.Goals
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/** {@link FluxSingleBlock}: a reactive value gives a single value, with a step that can fail. */
@Tag('unit')
class FluxSingleBlockSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeElement element = Mock()
    TypeMirror wanted = Mock(name: 'wanted')
    TypeMirror inner = Mock(name: 'inner')
    TypeMirror item = Mock(name: 'item')
    TypeMirror declared = Mock(name: 'declared')

    def 'a matching goal gives the rule single().block'() {
        IncomingValues inputs = Mock()
        def goal = Goals.demanding(TypeUse.nullable(wanted))

        when:
        def rules = new FluxSingleBlock().rules(goal, ctx).toList()
        def rendered = CodeBlock.of('$L\n', rules[0].codegen.render(inputs))

        then:
        1 * ctx.isDeclared(wanted) >> true
        1 * ctx.isType(wanted, Blockings.MONO) >> false
        1 * ctx.isType(wanted, Blockings.FLUX) >> false
        1 * ctx.typeElementNamed(Blockings.FLUX) >> element
        1 * ctx.declaredType(element, wanted) >> declared
        1 * inputs.single() >> CodeBlock.of('x')
        0 * _

        expect:
        rules.size() == 1
        rules[0].label == 'single().block'
        rules[0].weight == Blockings.WEIGHT
        rules[0].partial == true
        rules[0].premises == [Premise.source(TypeUse.nonNull(declared, TypeUse.nonNull(wanted)))]
        rendered.toString() == 'x.single().block()\n'
    }

    def 'a goal for a different target gets no rule'() {
        when:
        def rules = new FluxSingleBlock().rules(Goals.demanding(TypeUse.nullable(wanted)), ctx).toList()

        then:
        1 * ctx.isDeclared(wanted) >> false
        0 * _

        expect:
        rules.empty
    }

    def 'without FLUX on the classpath there is no rule'() {
        when:
        def rules = new FluxSingleBlock().rules(Goals.demanding(TypeUse.nullable(wanted)), ctx).toList()

        then:
        1 * ctx.isDeclared(wanted) >> true
        1 * ctx.isType(wanted, Blockings.MONO) >> false
        1 * ctx.isType(wanted, Blockings.FLUX) >> false
        1 * ctx.typeElementNamed(Blockings.FLUX) >> null
        0 * _

        expect:
        rules.empty
    }
}
