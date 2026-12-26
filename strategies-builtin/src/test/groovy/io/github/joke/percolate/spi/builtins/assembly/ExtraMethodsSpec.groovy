package io.github.joke.percolate.spi.builtins.assembly

import io.github.joke.percolate.spi.ResolveCtx
import spock.lang.Shared
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ElementKind
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Modifier
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import java.lang.reflect.InvocationTargetException

/** The methods of a builder that are no property of the class that it builds. */
@Tag('unit')
class ExtraMethodsSpec extends Specification {

    @Shared TypeMirror builderType = type(TypeKind.DECLARED)
    @Shared TypeMirror toBuilderType = type(TypeKind.DECLARED)
    @Shared TypeMirror erasedBuilderType = type(TypeKind.DECLARED)
    TypeElement builder = [asType: { builderType }] as TypeElement

    def '#title'() {
        def target = classOf(members)

        expect:
        ExtraMethods.of(target, builder, methods, context()) == extras as Set

        where:
        title                                                   | members                                          | methods                | extras
        'a method beside a field that is covered is extra'      | [field('tags')]                                  | ['tag', 'tags']        | ['tag']
        'names of fields are compared without their case'       | [field('URL')]                                   | ['url', 'add']         | ['add']
        'names of methods are compared without their case'      | [field('url')]                                   | ['URL', 'add']         | ['add']
        'names of abstract accessors are compared without case' | [abstractAccessor('getURL')]                     | ['url', 'add']         | ['add']
        'a static method reads nothing'                         | [field('name'), accessor('x', TypeKind.DECLARED, false, [Modifier.STATIC])] | ['name', 'x'] | ['x']
        'a method with a parameter reads nothing'               | [field('name'), withParameter('x')]              | ['name', 'x']          | ['x']
        'a getter names a property'                             | [accessor('getName'), accessor('isDone')]        | ['name', 'done', 'x']  | ['x']
        'an accessor with the name of the method names it'      | [accessor('name')]                               | ['name', 'x']          | ['x']
        'a field without a method of its name keeps all'        | [field('name'), field('zipCode')]                | ['name', 'zip']        | []
        'an abstract accessor without a method keeps all'       | [accessor('name'), abstractAccessor('getZip')]   | ['name', 'postal']     | []
        'an abstract accessor with a method is covered'         | [abstractAccessor('name')]                       | ['name', 'addTag']     | ['addTag']
        'a derived getter needs no method'                      | [field('name'), accessor('getFullName')]         | ['name', 'x']          | ['x']
        'without a method for any of the data all are needed'   | []                                               | ['name', 'age']        | []
        'a static or transient field is no data'                | [field('name'), field('a', Modifier.STATIC), field('b', Modifier.TRANSIENT)] | ['name', 'x'] | ['x']
        'an accessor that gives the builder reads nothing'      | [field('name'), accessor('toBuilder', TypeKind.DECLARED, true, [Modifier.ABSTRACT])] | ['name', 'x'] | ['x']
        'a method without a result reads nothing'               | [field('name'), accessor('clear', TypeKind.VOID)] | ['name', 'clear']     | ['clear']
    }

    def 'the fields of each superclass are data too'() {
        def parent = classOf([field('id')])
        def child = classOf([field('name')], parent)

        expect:
        ExtraMethods.fields(child, context()).toList() == ['name', 'id']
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

    private static TypeElement classOf(final List members, final TypeElement parent = null) {
        def own = new Parent(superclass: parent)
        [getEnclosedElements: { members }, asType: { own }] as TypeElement
    }

    private static VariableElement field(final String name, final Modifier... modifiers) {
        [getKind      : { ElementKind.FIELD },
         getSimpleName: { nameOf(name) },
         getModifiers : { modifiers as Set }] as VariableElement
    }

    private static TypeMirror type(final TypeKind kind) {
        [getKind: { kind }] as TypeMirror
    }

    private static Name nameOf(final String value) {
        [toString: { value }] as Name
    }

    private ResolveCtx context() {
        [
                membersOf    : { TypeElement element -> element.enclosedElements.stream() },
                superclassOf : { TypeMirror mirror -> new Parent(element: mirror.superclass) },
                asTypeElement: { TypeMirror mirror -> Optional.ofNullable(mirror instanceof Parent ? mirror.element : null) },
                isField      : { member -> member.kind == ElementKind.FIELD },
                isMethod     : { member -> member.kind == ElementKind.METHOD },
                isStatic     : { member -> member.modifiers.contains(Modifier.STATIC) },
                erasure      : { TypeMirror mirror ->
                    mirror.is(builderType) || mirror.is(toBuilderType) ? erasedBuilderType : mirror
                },
                isSameType   : { TypeMirror a, TypeMirror b -> a.is(b) },
        ] as ResolveCtx
    }

    private ExecutableElement accessor(
            final String name,
            final TypeKind result = TypeKind.DECLARED,
            final boolean givesBuilder = false,
            final List<Modifier> modifiers = []) {
        def returned = givesBuilder ? toBuilderType : type(result)
        [getKind      : { ElementKind.METHOD },
         getSimpleName: { nameOf(name) },
         getModifiers : { modifiers as Set },
         getParameters: { [] },
         getReturnType: { returned }] as ExecutableElement
    }

    private ExecutableElement withParameter(final String name) {
        def returned = type(TypeKind.DECLARED)
        def parameters = [Mock(VariableElement)]
        [getKind      : { ElementKind.METHOD },
         getSimpleName: { nameOf(name) },
         getModifiers : { [] as Set },
         getParameters: { parameters },
         getReturnType: { returned }] as ExecutableElement
    }

    private ExecutableElement abstractAccessor(final String name) {
        accessor(name, TypeKind.DECLARED, false, [Modifier.ABSTRACT])
    }

    // Stands for the type of a class, so that its superclass can be asked for.
    private static final class Parent implements TypeMirror {
        TypeElement element
        TypeElement superclass

        @Override
        TypeKind getKind() {
            TypeKind.DECLARED
        }

        @Override
        <R, P> R accept(final javax.lang.model.type.TypeVisitor<R, P> visitor, final P argument) {
            null
        }

        @Override
        List getAnnotationMirrors() {
            []
        }

        @Override
        <A extends java.lang.annotation.Annotation> A getAnnotation(final Class<A> type) {
            null
        }

        @Override
        <A extends java.lang.annotation.Annotation> A[] getAnnotationsByType(final Class<A> type) {
            null
        }
    }
}
