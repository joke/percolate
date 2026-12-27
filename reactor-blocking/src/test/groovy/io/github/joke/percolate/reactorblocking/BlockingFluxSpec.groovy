package io.github.joke.percolate.reactorblocking

import io.github.joke.percolate.spi.Modifiability
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ContainerView
import io.github.joke.percolate.spi.Goal
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Presence
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Rule
import io.github.joke.percolate.spi.ScopeCodegen
import io.github.joke.percolate.spi.Sequence
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Weights
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/** {@link BlockingFlux}: a Flux gives a sequence that is no Flux. */
@Tag('unit')
class BlockingFluxSpec extends Specification {

    static final String FLUX = 'reactor.core.publisher.Flux'
    static final String STREAM = 'java.util.stream.Stream'

    ResolveCtx ctx = Mock()
    Goal goal = Mock()
    Sequence sequence = Mock()
    TypeMirror flux = Mock(name: 'flux')
    TypeMirror list = Mock(name: 'list')
    TypeMirror item = Mock(name: 'item')
    TypeMirror other = Mock(name: 'other')

    @Subject
    BlockingFlux strategy = new BlockingFlux()

    def sourceType = TypeUse.nonNull(flux, TypeUse.nonNull(item))
    def targetType = TypeUse.nonNull(list, TypeUse.nonNull(other))
    def fluxView = new ContainerView(Mock(Sequence), sourceType)

    def 'a Flux gives a sequence by a mapping of its elements'() {
        def view = new ContainerView(sequence, targetType)
        def nullableTarget = TypeUse.nullable(list, TypeUse.nonNull(other))

        when:
        def rules = strategy.rules(goal, ctx).toList()

        then:
        1 * goal.target() >> nullableTarget
        1 * goal.source() >> Optional.of(sourceType)
        1 * ctx.viewOf(sourceType) >> Optional.of(fluxView)
        1 * ctx.isType(flux, FLUX) >> true
        1 * ctx.containerOf(targetType) >> Optional.of(view)
        1 * ctx.isType(list, FLUX) >> false
        1 * sequence.close(STREAM, CodeBlock.of(''), targetType, ctx) >> Optional.of(CodeBlock.of('closed'))
        1 * ctx.isSameType(item, other) >> false
        1 * ctx.isList(list) >> true
        0 * _

        expect:
        verifyAll((Rule) rules.first()) {
            kind == Rule.Kind.EACH
            label == 'block'
            weight == Weights.STEP
            premises == [Premise.source(sourceType), Premise.each(TypeUse.nonNull(item), TypeUse.nonNull(other))]
        }
    }

    def 'the rule closes the sequence of the target'() {
        def view = new ContainerView(sequence, targetType)

        when:
        def rule = strategy.ruleFor(fluxView, view, ctx)
        def code = (rule.codegen as ScopeCodegen).weave(CodeBlock.of('f'), 'item', CodeBlock.of('g(item)'))

        then:
        1 * ctx.isSameType(item, other) >> false
        1 * ctx.isList(list) >> true
        1 * sequence.close(STREAM, { it instanceof CodeBlock }, targetType, ctx) >> Optional.of(CodeBlock.of('closed'))
        0 * _

        expect:
        code.toString() == 'closed'
    }

    def 'a #name target gets no rule'() {
        def view = new ContainerView(kind == 'sequence' ? sequence : Mock(Presence), targetType)

        when:
        def rules = strategy.rules(goal, ctx).toList()

        then:
        1 * goal.target() >> targetType
        1 * goal.source() >> Optional.of(sourceType)
        1 * ctx.viewOf(sourceType) >> Optional.of(fluxView)
        1 * ctx.isType(flux, FLUX) >> true
        1 * ctx.containerOf(targetType) >> Optional.of(view)
        asked * ctx.isType(list, FLUX) >> false
        asked * sequence.close(STREAM, CodeBlock.of(''), targetType, ctx) >> Optional.empty()
        0 * _

        expect:
        rules.empty

        where:
        name                             | kind       | asked
        'presence'                       | 'presence' | 0
        'sequence that cannot be closed' | 'sequence' | 1
    }

    def 'a source that is no Flux gets no rule'() {
        when:
        def rules = strategy.rules(goal, ctx).toList()

        then:
        1 * goal.target() >> targetType
        1 * goal.source() >> Optional.of(sourceType)
        1 * ctx.viewOf(sourceType) >> Optional.of(fluxView)
        1 * ctx.isType(flux, FLUX) >> false
        0 * _

        expect:
        rules.empty
    }

    def 'a Flux target gets no rule, because nothing needs to block'() {
        def view = new ContainerView(sequence, targetType)

        when:
        def rules = strategy.rules(goal, ctx).toList()

        then:
        1 * goal.target() >> targetType
        1 * goal.source() >> Optional.of(sourceType)
        1 * ctx.viewOf(sourceType) >> Optional.of(fluxView)
        1 * ctx.isType(flux, FLUX) >> true
        1 * ctx.containerOf(targetType) >> Optional.of(view)
        1 * ctx.isType(list, FLUX) >> true
        0 * _

        expect:
        rules.empty
    }

    def 'a sequence is made from a stream only if it can be closed: #closable'() {
        def view = new ContainerView(sequence, targetType)

        when:
        def result = strategy.isClosable(view, ctx)

        then:
        1 * sequence.close(STREAM, CodeBlock.of(''), targetType, ctx) >> closed
        0 * _

        expect:
        result == closable

        where:
        closed                          | closable
        Optional.of(CodeBlock.of('c')) | true
        Optional.empty()                | false
    }

    def 'a list that is marked as unmodifiable is made by its sequence'() {
        def marked = targetType.withModifiability(Modifiability.UNMODIFIABLE)

        when:
        def codegen = strategy.codegen(sequence, marked, true, ctx)
        def code = codegen.weave(CodeBlock.of('f'), 'item', CodeBlock.of('item'))

        then:
        1 * ctx.isList(list) >> true
        1 * sequence.close(STREAM, { CodeBlock.of('$L\n', it).toString() == 'f.toStream()\n' }, marked, ctx) >>
                Optional.of(CodeBlock.of('made'))
        0 * _

        expect:
        CodeBlock.of('$L\n', code).toString() == 'made\n'
    }

    def 'the code blocks on the elements: #name'() {
        when:
        def codegen = strategy.codegen(sequence, targetType, same, ctx)
        def code = codegen.weave(CodeBlock.of('f'), 'item', CodeBlock.of(body))

        then:
        1 * ctx.isList(list) >> isList
        closes * sequence.close(STREAM, _ as CodeBlock, targetType, ctx) >> { args -> Optional.of(args[1]) }
        0 * _

        expect:
        CodeBlock.of('$L\n', code).toString() == expected + '\n'

        where:
        name                  | same  | body      | isList | closes | expected
        'a list of the items' | true  | 'item'    | true   | 0      | 'f.collectList().block()'
        'another sequence'    | true  | 'item'    | false  | 1      | 'f.toStream()'
        'a mapped element'    | false | 'item'    | true   | 1      | 'f.toStream().map(item -> item)'
        'a changed element'   | true  | 'g(item)' | true   | 1      | 'f.toStream().map(item -> g(item))'
    }
}
