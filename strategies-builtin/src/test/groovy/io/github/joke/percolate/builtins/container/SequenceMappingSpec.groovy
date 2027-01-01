package io.github.joke.percolate.builtins.container

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.code.Body
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.code.Codegen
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
import io.github.joke.percolate.builtins.test.Goals
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/** {@link SequenceMapping}: each element of a sequence into another sequence. */
@Tag('unit')
class SequenceMappingSpec extends Specification {

    static final String STREAM = 'java.util.stream.Stream'

    ResolveCtx ctx = Mock()
    Sequence source = Mock()
    Sequence target = Mock()
    TypeMirror sourceMirror = Mock(name: 'source')
    TypeMirror targetMirror = Mock(name: 'target')
    TypeMirror item = Mock(name: 'item')
    TypeMirror other = Mock(name: 'other')
    Codegen opened = Mock()
    Codegen read = Mock()
    Codegen close = Mock()
    Codegen closing = Mock()

    @Subject
    SequenceMapping strategy = new SequenceMapping()

    def sourceType = TypeUse.nonNull(sourceMirror, TypeUse.nonNull(item))
    def targetType = TypeUse.nonNull(targetMirror, TypeUse.nonNull(other))

    def 'the end of the target gets the opened source, with each element mapped'() {
        CodeContext context = Mock()
        Body body = Mock()
        Codegen mapped = null

        when:
        def answer = strategy.answer(
                new ContainerView(source, sourceType), new ContainerView(target, targetType), ctx)
        def code = mapped.render(context)

        then:
        1 * target.read(sourceType, ctx) >> Optional.empty()
        1 * source.intermediate() >> STREAM
        1 * source.open() >> opened
        1 * target.close(STREAM, targetType, ctx) >> Optional.of(close)
        1 * target.acceptsNullElements() >> true
        1 * close.after { it instanceof Codegen } >> { Codegen first ->
            mapped = first
            closing
        }
        1 * opened.render(context) >> CodeBlock.of('s.stream()')
        1 * context.body() >> body
        1 * body.identity >> true
        0 * _

        expect:
        answer.present
        code == CodeBlock.of('s.stream()')
    }

    def 'two sequences give a mapping of each element'() {
        def goal = Goals.demanding(TypeUse.nullable(targetMirror, targetType.arguments[0]), sourceType)

        when:
        def rules = strategy.rules(goal, ctx).toList()

        then:
        1 * ctx.viewOf(sourceType) >> Optional.of(new ContainerView(source, sourceType))
        1 * ctx.containerOf(targetType) >> Optional.of(new ContainerView(target, targetType))
        1 * ctx.isReferenceType(TypeUse.nonNull(item)) >> true
        1 * ctx.isReferenceType(TypeUse.nonNull(other)) >> true
        1 * target.read(sourceType, ctx) >> Optional.empty()
        1 * source.intermediate() >> STREAM
        1 * source.open() >> opened
        1 * target.close(STREAM, targetType, ctx) >> Optional.of(close)
        1 * target.acceptsNullElements() >> true
        1 * close.after { it instanceof Codegen } >> closing
        0 * _

        expect:
        verifyAll((Rule) rules.first()) {
            kind == Rule.Kind.EACH
            label == 'each'
            weight == Weights.STEP
            premises == [Premise.source(sourceType), Premise.each(TypeUse.nonNull(item), TypeUse.nonNull(other))]
            codegen.is(closing)
        }
    }

    def 'arrays of primitives are not mapped: #name'() {
        when:
        def result = strategy.hasElements(
                new ContainerView(source, sourceType), new ContainerView(target, targetType), ctx)

        then:
        1 * ctx.isReferenceType(TypeUse.nonNull(item)) >> from
        (from ? 1 : 0) * ctx.isReferenceType(TypeUse.nonNull(other)) >> to
        0 * _

        expect:
        result == expected

        where:
        name        | from  | to    | expected
        'both'      | true  | true  | true
        'no source' | false | true  | false
        'no target' | true  | false | false
    }

    def 'a target that cannot be made from the intermediate gets no answer'() {
        when:
        def answer = strategy.answer(
                new ContainerView(source, sourceType), new ContainerView(target, targetType), ctx)

        then:
        1 * target.read(sourceType, ctx) >> Optional.empty()
        1 * source.intermediate() >> STREAM
        1 * source.open() >> opened
        1 * target.close(STREAM, targetType, ctx) >> Optional.empty()
        0 * _

        expect:
        answer.empty
    }

    def 'a target that cannot contain null refuses elements that can be null'() {
        def nullable = TypeUse.nonNull(targetMirror, TypeUse.nullable(other))

        when:
        def answer = strategy.answer(new ContainerView(source, sourceType), new ContainerView(target, nullable), ctx)

        then:
        1 * target.read(sourceType, ctx) >> Optional.empty()
        1 * source.intermediate() >> STREAM
        1 * source.open() >> opened
        1 * target.close(STREAM, nullable, ctx) >> Optional.of(close)
        1 * target.acceptsNullElements() >> false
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

    def 'the code opens the source and maps the elements, if the mapping changes them: identity #identity'() {
        CodeContext context = Mock()
        Body body = Mock()

        when:
        def code = strategy.mapped(opened).render(context)

        then:
        1 * opened.render(context) >> CodeBlock.of('x.open()')
        1 * context.body() >> body
        1 * body.identity >> identity
        (identity ? 0 : 1) * body.lambda() >> CodeBlock.of('item -> g(item)')
        0 * _

        expect:
        CodeBlock.of('$L\n', code).toString() == expected + '\n'

        where:
        identity | expected
        true     | 'x.open()'
        false    | 'x.open().map(item -> g(item))'
    }

    def 'a source that the target does not read opens itself'() {
        when:
        def opening = strategy.opening(new ContainerView(source, sourceType), target, ctx)

        then:
        1 * target.read(sourceType, ctx) >> Optional.empty()
        1 * source.intermediate() >> STREAM
        1 * source.open() >> opened
        0 * _

        expect:
        opening.intermediate == STREAM
        opening.open.is(opened)
    }

    def 'a source that the target reads becomes the intermediate type of the target'() {
        when:
        def opening = strategy.opening(new ContainerView(source, sourceType), target, ctx)

        then:
        1 * target.read(sourceType, ctx) >> Optional.of(read)
        1 * target.intermediate() >> 'own'
        0 * _

        expect:
        opening.intermediate == 'own'
        opening.open.is(read)
    }

    def 'elements that the target accepts are mapped: nullable=#nullable accepted=#accepts'() {
        def element = nullable ? TypeUse.nullable(item) : TypeUse.nonNull(item)
        def type = TypeUse.nonNull(targetMirror, element)

        when:
        def answer = strategy.answer(new ContainerView(source, sourceType), new ContainerView(target, type), ctx)

        then:
        1 * target.read(sourceType, ctx) >> Optional.empty()
        1 * source.intermediate() >> STREAM
        1 * source.open() >> opened
        1 * target.close(STREAM, type, ctx) >> Optional.of(close)
        1 * target.acceptsNullElements() >> accepts
        1 * close.after { it instanceof Codegen } >> closing
        0 * _

        expect:
        ((Rule) answer.get()).codegen.is(closing)

        where:
        nullable | accepts
        false    | false
        true     | true
    }

    def 'only two sequences are mapped element by element: #name'() {
        def view = { sequence, use -> new ContainerView(sequence ? Mock(Sequence) : Mock(Presence), use) }

        when:
        def rules = strategy.rules(Goals.demanding(targetType, sourceType), ctx).toList()

        then:
        1 * ctx.viewOf(sourceType) >> Optional.of(view(from, sourceType))
        (from ? 1 : 0) * ctx.containerOf(targetType) >> Optional.of(view(to, targetType))
        (from && to ? 1 : 0) * ctx.isReferenceType(TypeUse.nonNull(item)) >> false
        0 * _

        expect:
        rules.empty

        where:
        name                      | from  | to
        'a presence source'       | false | true
        'a presence target'       | true  | false
        'primitive elements'      | true  | true
    }
}
