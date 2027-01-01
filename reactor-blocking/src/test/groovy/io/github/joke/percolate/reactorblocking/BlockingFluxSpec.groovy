package io.github.joke.percolate.reactorblocking

import io.github.joke.percolate.spi.type.Modifiability
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.container.ContainerView
import io.github.joke.percolate.spi.conversion.Goal
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.container.Presence
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.conversion.Rule
import io.github.joke.percolate.spi.container.Sequence
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.code.Body
import io.github.joke.percolate.reactorblocking.test.Rendering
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
        Codegen close = Mock()
        Codegen closed = Mock()
        def view = new ContainerView(sequence, targetType)
        def nullableTarget = TypeUse.nullable(list, TypeUse.nonNull(other))

        when:
        def rules = strategy.rules(goal, ctx).toList()

        then:
        1 * goal.target() >> nullableTarget
        1 * goal.source() >> Optional.of(sourceType)
        1 * ctx.viewOf(sourceType) >> Optional.of(fluxView)
        1 * ctx.isType({ it.type.is(flux) }, FLUX) >> true
        1 * ctx.containerOf(targetType) >> Optional.of(view)
        1 * ctx.isType({ it.type.is(list) }, FLUX) >> false
        1 * sequence.close(STREAM, targetType, ctx) >> Optional.of(close)
        1 * close.after { it instanceof Codegen } >> closed
        1 * ctx.isType({ it.type.is(list) }, 'java.util.List') >> true
        0 * _

        expect:
        verifyAll((Rule) rules.first()) {
            kind == Rule.Kind.EACH
            label == 'block'
            weight == Weights.STEP
            premises == [Premise.source(sourceType), Premise.each(TypeUse.nonNull(item), TypeUse.nonNull(other))]
        }
    }

    def 'the rule closes the sequence of the target after the elements are mapped'() {
        def view = new ContainerView(sequence, TypeUse.nonNull(flux, TypeUse.nonNull(other)))
        Codegen close = Mock()
        Codegen closed = Mock()

        when:
        def rule = strategy.ruleFor(fluxView, view, close, ctx)

        then:
        1 * ctx.isType({ it.type.is(flux) }, 'java.util.List') >> false
        1 * close.after { it instanceof Codegen } >> closed
        0 * _

        expect:
        rule.codegen.is(closed)
    }

    def 'a #name target gets no rule'() {
        def view = new ContainerView(kind == 'sequence' ? sequence : Mock(Presence), targetType)

        when:
        def rules = strategy.rules(goal, ctx).toList()

        then:
        1 * goal.target() >> targetType
        1 * goal.source() >> Optional.of(sourceType)
        1 * ctx.viewOf(sourceType) >> Optional.of(fluxView)
        1 * ctx.isType({ it.type.is(flux) }, FLUX) >> true
        1 * ctx.containerOf(targetType) >> Optional.of(view)
        asked * ctx.isType({ it.type.is(list) }, FLUX) >> false
        asked * sequence.close(STREAM, targetType, ctx) >> Optional.empty()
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
        1 * ctx.isType({ it.type.is(flux) }, FLUX) >> false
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
        1 * ctx.isType({ it.type.is(flux) }, FLUX) >> true
        1 * ctx.containerOf(targetType) >> Optional.of(view)
        1 * ctx.isType({ it.type.is(list) }, FLUX) >> true
        0 * _

        expect:
        rules.empty
    }

    def 'the sequence of the target is closed from a stream'() {
        def view = new ContainerView(sequence, targetType)
        Codegen close = Mock()

        when:
        def result = strategy.close(view, ctx)

        then:
        1 * sequence.close(STREAM, targetType, ctx) >> Optional.of(close)
        0 * _

        expect:
        result == Optional.of(close)
    }

    def 'a list that is marked as unmodifiable is made by its sequence'() {
        def marked = targetType.withModifiability(Modifiability.UNMODIFIABLE)
        def view = new ContainerView(sequence, marked)
        Codegen close = Mock()
        Codegen closed = Mock()

        when:
        def rule = strategy.ruleFor(fluxView, view, close, ctx)

        then:
        1 * ctx.isType({ it.type.is(list) }, 'java.util.List') >> true
        1 * close.after { it instanceof Codegen } >> closed
        0 * _

        expect:
        rule.codegen.is(closed)
    }

    def 'the elements are those of the stream, mapped if the mapping changes them: #name'() {
        expect:
        Rendering.text(strategy.mappedStream(), Rendering.of('f', Rendering.body(body, same))) == expected

        where:
        name                 | same  | body      | expected
        'the items'          | true  | 'item'    | 'f.toStream()'
        'a mapped element'   | false | 'item'    | 'f.toStream().map(item -> item)'
        'a changed element'  | true  | 'g(item)' | 'f.toStream().map(item -> g(item))'
    }

    def 'a list of the elements as they are needs no stream'() {
        CodeContext context = Mock()
        Body body = Mock()

        when:
        def code = strategy.blockedList(Mock(Codegen)).render(context)

        then:
        1 * context.value() >> CodeBlock.of('f')
        1 * context.body() >> body
        1 * body.identity >> true
        0 * _

        expect:
        CodeBlock.of('$L\n', code).toString() == 'f.collectList().block()\n'
    }

    def 'a list of changed elements is closed from the stream'() {
        CodeContext context = Mock()
        Body body = Mock()
        Codegen otherwise = Mock()

        when:
        def code = strategy.blockedList(otherwise).render(context)

        then:
        1 * context.value() >> CodeBlock.of('f')
        1 * context.body() >> body
        1 * body.identity >> false
        1 * otherwise.render(context) >> CodeBlock.of('closed')
        0 * _

        expect:
        code == CodeBlock.of('closed')
    }
    def 'the rule of a list that can change collects the elements as they are'() {
        def view = new ContainerView(sequence, targetType)
        Codegen close = Mock()
        Codegen closed = Mock()

        when:
        def rule = strategy.ruleFor(fluxView, view, close, ctx)

        then:
        1 * ctx.isType({ it.type.is(list) }, 'java.util.List') >> true
        1 * close.after { it instanceof Codegen } >> closed
        0 * _

        expect:
        Rendering.text(rule.codegen, Rendering.of('f', Rendering.body('item', true))) == 'f.collectList().block()'
    }

}
