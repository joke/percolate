package io.github.joke.percolate.processor.internal.graph

import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.Goal
import io.github.joke.percolate.spi.Subjects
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

    def 'the ceiling is no part of the key'() {
        expect:
        key(ceiling: 1) == key(ceiling: 5)
        key(ceiling: 1).hashCode() == key(ceiling: 5).hashCode()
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
        'element'     | [element: true]
        'argument'    | [argument: true]
        'caller'      | [caller: resolved(method('map', null))]
    }

    def 'the goal answers a strategy from its binding'() {
        def subject = key(
                source: type('A'),
                binding: binding(options: [option], members: [name: binding(), (Goal.ARGUMENT): binding()]),
                element: true)

        expect:
        subject.source() == Optional.of(type('A'))
        subject.target() == type('Target')
        subject.members() as List == ['name']
        subject.options() == [option]
        subject.element
        subject.structural
    }

    def 'the text of the goal #text'() {
        expect:
        key(values).text() == text

        where:
        values                                        || text
        [:]                                           || '() → Target'
        [source: type('A'), path: ['b', 'c']]         || 'A.b.c → Target'
        [source: type('A'), element: true]            || 'A → Target (element)'
    }
}
