package io.github.joke.percolate.processor.internal.graph

import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.Nullability
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror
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
    TypeMirror type = FakeType.declared('T')
    AddValue source = new AddValue(parentScope, new SourceLocation(AccessPath.of('u')), type, Nullability.NULLABLE)
    ChildScope element = new ChildScope(parentScope, TARGET, elementInput, Optional.empty())
    ChildScope nullSafe = new ChildScope(parentScope, TARGET, elementInput, Optional.of(source))

    def 'a scope knows its parent and its target'() {
        when:
        def parent = element.parent()

        then:
        0 * _

        expect:
        parent.get().is(parentScope)
        element.target == TARGET
    }

    def 'the text of a scope has its parent, its target and its element#what'() {
        when:
        def child = new ChildScope(parentScope, TARGET, elementInput, nullSafeSource.call(source))

        then:
        1 * parentScope.encode() >> 'map(P)'
        1 * elementInput.type >> type
        1 * elementInput.nullness >> Nullability.NON_NULL
        0 * _

        expect:
        child.encode() == "map(P)::elem[names]::T::NON_NULL$suffix"
        child.encode().is(child.encode())

        where:
        what                                      | nullSafeSource                     | suffix
        ''                                        | { Optional.empty() }                | ''
        ', and the source of a null-safe mapping' | { AddValue it -> Optional.of(it) } | '::for src[u]::T::NULLABLE'
    }

    def 'the text of a source has its place, its type and its nullness'() {
        when:
        def text = element.sourceText(source)

        then:
        0 * _

        expect:
        text == '::for src[u]::T::NULLABLE'
    }

    def 'the text of a type has its nullness'() {
        when:
        def text = element.typeText(type, Nullability.NULLABLE)

        then:
        0 * _

        expect:
        text == 'T::NULLABLE'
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
