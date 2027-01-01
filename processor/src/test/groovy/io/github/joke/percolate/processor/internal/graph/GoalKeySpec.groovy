package io.github.joke.percolate.processor.internal.graph

import io.github.joke.percolate.spi.directive.DirectiveInput
import io.github.joke.percolate.spi.conversion.Goal
import io.github.joke.percolate.spi.type.Modifiability
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.FakeElements.resolved
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.key
import static io.github.joke.percolate.processor.test.Graphs.nullable
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The key of a goal: equal keys are one goal of the search (design D2 of change {@code conversion-goals}).
 */
@Tag('unit')
class GoalKeySpec extends Specification {

    DirectiveInput option = DirectiveInput.scalar('zone', 'UTC', Subjects.none())

    def 'two keys with equal facts are one goal'() {
        expect:
        key(source: type('A'), ceiling: 1) == key(source: type('A'), ceiling: 1)
    }

    def 'a different #fact makes a different goal'() {
        expect:
        key(values) != key()

        where:
        fact          | values
        'source'      | [source: type('A')]
        'path'        | [path: ['a']]
        'target'      | [target: type('Other')]
        'nullness'    | [target: nullable('Target')]
        'binding'     | [binding: binding(path: ['a'])]
        'input'       | [inputs: inputs(input('a', type('A')))]
        'ceiling'     | [ceiling: 5]
        'chain'       | [chain: GoalKey.Chain.STEP]
        'text chain'  | [chain: GoalKey.Chain.TEXT_STEP]
        'caller'      | [caller: resolved(method('map', null))]
    }

    def 'a different mark of the #part, at any depth, makes a different goal'() {
        def plain = use('List', type('Element'))
        def marked = use('List', type('Element').withModifiability(Modifiability.UNMODIFIABLE))

        expect:
        key(asKey(plain)) == key(asKey(plain))
        key(asKey(marked)) != key(asKey(plain))
        key(asKey(plain.withModifiability(Modifiability.VIEW))) != key(asKey(plain))

        where:
        part     | asKey
        'source' | { use -> [source: use] }
        'target' | { use -> [target: use] }
        'inputs' | { use -> [inputs: inputs(input('a', use))] }
    }

    def 'the goal answers a strategy from its binding'() {
        def subject = key(
                source: type('A'),
                binding: binding(options: [option], members: [name: binding(), (Goal.ARGUMENT): binding()]))

        expect:
        subject.source() == Optional.of(type('A'))
        subject.target() == type('Target')
        subject.options() == [option]
        subject.structural
    }

    def 'the text of the goal #text'() {
        expect:
        key(values).text() == text

        where:
        values                                        | text
        [:]                                           | '() → Target'
        [source: type('A'), path: ['b', 'c']]         | 'A.b.c → Target'
    }


    def 'a key says that the arguments are named if its binding does'() {
        expect:
        key(binding: binding(bound: true).withUsing(Optional.of('f'))).hasNamedArguments()
        !key(binding: binding(bound: true)).hasNamedArguments()
    }
    private static TypeUse use(final String name, final TypeUse element) {
        TypeUse.nonNull(type(name).type, element)
    }
}
