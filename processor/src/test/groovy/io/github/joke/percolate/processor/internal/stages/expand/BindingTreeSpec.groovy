package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.model.Bind
import io.github.joke.percolate.processor.model.MethodDirectives
import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.FakeElements.resolved

/**
 * The tree of the declared bindings of a method.
 */
@Tag('unit')
class BindingTreeSpec extends Specification {

    @Subject
    BindingTree tree = new BindingTree()

    DirectiveInput option = DirectiveInput.scalar('zone', 'x', Subjects.none())

    Bind bind(final List<String> target, final List<String> source) {
        new Bind(target, source, Subjects.none())
    }

    MethodDirectives directives(final List<Bind> binds, final Map inputs = [:]) {
        new MethodDirectives(resolved(method('map', null)), binds, inputs, [])
    }

    def 'a method without bindings has an empty tree'() {
        expect:
        tree.of(directives([])).members == [:]
        !tree.of(directives([])).bound
    }

    def 'a target path creates a node for each of its parents'() {
        def root = tree.of(directives([bind(['a', 'b'], ['p'])], ['a.b': [option]]))

        expect:
        !root.bound
        !root.members.a.bound
        root.members.a.members.b.bound
        root.members.a.members.b.sourcePath == ['p']
        root.members.a.members.b.options == [option]
    }

    def 'the binding of the return value is the root'() {
        def root = tree.of(directives([bind([], ['p'])], ['': [option]]))

        expect:
        root.bound
        root.sourcePath == ['p']
        root.options == [option]
    }

    def 'the members keep the order of the declarations, and the first binding of a path wins'() {
        def root = tree.of(directives([bind(['z'], ['first']), bind(['a'], ['x']), bind(['z'], ['second'])]))

        expect:
        root.members.keySet() as List == ['z', 'a']
        root.members.z.sourcePath == ['first']
    }

    def 'the helpers join a path and keep the first of two'() {
        def one = tree.of(directives([]))

        expect:
        tree.longer(['a'], 'b') == ['a', 'b']
        tree.first(one, null).is(one)
    }
}
