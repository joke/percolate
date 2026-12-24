package io.github.joke.percolate.processor.internal.graph

import spock.lang.Specification
import spock.lang.Tag

import java.util.stream.Stream

/**
 * {@link ChildScope} unit-tested mock-only. The scope of a container element declares that element, and re-exports
 * nothing of its parent. The scope of a null-safe mapping also yields the inputs of the parent that its element does not
 * shadow, and takes the bindings of the parent.
 */
@Tag('unit')
class ChildScopeSpec extends Specification {

    static final TargetPath TARGET = TargetPath.of('names')

    Scope parentScope = Mock()
    InputDecl elementInput = Mock()
    ChildScope element = new ChildScope(parentScope, TARGET, elementInput, Optional.empty(), 'id')
    ChildScope nullSafe = new ChildScope(parentScope, TARGET, elementInput, Optional.of(Mock(AddValue)), 'id')

    def 'a scope knows its parent, its target and its id'() {
        when:
        def parent = element.parent()

        then:
        0 * _

        expect:
        parent.get().is(parentScope)
        element.target == TARGET
        element.encode() == 'id'
    }

    def 'inputDecls yields exactly the declaration of the element'() {
        when:
        def declarations = element.inputDecls().toList()

        then:
        0 * _

        expect:
        declarations == [elementInput]
    }

    def 'a null-safe mapping yields the element and the inputs of the parent that it does not shadow'() {
        InputDecl shadowed = Mock()
        InputDecl ambient = Mock()

        when:
        def declarations = nullSafe.inputDecls().toList()

        then:
        2 * elementInput.name >> 'u'
        1 * parentScope.inputDecls() >> Stream.of(shadowed, ambient)
        1 * shadowed.name >> 'u'
        1 * ambient.name >> 'zone'
        0 * _

        expect:
        declarations == [elementInput, ambient]
    }

    def 'an input of the parent with the name "#name" is visible in a null-safe mapping: #expected'() {
        InputDecl inherited = Mock()

        when:
        def visible = nullSafe.isVisible(inherited)

        then:
        1 * inherited.name >> name
        1 * elementInput.name >> 'u'
        0 * _

        expect:
        visible == expected

        where:
        name   | expected
        'u'    | false
        'zone' | true
    }

    def 'a null-safe mapping takes the bindings of the parent'() {
        Scope bindings = Mock()

        when:
        def result = nullSafe.bindingScope()

        then:
        1 * parentScope.bindingScope() >> bindings
        0 * _

        expect:
        result.is(bindings)
    }

    def 'an element has its own bindings'() {
        when:
        def result = element.bindingScope()

        then:
        0 * _

        expect:
        result.is(element)
    }
}
