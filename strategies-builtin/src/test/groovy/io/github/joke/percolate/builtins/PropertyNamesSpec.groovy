package io.github.joke.percolate.builtins

import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import java.lang.reflect.InvocationTargetException

/** The names of JavaBeans: from a method name to a property name, and from a property name to a method name. */
@Tag('unit')
class PropertyNamesSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror returnType = Mock()
    TypeUse result = TypeUse.nonNull(returnType)

    def 'the property of #name with the prefix "#prefix" is #property'() {
        expect:
        PropertyNames.property(name, prefix) == Optional.ofNullable(property)

        where:
        name       | prefix | property
        'name'     | ''     | 'name'
        'setName'  | ''     | 'setName'
        'setName'  | 'set'  | 'name'
        'setURL'   | 'set'  | 'URL'
        'setX'     | 'set'  | 'x'
        'set'      | 'set'  | null
        'settle'   | 'set'  | null
        'getName'  | 'set'  | null
    }

    def 'the getter #name of a #kind result is the property #property'() {
        when:
        def found = PropertyNames.getterProperty(TestMembers.method(name, result), ctx)

        then:
        booleans * ctx.kind { it.type.is(returnType) } >> kind
        others * ctx.qualifiedName { it.type.is(returnType) } >> qualified
        0 * _

        expect:
        found == Optional.ofNullable(property)

        where:
        name      | kind              | qualified           | booleans | others | property
        'getName' | TypeKind.DECLARED | null                | 0        | 0      | 'name'
        'isOpen'  | TypeKind.BOOLEAN  | null                | 1        | 0      | 'open'
        'isOpen'  | TypeKind.DECLARED | 'java.lang.Boolean' | 1        | 1      | 'open'
        'isOpen'  | TypeKind.DECLARED | 'java.lang.String'  | 1        | 1      | null
        'issue'   | TypeKind.BOOLEAN  | null                | 0        | 0      | null
        'is'      | TypeKind.BOOLEAN  | null                | 0        | 0      | null
        'name'    | TypeKind.BOOLEAN  | null                | 0        | 0      | null
    }

    def 'a #kind result of the type #qualified is a boolean: #expected'() {
        when:
        def found = PropertyNames.isBoolean(TestMembers.method('isFlag', result), ctx)

        then:
        1 * ctx.kind { it.type.is(returnType) } >> kind
        others * ctx.qualifiedName { it.type.is(returnType) } >> qualified
        0 * _

        expect:
        found == expected

        where:
        kind              | qualified           | others | expected
        TypeKind.BOOLEAN  | null                | 0      | true
        TypeKind.DECLARED | 'java.lang.Boolean' | 1      | true
        TypeKind.DECLARED | 'java.lang.String'  | 1      | false
    }

    def 'the method with the prefix "#prefix" for the property "#property" is #name'() {
        expect:
        PropertyNames.method(prefix, property) == name

        where:
        prefix | property      | name
        'get'  | 'name'        | 'getName'
        'get'  | 'Name'        | 'getName'
        'get'  | 'xCoordinate' | 'getXCoordinate'
        'is'   | 'open'        | 'isOpen'
        'get'  | ''            | 'get'
    }

    def '#name has the prefix "#prefix" and then a capital letter: #expected'() {
        expect:
        PropertyNames.isPrefixed(name, prefix) == expected

        where:
        name     | prefix | expected
        'getX'   | 'get'  | true
        'get'    | 'get'  | false
        'getter' | 'get'  | false
        'setX'   | 'get'  | false
    }

    def '#name decapitalized is #expected'() {
        expect:
        PropertyNames.decapitalize(name) == expected

        where:
        name   | expected
        'Name' | 'name'
        'X'    | 'x'
        'URL'  | 'URL'
        'aB'   | 'aB'
    }

    // No production code calls the constructor: the holder is a namespace.
    def 'the holder cannot be constructed'() {
        def constructor = PropertyNames.declaredConstructors.first()
        constructor.accessible = true

        when:
        constructor.newInstance()

        then:
        def error = thrown(InvocationTargetException)
        0 * _

        expect:
        error.cause instanceof UnsupportedOperationException
    }
}
