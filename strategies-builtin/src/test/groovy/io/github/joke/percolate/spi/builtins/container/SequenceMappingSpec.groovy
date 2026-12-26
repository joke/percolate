package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.lib.javapoet.CodeBlock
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
import io.github.joke.percolate.spi.builtins.test.Goals
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror
import java.util.function.UnaryOperator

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

    @Subject
    SequenceMapping strategy = new SequenceMapping()

    def sourceType = TypeUse.nonNull(sourceMirror, TypeUse.nonNull(item))
    def targetType = TypeUse.nonNull(targetMirror, TypeUse.nonNull(other))

    def 'two sequences give a mapping of each element'() {
        def goal = Goals.demanding(TypeUse.nullable(targetMirror, targetType.arguments[0]), sourceType)

        when:
        def rules = strategy.rules(goal, ctx).toList()

        then:
        1 * ctx.viewOf(sourceType) >> Optional.of(new ContainerView(source, sourceType))
        1 * ctx.containerOf(targetType) >> Optional.of(new ContainerView(target, targetType))
        1 * ctx.isReferenceType(item) >> true
        1 * ctx.isReferenceType(other) >> true
        1 * target.read(CodeBlock.of(''), sourceType, ctx) >> Optional.empty()
        1 * source.intermediate() >> STREAM
        1 * target.close(STREAM, CodeBlock.of(''), targetType, ctx) >> Optional.of(CodeBlock.of('closed'))
        1 * target.acceptsNullElements() >> true
        1 * ctx.isSameType(item, other) >> false
        0 * _

        expect:
        verifyAll((Rule) rules.first()) {
            kind == Rule.Kind.EACH
            label == 'each'
            weight == Weights.STEP
            premises == [Premise.source(sourceType), Premise.each(TypeUse.nonNull(item), TypeUse.nonNull(other))]
        }
    }

    def 'arrays of primitives are not mapped: #name'() {
        when:
        def result = strategy.hasElements(
                new ContainerView(source, sourceType), new ContainerView(target, targetType), ctx)

        then:
        1 * ctx.isReferenceType(item) >> from
        (from ? 1 : 0) * ctx.isReferenceType(other) >> to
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
        1 * target.read(CodeBlock.of(''), sourceType, ctx) >> Optional.empty()
        1 * source.intermediate() >> STREAM
        1 * target.close(STREAM, CodeBlock.of(''), targetType, ctx) >> Optional.empty()
        0 * _

        expect:
        answer.empty
    }

    def 'a target that cannot contain null refuses elements that can be null'() {
        def nullable = TypeUse.nonNull(targetMirror, TypeUse.nullable(other))

        when:
        def answer = strategy.answer(new ContainerView(source, sourceType), new ContainerView(target, nullable), ctx)

        then:
        1 * target.read(CodeBlock.of(''), sourceType, ctx) >> Optional.empty()
        1 * source.intermediate() >> STREAM
        1 * target.close(STREAM, CodeBlock.of(''), nullable, ctx) >> Optional.of(CodeBlock.of('closed'))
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

    def 'the code opens the source, maps the elements and closes them: #name'() {
        def opening = new SequenceMapping.Opening(STREAM, { CodeBlock.of('$L.open()', it) } as UnaryOperator)

        when:
        def code = strategy.codegen(opening, target, targetType, same, ctx)
                .weave(CodeBlock.of('x'), 'item', CodeBlock.of(body))

        then:
        1 * target.close(STREAM, { it instanceof CodeBlock }, targetType, ctx) >> { args -> Optional.of(args[1]) }
        0 * _

        expect:
        CodeBlock.of('$L\n', code).toString() == expected + '\n'

        where:
        name                     | same  | body      | expected
        'elements passed on'     | true  | 'item'    | 'x.open()'
        'a converted element'    | false | 'item'    | 'x.open().map(item -> item)'
        'a changed same element' | true  | 'g(item)' | 'x.open().map(item -> g(item))'
    }

    def 'a source that the target does not read opens itself'() {
        when:
        def opening = strategy.opening(new ContainerView(source, sourceType), target, ctx)
        def code = opening.open.apply(CodeBlock.of('x'))

        then:
        1 * target.read(CodeBlock.of(''), sourceType, ctx) >> Optional.empty()
        1 * source.intermediate() >> STREAM
        1 * source.open(CodeBlock.of('x')) >> CodeBlock.of('x.open()')
        0 * _

        expect:
        opening.intermediate == STREAM
        code.toString() == 'x.open()'
    }

    def 'a source that the target reads becomes the intermediate type of the target'() {
        when:
        def opening = strategy.opening(new ContainerView(source, sourceType), target, ctx)
        def code = opening.open.apply(CodeBlock.of('x'))

        then:
        1 * target.read(CodeBlock.of(''), sourceType, ctx) >> Optional.of(CodeBlock.of('read'))
        1 * target.intermediate() >> 'own'
        1 * target.read(CodeBlock.of('x'), sourceType, ctx) >> Optional.of(CodeBlock.of('read(x)'))
        0 * _

        expect:
        opening.intermediate == 'own'
        code.toString() == 'read(x)'
    }

    def 'elements that the target accepts are mapped: nullable=#nullable accepted=#accepts'() {
        def element = nullable ? TypeUse.nullable(item) : TypeUse.nonNull(item)
        def type = TypeUse.nonNull(targetMirror, element)

        when:
        def answer = strategy.answer(new ContainerView(source, sourceType), new ContainerView(target, type), ctx)
        def code = (((Rule) answer.get()).codegen as ScopeCodegen)
                .weave(CodeBlock.of('x'), 'item', CodeBlock.of('item'))

        then:
        1 * target.read(CodeBlock.of(''), sourceType, ctx) >> Optional.empty()
        1 * source.intermediate() >> STREAM
        1 * target.close(STREAM, CodeBlock.of(''), type, ctx) >> Optional.of(CodeBlock.of('closed'))
        1 * target.acceptsNullElements() >> accepts
        1 * ctx.isSameType(item, item) >> same
        1 * source.open(CodeBlock.of('x')) >> CodeBlock.of('x.open()')
        1 * target.close(STREAM, { it instanceof CodeBlock }, type, ctx) >> { args -> Optional.of(args[1]) }
        0 * _

        expect:
        CodeBlock.of('$L\n', code).toString() == expected + '\n'

        where:
        nullable | accepts | same  | expected
        false    | false   | true  | 'x.open()'
        true     | true    | false | 'x.open().map(item -> item)'
    }

    def 'only two sequences are mapped element by element: #name'() {
        def view = { sequence, use -> new ContainerView(sequence ? Mock(Sequence) : Mock(Presence), use) }

        when:
        def rules = strategy.rules(Goals.demanding(targetType, sourceType), ctx).toList()

        then:
        1 * ctx.viewOf(sourceType) >> Optional.of(view(from, sourceType))
        (from ? 1 : 0) * ctx.containerOf(targetType) >> Optional.of(view(to, targetType))
        (from && to ? 1 : 0) * ctx.isReferenceType(item) >> false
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
