package io.github.joke.percolate.reactor

import io.github.joke.percolate.spi.type.Modifiability
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.reactor.test.Goals
import io.github.joke.percolate.spi.container.ContainerView
import io.github.joke.percolate.spi.conversion.Place
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.container.Presence
import io.github.joke.percolate.spi.conversion.Refusal
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.conversion.Rule
import io.github.joke.percolate.spi.container.Sequence
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.code.Body
import io.github.joke.percolate.lib.javapoet.ClassName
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
        1 * ctx.isType({ it.type.is(mono) }, MONO) >> true
        1 * ctx.viewOf(sourceType) >> Optional.of(fluxView)
        1 * ctx.isType({ it.type.is(flux) }, FLUX) >> true
        1 * ctx.containerOf(targetList) >> Optional.of(view)
        1 * sequence.close(STREAM, targetList, ctx) >> Optional.of(Mock(Codegen))
        1 * ctx.isType({ it.type.is(list) }, 'java.util.List') >> true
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
        1 * ctx.isType({ it.type.is(mono) }, MONO) >> false
        0 * _

        expect:
        answers.empty
    }

    def 'a Mono of a value that is no sequence gets no rule'() {
        def view = new ContainerView(Mock(Presence), targetList)

        when:
        def answers = strategy.rules(Goals.demanding(target, sourceType), ctx).toList()

        then:
        1 * ctx.isType({ it.type.is(mono) }, MONO) >> true
        1 * ctx.viewOf(sourceType) >> Optional.of(fluxView)
        1 * ctx.isType({ it.type.is(flux) }, FLUX) >> true
        1 * ctx.containerOf(targetList) >> Optional.of(view)
        0 * _

        expect:
        answers.empty
    }

    def 'a source that is no Flux gets no rule'() {
        when:
        def answers = strategy.rules(Goals.demanding(target, sourceType), ctx).toList()

        then:
        1 * ctx.isType({ it.type.is(mono) }, MONO) >> true
        1 * ctx.viewOf(sourceType) >> Optional.of(fluxView)
        1 * ctx.isType({ it.type.is(flux) }, FLUX) >> false
        0 * _

        expect:
        answers.empty
    }

    def 'a sequence that cannot be made from a stream gets no rule'() {
        def view = new ContainerView(sequence, targetList)

        when:
        def answer = strategy.answer(fluxView, view, ctx)

        then:
        1 * sequence.close(STREAM, targetList, ctx) >> Optional.empty()
        0 * _

        expect:
        answer.empty
    }

    def 'an element that can be null is refused, because a Flux cannot contain null'() {
        def view = new ContainerView(sequence, TypeUse.nonNull(list, TypeUse.nullable(other)))

        when:
        def answer = strategy.answer(fluxView, view, ctx)

        then:
        1 * sequence.close(STREAM, view.type, ctx) >> Optional.of(Mock(Codegen))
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
        def view = new ContainerView(sequence, marked)
        Codegen close = Mock()
        CollectList spy = Spy()

        when:
        def answer = spy.answer(fluxView, view, ctx)

        then:
        1 * sequence.close(STREAM, marked, ctx) >> Optional.of(close)
        1 * ctx.isType({ it.type.is(list) }, 'java.util.List') >> true
        1 * spy.collected(close, marked, false) >> { callRealMethod() }
        1 * spy._
        0 * _

        expect:
        answer.present
    }

    def 'the code maps each element and collects them into a list: #name'() {
        CodeContext context = Mock()
        Body body = Mock()

        when:
        def code = strategy.collected(Mock(Codegen), targetList, true).render(context)

        then:
        1 * context.value() >> CodeBlock.of('f')
        1 * context.body() >> body
        1 * body.identity >> identity
        (identity ? 0 : 1) * body.lambda() >> CodeBlock.of('item -> g(item)')
        0 * _

        expect:
        CodeBlock.of('$L\n', code).toString() == expected + '\n'

        where:
        name                  | identity | expected
        'a list of the items' | true     | 'f.collectList()'
        'a changed list'      | false    | 'f.map(item -> g(item)).collectList()'
    }

    def 'another sequence is made from the collected list'() {
        CodeContext context = Mock()
        CodeContext collected = Mock()
        Body body = Mock()
        Codegen close = Mock()

        when:
        def code = strategy.collected(close, targetList, false).render(context)

        then:
        1 * context.value() >> CodeBlock.of('f')
        1 * context.body() >> body
        1 * body.identity >> true
        1 * context.newName('collected') >> 'collected_'
        1 * context.with { it.toString() == 'collected_.stream()' } >> collected
        1 * close.render(collected) >> CodeBlock.of('made')
        1 * close.form() >> Codegen.Form.EXPRESSION
        0 * _

        expect:
        CodeBlock.of('$L\n', code).toString() == 'f.collectList().map(collected_ -> made)\n'
    }
    def 'only a list that can change is the collected list itself: #name'() {
        def type = marked ? targetList.withModifiability(Modifiability.UNMODIFIABLE) : targetList
        def view = new ContainerView(sequence, type)
        Codegen close = Mock()
        Codegen collected = Mock()
        CollectList spy = Spy()

        when:
        def answer = spy.answer(fluxView, view, ctx)

        then:
        1 * sequence.close(STREAM, type, ctx) >> Optional.of(close)
        1 * ctx.isType({ it.type.is(list) }, 'java.util.List') >> isList
        1 * spy.collected(close, type, expected) >> collected
        1 * spy._
        0 * _

        expect:
        answer.get().codegen.is(collected)

        where:
        name                 | isList | marked | expected
        'a list'             | true   | false  | true
        'a marked list'      | true   | true   | false
        'another sequence'   | false  | false  | false
    }


    def 'a close whose type is found from the place gets a cast inside of the lambda: #form'() {
        Codegen close = Mock()
        TypeMirror wanted = Mock()

        when:
        def rendered = strategy.typed(close, TypeUse.nonNull(wanted), CodeBlock.of('made'))

        then:
        1 * close.form() >> form
        (casts ? 1 : 0) * wanted.accept({ it != null }, null) >> ClassName.get('p', 'Wanted')
        0 * _

        expect:
        rendered.toString() == expected

        where:
        form                    | casts | expected
        Codegen.Form.INFERRED   | true  | '(p.Wanted) made'
        Codegen.Form.EXPRESSION | false | 'made'
    }
}
