package io.github.joke.percolate.builtins.assembly

import io.github.joke.percolate.spi.type.Member
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.builtins.TestMembers
import spock.lang.Shared
import spock.lang.Specification
import spock.lang.Tag
import javax.lang.model.element.Modifier
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import java.lang.reflect.InvocationTargetException

/** The methods of a builder that are no property of the class that it builds. */
@Tag('unit')
class ExtraMethodsSpec extends Specification {

    @Shared TypeUse target = use(TypeKind.DECLARED)
    @Shared TypeUse builder = use(TypeKind.DECLARED)
    @Shared TypeUse toBuilder = use(TypeKind.DECLARED)
    @Shared TypeUse erased = use(TypeKind.DECLARED)

    def '#title'() {
        expect:
        ExtraMethods.of(target, builder, methods, context(members)) == extras as Set

        where:
        title                                                   | members                                          | methods               | extras
        'a method beside a field that is covered is extra'      | [field('tags')]                                  | ['tag', 'tags']       | ['tag']
        'names of fields are compared without their case'       | [field('URL')]                                   | ['url', 'add']        | ['add']
        'names of methods are compared without their case'      | [field('url')]                                   | ['URL', 'add']        | ['add']
        'names of abstract accessors are compared without case' | [abstractAccessor('getURL')]                     | ['url', 'add']        | ['add']
        'a static method reads nothing'                         | [field('name'), accessor('x', TypeKind.DECLARED, [Modifier.STATIC])] | ['name', 'x'] | ['x']
        'a method with a parameter reads nothing'               | [field('name'), withParameter('x')]              | ['name', 'x']         | ['x']
        'a getter names a property'                             | [accessor('getName'), accessor('isDone', TypeKind.BOOLEAN)] | ['name', 'done', 'x'] | ['x']
        'a method with is and no boolean result covers both'     | [abstractAccessor('isOpen')]                     | ['isOpen', 'open']    | []
        'a method beside a method with is can still be extra'    | [abstractAccessor('isOpen')]                     | ['isOpen', 'open', 'add'] | ['add']
        'the name without is does not cover such a method'       | [abstractAccessor('isOpen')]                     | ['open', 'add']       | []
        'the name without is does not show that a builder fits'  | [accessor('isOpen')]                             | ['open', 'add']       | []
        'the name without is is compared without its case'      | [accessor('isURL')]                              | ['isURL', 'url', 'add'] | ['add']
        'an accessor with the name of the method names it'      | [accessor('name')]                               | ['name', 'x']         | ['x']
        'a field without a method of its name keeps all'        | [field('name'), field('zipCode')]                | ['name', 'zip']       | []
        'an abstract accessor without a method keeps all'       | [accessor('name'), abstractAccessor('getZip')]   | ['name', 'postal']    | []
        'an abstract accessor with a method is covered'         | [abstractAccessor('name')]                       | ['name', 'addTag']    | ['addTag']
        'a derived getter needs no method'                      | [field('name'), accessor('getFullName')]         | ['name', 'x']         | ['x']
        'without a method for any of the data all are needed'   | []                                               | ['name', 'age']       | []
        'a static or transient field is no data'                | [field('name'), field('a', [Modifier.STATIC]), field('b', [Modifier.TRANSIENT])] | ['name', 'x'] | ['x']
        'an accessor that gives the builder reads nothing'      | [field('name'), givingBuilder('toBuilder')]      | ['name', 'x']         | ['x']
        'a field is no accessor'                                | [field('name'), field('cache', [Modifier.TRANSIENT])] | ['name', 'cache'] | ['cache']
        'a method without a result reads nothing'               | [field('name'), accessor('clear', TypeKind.VOID)] | ['name', 'clear']    | ['clear']
    }

    def 'the property of the accessor #name with a #result result is #property'() {
        expect:
        ExtraMethods.propertyOf(accessor(name, result), context([])) == property

        where:
        name      | result            | property
        'getName' | TypeKind.DECLARED | 'name'
        'isDone'  | TypeKind.BOOLEAN  | 'done'
        'isOpen'  | TypeKind.DECLARED | 'isOpen'
        'name'    | TypeKind.DECLARED | 'name'
    }

    def 'the accessor #name without is gives #names'() {
        expect:
        ExtraMethods.nameWithoutIs(accessor(name)).toList() == names

        where:
        name      | names
        'isOpen'  | ['open']
        'getName' | []
        'is'      | []
        'issue'   | []
    }

    // No production code calls the constructor: the holder is a namespace.
    def 'the holder cannot be constructed'() {
        def constructor = ExtraMethods.declaredConstructors.first()
        constructor.accessible = true

        when:
        constructor.newInstance()

        then:
        def error = thrown(InvocationTargetException)
        0 * _

        expect:
        error.cause instanceof UnsupportedOperationException
    }

    private static TypeUse use(final TypeKind kind) {
        TypeUse.nonNull([getKind: { kind }] as TypeMirror)
    }

    private ResolveCtx context(final List<Member> members) {
        [
                everyMember: { TypeUse type -> members.stream() },
                erasure    : { TypeUse type ->
                    type.type.is(builder.type) || type.type.is(toBuilder.type) ? erased : type
                },
                isSameType : { TypeUse a, TypeUse b -> a.type.is(b.type) },
                kind       : { TypeUse type -> type.type.kind },
                qualifiedName: { TypeUse type -> 'java.lang.String' },
        ] as ResolveCtx
    }

    private Member field(final String name, final List<Modifier> modifiers = []) {
        TestMembers.field(name, use(TypeKind.DECLARED), modifiers)
    }

    private Member accessor(
            final String name, final TypeKind result = TypeKind.DECLARED, final List<Modifier> modifiers = []) {
        TestMembers.method(name, use(result), [], modifiers)
    }

    private Member givingBuilder(final String name) {
        TestMembers.method(name, toBuilder, [], [Modifier.ABSTRACT])
    }

    private Member withParameter(final String name) {
        def type = use(TypeKind.DECLARED)
        TestMembers.method(name, type, [TestMembers.parameter('value', type)])
    }

    private Member abstractAccessor(final String name) {
        accessor(name, TypeKind.DECLARED, [Modifier.ABSTRACT])
    }
}
