package io.github.joke.percolate.processor.internal.graph

import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.spi.Nullability
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.type.TypeMirror

/**
 * {@link MethodScope} unit-tested mock-only: its identity is {@code method} alone (design D5 of change
 * {@code decouple-engine-from-strategy-semantics}), so two instances for the same method are equal regardless of
 * their declarations, and a bare {@code new MethodScope(method)} is a valid map-key-only scope carrying no
 * declarations. {@code inputDecls()} is a plain accessor over whatever {@link InputDecl} list the caller supplied
 * — the annotation-reading rule that decides a parameter's name/visibility lives in
 * {@code internal.stages.discover.AmbientAnnotations}, exercised on its own.
 */
@Tag('unit')
class MethodScopeSpec extends Specification {

    ExecutableElement element = Mock()
    TypeMirror personType = Mock()
    def method = new ResolvedMethod(element, personType, [], [])

    def 'two instances for the same method are equal regardless of their declarations'() {
        def decl = new InputDecl(new SourceLocation(AccessPath.of('customer')), personType, Nullability.NON_NULL,
                'customer', Visibility.LOCAL)

        when:
        def equal = new MethodScope(method) == new MethodScope(method, [decl])
        def sameHash = new MethodScope(method).hashCode() == new MethodScope(method, [decl]).hashCode()

        then:
        0 * _

        expect:
        equal
        sameHash
    }

    def 'a bare MethodScope carries no input declarations'() {
        when:
        def declarations = new MethodScope(method).inputDecls().toList()

        then:
        0 * _

        expect:
        declarations.empty
    }

    def 'inputDecls streams exactly the supplied declarations, in order'() {
        def first = new InputDecl(new SourceLocation(AccessPath.of('a')), personType, Nullability.NON_NULL, 'a', Visibility.LOCAL)
        def second = new InputDecl(new SourceLocation(AccessPath.of('b')), personType, Nullability.NON_NULL, 'b', Visibility.INHERITED)
        MethodScope scope = new MethodScope(method, [first, second])

        when:
        def declarations = scope.inputDecls().toList()

        then:
        0 * _

        expect:
        declarations == [first, second]
    }

    def 'parent is the mapper-root scope'() {
        when:
        def parent = new MethodScope(method).parent()

        then:
        0 * _

        expect:
        parent == Optional.of(MapperScope.INSTANCE)
    }

    def 'getDeclarations returns the declarations the scope was built with'() {
        InputDecl declaration = Mock()
        def built = new MethodScope(method, [declaration])

        when:
        def declarations = built.declarations

        then:
        0 * _

        expect:
        declarations == [declaration]
    }

    def 'encode derives a stable string from the method name and resolved parameter type strings'() {
        Name name = Mock()
        TypeMirror paramType = Mock()
        def resolved = new ResolvedMethod(element, personType, [paramType], [])

        when:
        def encoded = new MethodScope(resolved).encode()

        then:
        1 * element.simpleName >> name
        1 * name.toString() >> 'map'
        1 * paramType.toString() >> 'Person'
        0 * _

        expect:
        encoded == 'map(Person)'
    }
}
