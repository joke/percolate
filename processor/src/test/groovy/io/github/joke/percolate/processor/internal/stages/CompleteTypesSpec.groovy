package io.github.joke.percolate.processor.internal.stages

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.type.DeclaredType
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import javax.lang.model.util.Types

/** Whether each supertype of a class exists. */
@Tag('unit')
class CompleteTypesSpec extends Specification {

    Types types = Mock()

    def 'a type has all supertypes if none of them, at any depth, is missing'() {
        TypeElement type = Mock()
        TypeElement parent = Mock()
        DeclaredType superclass = Mock()
        TypeMirror contract = Mock()
        CompleteTypes complete = Spy(constructorArgs: [types])

        when:
        def found = complete.hasAllSupertypes(type)

        then:
        1 * type.superclass >> superclass
        1 * type.interfaces >> [contract]
        1 * superclass.kind >> TypeKind.DECLARED
        1 * types.asElement(superclass) >> parent
        1 * complete.hasAllSupertypes(parent) >> parentComplete
        (parentComplete ? 1 : 0) * contract.kind >> contractKind
        1 * complete._
        0 * _

        expect:
        found == expected

        where:
        parentComplete | contractKind  | expected
        true           | TypeKind.NONE | true
        true           | TypeKind.ERROR | false
        false          | TypeKind.NONE | false
    }

    def 'a type that lacks a supertype is a transient error'() {
        TypeElement type = Mock()
        Name name = Mock()

        when:
        def diagnostic = new CompleteTypes(types).incomplete(type)

        then:
        1 * type.qualifiedName >> name
        1 * name.toString() >> 'test.Target'
        0 * _

        expect:
        !diagnostic.permanent
        diagnostic.message == 'a supertype of test.Target does not exist, so percolate cannot see each of its members'
    }
}
