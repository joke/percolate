package io.github.joke.percolate.processor.internal.graph

import io.github.joke.percolate.spi.directive.DirectiveInput
import io.github.joke.percolate.spi.conversion.Goal
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.binding

/**
 * What the author declared for one target and its members.
 */
@Tag('unit')
class BindingSpec extends Specification {

    DirectiveInput first = DirectiveInput.scalar('format', 'a', Subjects.none())
    DirectiveInput second = DirectiveInput.scalar('zone', 'b', Subjects.none())

    def 'a binding without members is made from its source path'() {
        def subject = binding(path: ['a', 'b'])

        expect:
        !subject.structural
        subject.directPath() == ['a', 'b']
        subject.member('x').empty
    }

    def 'a binding with members has no direct source'() {
        def child = binding(path: ['c'])
        def subject = binding(path: ['a'], members: [name: child])

        expect:
        subject.structural
        subject.directPath() == []
        subject.member('name') == Optional.of(child)
    }

    def 'the declared members leave out the argument of a default'() {
        def subject = binding(members: [b: binding(), (Goal.ARGUMENT): binding(), a: binding()])

        expect:
        subject.declaredMembers() as List == ['b', 'a']
    }

    def 'the options by target name each declared target with its options'() {
        def leaf = binding(options: [second], bound: true)
        def undeclared = binding(options: [first], members: [leaf: leaf, (Goal.ARGUMENT): leaf])
        def subject = binding(options: [first], bound: true, members: [parent: undeclared, other: leaf])

        expect:
        subject.optionsByTarget() == ['': [first], 'parent': [first], 'parent.leaf': [second], 'other': [second]]
    }

    def 'two bindings are equal only with equal declarations'() {
        expect:
        (binding(path: ['a']) == binding(path: ['a'])) && binding(path: ['a']) != binding(path: ['b'])
        binding(options: [first]) != binding(options: [second])
        Binding.NONE == binding()
    }

    def 'the branches of a binding stand with its options'() {
        def subject = binding(options: [first], bound: true).withBranches([second])

        expect:
        subject.options == [first]
        subject.optionsByTarget() == ['': [first, second]]
        subject != binding(options: [first], bound: true)
    }

    def 'a named method gets the parameters by name if no source is declared: #cause'() {
        expect:
        binding(values).withUsing(using).byName == expected

        where:
        cause               | values                                            | using            | expected
        'no source'         | [bound: true]                                     | Optional.of('f') | true
        'no method'         | [bound: true]                                     | Optional.empty() | false
        'only a table'      | [:]                                               | Optional.of('f') | false
        'a source'          | [bound: true, path: ['a']]                        | Optional.of('f') | false
        'a default'         | [bound: true, members: [(Goal.ARGUMENT): binding()]] | Optional.of('f') | false
    }
}
