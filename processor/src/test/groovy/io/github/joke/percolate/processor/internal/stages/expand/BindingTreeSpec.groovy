package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.model.Bind
import io.github.joke.percolate.processor.model.Fill
import io.github.joke.percolate.processor.model.MethodDirectives
import io.github.joke.percolate.processor.model.NamedMethod
import io.github.joke.percolate.processor.model.IgnoredPath
import io.github.joke.percolate.spi.directive.DirectiveInput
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
        new MethodDirectives(resolved(method('map', null)), binds, inputs, [], [])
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

    MethodDirectives filled(final List<Bind> binds, final Fill... fills) {
        new MethodDirectives(resolved(method('map', null)), binds, [:], [], [], [:], [], fills.toList())
    }

    Fill fill(final List<String> target, final List<String> source) {
        new Fill(target, source, [], Subjects.none())
    }

    def 'a mapping of equal names stands at the return value'() {
        def all = fill([], ['p'])

        def root = tree.of(filled([], all))

        expect:
        root.fills == [all]
        root.members == [:]
        !root.bound
        root.built
    }

    def 'a mapping of equal names with a nested target creates the nodes above it'() {
        def nested = fill(['a', 'b'], ['p'])

        def root = tree.of(filled([bind(['z'], ['q'])], nested))

        expect:
        root.fills == []
        root.members.keySet() as List == ['z', 'a']
        root.members.a.fills == []
        root.members.a.members.b.fills == [nested]
        !root.members.a.members.b.bound
    }

    def 'a nested mapping of equal names stands beside one of its parent'() {
        def own = fill([], ['p'])
        def nested = fill(['a'], ['q'])

        def root = tree.of(filled([], own, nested))

        expect:
        root.fills == [own]
        root.members.a.fills == [nested]
    }

    def 'a named method keeps the mappings of equal names'() {
        def all = fill([], ['p'])
        def declared = new MethodDirectives(resolved(method('map', null)), [], [:], [], [],
                ['': new NamedMethod('m', Subjects.none())], [], [all])

        expect:
        tree.of(declared).fills == [all]
    }

    def 'the helper appends a name to a path'() {
        expect:
        tree.longer(['a'], 'b') == ['a', 'b']
    }

    def 'an ignored path creates the parents of its name, and the name is ignored there'() {
        def root = tree.of(new MethodDirectives(resolved(method('map', null)), [], [:], [], [
                new IgnoredPath(['note'], Subjects.none()),
                new IgnoredPath(['address', 'city'], Subjects.none())]))

        expect:
        root.ignored == ['note'] as Set
        root.members.keySet() as List == ['address']
        root.members.address.ignored == ['city'] as Set
        root.members.address.members == [:]
    }

    def 'the branches of a method stand at the root, also with a named method'() {
        def branch = DirectiveInput.structured('@MapSubtype', [source: 'a.B', target: 'a.C'], Subjects.none())

        def root = tree.of(new MethodDirectives(resolved(method('map', null)), [bind([], ['p'])], [:], [], [],
                ['': new NamedMethod('unknown', Subjects.none())], [branch], []))

        expect:
        root.branches == [branch]
        root.using == Optional.of('unknown')
        root.options == []
    }
}
