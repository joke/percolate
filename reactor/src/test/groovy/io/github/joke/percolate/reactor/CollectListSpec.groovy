package io.github.joke.percolate.reactor

import io.github.joke.percolate.spi.Modifiability
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.reactor.test.Goals
import io.github.joke.percolate.spi.ContainerView
import io.github.joke.percolate.spi.Place
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Presence
import io.github.joke.percolate.spi.Refusal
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

/** {@link CollectList}: a Flux gives a Mono of a sequence. */
@Tag('unit')
class CollectListSpec extends Specification {

    static final String FLUX = 'reactor.core.publisher.Flux'
    static final String MONO = 'reactor.core.publisher.Mono'
    static final String STREAM = 'java.util.stream.Stream'

    ResolveCtx ctx = Mock()
    Sequence sequence = Mock()
    TypeMirror mono = Mock(name: 'mono')
    TypeMirror flux = Mock(name: 'flux')
    TypeMirror list = Mock(name: 'list')
    TypeMirror item = Mock(name: 'item')
    TypeMirror other = Mock(name: 'other')

    @Subject
    CollectList strategy = new CollectList()

    def sourceType = TypeUse.nonNull(flux, TypeUse.nonNull(item))
    def targetList = TypeUse.nonNull(list, TypeUse.nonNull(other))
    def target = TypeUse.nonNull(mono, targetList)
    def fluxView = new ContainerView(new FluxContainer(), sourceType)

    def 'a Flux gives a Mono of a sequence by a mapping of its elements'() {
        def view = new ContainerView(sequence, targetList)

        when:
        def answers = strategy.rules(Goals.demanding(TypeUse.nullable(mono, targetList), sourceType), ctx).toList()

        then:
        1 * ctx.isType(mono, MONO) >> true
        1 * ctx.viewOf(sourceType) >> Optional.of(fluxView)
        1 * ctx.isType(flux, FLUX) >> true
        1 * ctx.containerOf(targetList) >> Optional.of(view)
        1 * sequence.close(STREAM, CodeBlock.of(''), targetList, ctx) >> Optional.of(CodeBlock.of('closed'))
        1 * ctx.isSameType(item, other) >> false
        1 * ctx.isList(list) >> true
        0 * _

        expect:
        verifyAll((Rule) answers.first()) {
            kind == Rule.Kind.EACH
            label == 'collectList'
            weight == Weights.STEP
            premises == [Premise.source(sourceType), Premise.each(TypeUse.nonNull(item), TypeUse.nonNull(other))]
        }
    }

    def 'a target that is no Mono gets no rule'() {
        when:
        def answers = strategy.rules(Goals.demanding(target, sourceType), ctx).toList()

        then:
        1 * ctx.isType(mono, MONO) >> false
        0 * _

        expect:
        answers.empty
    }

    def 'a Mono of a value that is no sequence gets no rule'() {
        def view = new ContainerView(Mock(Presence), targetList)

        when:
        def answers = strategy.rules(Goals.demanding(target, sourceType), ctx).toList()

        then:
        1 * ctx.isType(mono, MONO) >> true
        1 * ctx.viewOf(sourceType) >> Optional.of(fluxView)
        1 * ctx.isType(flux, FLUX) >> true
        1 * ctx.containerOf(targetList) >> Optional.of(view)
        0 * _

        expect:
        answers.empty
    }

    def 'a source that is no Flux gets no rule'() {
        when:
        def answers = strategy.rules(Goals.demanding(target, sourceType), ctx).toList()

        then:
        1 * ctx.isType(mono, MONO) >> true
        1 * ctx.viewOf(sourceType) >> Optional.of(fluxView)
        1 * ctx.isType(flux, FLUX) >> false
        0 * _

        expect:
        answers.empty
    }

    def 'a sequence that cannot be made from a stream gets no rule'() {
        def view = new ContainerView(sequence, targetList)

        when:
        def answer = strategy.answer(fluxView, view, ctx)

        then:
        1 * sequence.close(STREAM, CodeBlock.of(''), targetList, ctx) >> Optional.empty()
        0 * _

        expect:
        answer.empty
    }

    def 'an element that can be null is refused, because a Flux cannot contain null'() {
        def view = new ContainerView(sequence, TypeUse.nonNull(list, TypeUse.nullable(other)))

        when:
        def answer = strategy.answer(fluxView, view, ctx)

        then:
        1 * sequence.close(STREAM, CodeBlock.of(''), view.type, ctx) >> Optional.of(CodeBlock.of('closed'))
        0 * _

        expect:
        answer.get() instanceof Refusal
    }

    def 'the refusal speaks only for a declared place: #declared'() {
        Place place = Mock()

        when:
        def message = strategy.nullElements(place)

        then:
        1 * place.declared >> declared
        (declared ? 1 : 0) * place.description() >> 'the source'
        0 * _

        expect:
        message.present == declared
        !declared || message.get().startsWith('the elements of the source can be null')

        where:
        declared << [true, false]
    }

    def 'a list that is marked as unmodifiable is made by its sequence'() {
        def marked = targetList.withModifiability(Modifiability.UNMODIFIABLE)

        when:
        ScopeCodegen codegen = strategy.codegen(sequence, marked, true, ctx)
        def code = codegen.weave(CodeBlock.of('f'), 'item', CodeBlock.of('item'))

        then:
        1 * ctx.isList(list) >> true
        1 * sequence.close(STREAM, CodeBlock.of('collected.stream()'), marked, ctx) >> Optional.of(CodeBlock.of('made'))
        0 * _

        expect:
        CodeBlock.of('$L\n', code).toString() == 'f.collectList().map(collected -> made)\n'
    }

    def 'the code maps each element and collects them: #name'() {
        when:
        ScopeCodegen codegen = strategy.codegen(sequence, targetList, same, ctx)
        def code = codegen.weave(CodeBlock.of('f'), 'item', CodeBlock.of(body))

        then:
        1 * ctx.isList(list) >> isList
        closed * sequence.close(STREAM, CodeBlock.of('collected.stream()'), targetList, ctx) >>
                Optional.of(CodeBlock.of('made'))
        0 * _

        expect:
        CodeBlock.of('$L\n', code).toString() == expected + '\n'

        where:
        name                  | same  | body      | isList | closed | expected
        'a list of the items' | true  | 'item'    | true   | 0      | 'f.collectList()'
        'a mapped list'       | false | 'item'    | true   | 0      | 'f.map(item -> item).collectList()'
        'a changed list'      | true  | 'g(item)' | true   | 0      | 'f.map(item -> g(item)).collectList()'
        'another sequence'    | true  | 'item'    | false  | 1      | 'f.collectList().map(collected -> made)'
    }
}
