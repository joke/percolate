package io.github.joke.percolate.processor.internal.graph

import spock.lang.Specification
import spock.lang.Tag

import java.util.stream.Stream

/**
 * {@link ChildScope#inputDecls} unit-tested mock-only: yields its own element input declaration, set once
 * when the owning Operation lands (design D5 of change {@code decouple-engine-from-strategy-semantics}). A container's
 * child re-exports nothing of its parent; a child with the binding of its owner also yields the parent's inputs that
 * its element does not shadow, and takes the bindings of the parent.
 */
@Tag('unit')
class ChildScopeSpec extends Specification {

    Operation owner = Mock()
    Scope parentScope = Mock()
    ChildScope scope = new ChildScope(owner, parentScope)

    def 'inputDecls yields exactly the element input declaration set at initialise'() {
        InputDecl elementInput = Mock()
        Value returnRoot = Mock()
        scope.initialise(returnRoot, elementInput, null)

        when:
        def declarations = scope.inputDecls().toList()

        then:
        0 * _

        expect:
        declarations == [elementInput]
    }

    def 'getOwner returns the operation that owns this scope'() {
        when:
        def result = scope.getOwner()

        then:
        0 * _

        expect:
        result.is(owner)
    }

    def 'parent is the scope the owning operation sits in'() {
        when:
        def parent = scope.parent()

        then:
        0 * _

        expect:
        parent.get().is(parentScope)
    }

    def 'a child with the binding of its owner yields the element and the inputs of the parent that it does not shadow'() {
        InputDecl elementInput = Mock()
        InputDecl shadowed = Mock()
        InputDecl ambient = Mock()
        AddValue ownerSource = Mock()
        scope.initialise(Mock(Value), elementInput, ownerSource)

        when:
        def declarations = scope.inputDecls().toList()

        then:
        2 * elementInput.name >> 'u'
        1 * parentScope.inputDecls() >> Stream.of(shadowed, ambient)
        1 * shadowed.name >> 'u'
        1 * ambient.name >> 'zone'
        0 * _

        expect:
        declarations == [elementInput, ambient]
    }

    def 'a child with the binding of its owner takes the bindings of the parent'() {
        Scope bindings = Mock()
        scope.initialise(Mock(Value), Mock(InputDecl), Mock(AddValue))

        when:
        def result = scope.bindingScope()

        then:
        1 * parentScope.bindingScope() >> bindings
        0 * _

        expect:
        result.is(bindings)
    }

    def 'a child without the binding of its owner has its own bindings'() {
        scope.initialise(Mock(Value), Mock(InputDecl), null)

        when:
        def result = scope.bindingScope()

        then:
        0 * _

        expect:
        result.is(scope)
    }
}
