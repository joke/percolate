package io.github.joke.percolate.spi.builtins

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.spi.Member
import io.github.joke.percolate.spi.TypeUse

import javax.lang.model.element.Element
import javax.lang.model.element.Modifier
import javax.lang.model.element.Name
import javax.lang.model.element.PackageElement
import javax.lang.model.element.TypeElement
import javax.lang.model.type.DeclaredType
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror

/** Members as the query gives them, for the specs of the strategies that read them. */
final class TestMembers {

    static Member method(
            String name, TypeUse type, List<Member.Parameter> parameters = [], Collection<Modifier> modifiers = [],
            boolean inherited = false, Element element = stub()) {
        new Member(Member.Kind.METHOD, name, type, parameters, [], modifiers as Set, inherited, element)
    }

    /** A static method that declares its own type variables, as a builder factory of a generic class does. */
    static Member factory(String name, TypeUse type, List<TypeMirror> typeVariables, boolean inherited = false) {
        new Member(Member.Kind.METHOD, name, type, [], typeVariables, [Modifier.STATIC] as Set, inherited, stub())
    }

    static Member field(String name, TypeUse type, Collection<Modifier> modifiers = []) {
        new Member(Member.Kind.FIELD, name, type, [], [], modifiers as Set, false, stub())
    }

    static Member constructor(TypeUse type, List<Member.Parameter> parameters = []) {
        new Member(Member.Kind.CONSTRUCTOR, '<init>', type, parameters, [], [] as Set, false, stub())
    }

    static Member constant(String name, TypeUse type) {
        new Member(Member.Kind.ENUM_CONSTANT, name, type, [], [], [] as Set, false, stub())
    }

    static Member.Parameter parameter(String name, TypeUse type) {
        new Member.Parameter(name, type)
    }

    /** A declared type without type arguments that JavaPoet and the labels can name. */
    static DeclaredType declaredType(String pkg, String name) {
        def typeName = ClassName.get(pkg, name)
        def qualified = "${pkg}.${name}".toString()
        def declaration = [getSimpleName: { simpleName(name) }, toString: { qualified }] as TypeElement
        [asElement: { declaration }, getKind: { TypeKind.DECLARED }, toString: { qualified },
         getTypeArguments: { [] }, getEnclosingType: { null }, getAnnotationMirrors: { [] },
         accept: { visitor, argument -> typeName }] as DeclaredType
    }

    /** A class element that JavaPoet can name. */
    static TypeElement classElement(String pkg, String name, List typeParameters = []) {
        def enclosing = [accept: { visitor, argument -> ClassName.get(pkg, name) }] as PackageElement
        [getSimpleName: { simpleName(name) }, getEnclosingElement: { enclosing },
         getQualifiedName: { simpleName("${pkg}.${name}".toString()) },
         getTypeParameters: { typeParameters }] as TypeElement
    }

    static Name simpleName(String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }

    private static Element stub() {
        [:] as Element
    }
}
