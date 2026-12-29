package io.github.joke.percolate.spi

import spock.lang.Specification
import spock.lang.Tag
import java.util.stream.Stream

import javax.lang.model.element.Element
import javax.lang.model.element.ElementKind
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.type.ArrayType
import javax.lang.model.type.DeclaredType
import javax.lang.model.type.PrimitiveType
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import javax.lang.model.util.Elements
import javax.lang.model.util.Types

/**
 * {@link ResolveCtxSpec} pins the seam's higher-level default-method <b>composition</b> against a
 * {@link io.github.joke.percolate.spi.test.FakeResolveCtx} that overrides every leaf type-algebra/member-reflection
 * method structurally — so those leaf methods' own bodies (the ones that actually call {@link ResolveCtx#types()} /
 * {@link ResolveCtx#elements()}) never run there. This spec closes that gap: {@link LeafDefaultsCtx} implements only
 * the four abstract members ({@code types}/{@code elements}/{@code callableMethods}/{@code option}),
 * leaving every other {@link ResolveCtx} method as the interface's own default body, so each leaf default is
 * exercised for real against a mocked {@link Types}/{@link Elements} pair. No javac.
 */
@Tag('unit')
class ResolveCtxDefaultMethodsSpec extends Specification {

    Types types = Mock()
    Elements elements = Mock()
    ResolveCtx ctx = new LeafDefaultsCtx(types, elements)
    TypeMirror a = Mock()
    TypeMirror b = Mock()

    def 'isSameType delegates to Types.isSameType, true case'() {
        when:
        def result = ctx.isSameType(a, b)

        then:
        1 * types.isSameType(a, b) >> true
        0 * _

        expect:
        result
    }

    def 'isSameType delegates to Types.isSameType, false case'() {
        when:
        def result = ctx.isSameType(a, b)

        then:
        1 * types.isSameType(a, b) >> false
        0 * _

        expect:
        !result
    }

    def 'isAssignable delegates to Types.isAssignable, true case'() {
        when:
        def result = ctx.isAssignable(a, b)

        then:
        1 * types.isAssignable(a, b) >> true
        0 * _

        expect:
        result
    }

    def 'isAssignable delegates to Types.isAssignable, false case'() {
        when:
        def result = ctx.isAssignable(a, b)

        then:
        1 * types.isAssignable(a, b) >> false
        0 * _

        expect:
        !result
    }

    def 'erasure delegates to Types.erasure'() {
        TypeMirror erased = Mock()

        when:
        def result = ctx.erasure(a)

        then:
        1 * types.erasure(a) >> erased
        0 * _

        expect:
        result.is(erased)
    }

    def 'kind reads the raw TypeKind, without consulting Types/Elements'() {
        TypeMirror type = Mock()

        when:
        def result = ctx.kind(type)

        then:
        1 * type.kind >> TypeKind.INT
        0 * _

        expect:
        result == TypeKind.INT
    }

    def 'isPrimitive/isArray/isDeclared classify a type, without consulting Types/Elements'() {
        TypeMirror type = Mock()

        when:
        def result = ctx."$predicate"(type)

        then:
        1 * type.kind >> kind
        0 * _

        expect:
        result == expected

        where:
        predicate        | kind              | expected
        'isPrimitive'    | TypeKind.INT      | true
        'isPrimitive'    | TypeKind.DECLARED | false
        'isArray'        | TypeKind.ARRAY    | true
        'isArray'        | TypeKind.DECLARED | false
        'isDeclared'     | TypeKind.DECLARED | true
        'isDeclared'     | TypeKind.ARRAY    | false
    }

    def 'typeArgument reads the requested type argument of a declared type'() {
        TypeMirror first = Mock()
        TypeMirror second = Mock()
        DeclaredType declared = Mock()

        when:
        def results = [ctx.typeArgument(declared, 0), ctx.typeArgument(declared, 1)]

        then:
        2 * declared.kind >> TypeKind.DECLARED
        2 * declared.typeArguments >> [first, second]
        0 * _

        expect:
        results[0].is(first)
        results[1].is(second)
    }

    def 'typeArgument throws on a non-declared type, naming the offending type'() {
        TypeMirror primitive = Mock()

        when:
        ctx.typeArgument(primitive, 0)

        then:
        1 * primitive.kind >> TypeKind.INT
        def error = thrown(IllegalArgumentException)
        0 * _

        expect:
        error.message == "Not a declared type: ${primitive}"
    }

    // The bound is exclusive, so `index == size` is the boundary that separates `>=` from `>`; asserting the message
    // distinguishes this method's own refusal from the one List.get would raise a moment later on its own.
    def 'typeArgument throws on an index at or past the last type argument'() {
        TypeMirror component = Mock()
        DeclaredType declared = Mock()

        when:
        ctx.typeArgument(declared, index)

        then:
        1 * declared.kind >> TypeKind.DECLARED
        1 * declared.typeArguments >> [component]
        def error = thrown(IndexOutOfBoundsException)
        0 * _

        expect:
        error.message == "Index ${index} out of bounds for type arguments of ${declared}"

        where:
        index << [1, 5]
    }

    def 'typeArgument throws on a negative index'() {
        TypeMirror component = Mock()
        DeclaredType declared = Mock()

        when:
        ctx.typeArgument(declared, -1)

        then:
        1 * declared.kind >> TypeKind.DECLARED
        1 * declared.typeArguments >> [component]
        def error = thrown(IndexOutOfBoundsException)
        0 * _

        expect:
        error.message == "Index -1 out of bounds for type arguments of ${declared}"
    }

    def 'declaredType delegates to Types.getDeclaredType'() {
        TypeElement element = Mock()
        DeclaredType result = Mock()

        when:
        def actual = ctx.declaredType(element, a, b)

        then:
        1 * types.getDeclaredType(element, a, b) >> result
        0 * _

        expect:
        actual.is(result)
    }

    def 'arrayType delegates to Types.getArrayType'() {
        ArrayType result = Mock()

        when:
        def actual = ctx.arrayType(a)

        then:
        1 * types.getArrayType(a) >> result
        0 * _

        expect:
        actual.is(result)
    }

    def 'boxed delegates to Types.boxedClass, unwrapping the element to its type'() {
        PrimitiveType primitive = Mock()
        TypeMirror wrapperType = Mock()
        TypeElement wrapperElement = Mock()

        when:
        def actual = ctx.boxed(primitive)

        then:
        1 * types.boxedClass(primitive) >> wrapperElement
        1 * wrapperElement.asType() >> wrapperType
        0 * _

        expect:
        actual.is(wrapperType)
    }

    def 'unboxed delegates to Types.unboxedType'() {
        TypeMirror wrapper = Mock()
        PrimitiveType primitive = Mock()

        when:
        def actual = ctx.unboxed(wrapper)

        then:
        1 * types.unboxedType(wrapper) >> primitive
        0 * _

        expect:
        actual.is(primitive)
    }

    def 'primitiveType delegates to Types.getPrimitiveType'() {
        PrimitiveType result = Mock()

        when:
        def actual = ctx.primitiveType(TypeKind.LONG)

        then:
        1 * types.getPrimitiveType(TypeKind.LONG) >> result
        0 * _

        expect:
        actual.is(result)
    }

    def 'simpleName reads a declared type\'s simple element name'() {
        DeclaredType declared = Mock()
        TypeElement element = Mock()
        Name simpleName = Mock()

        when:
        def result = ctx.simpleName(declared)

        then:
        1 * declared.kind >> TypeKind.DECLARED
        1 * types.asElement(declared) >> element
        1 * element.simpleName >> simpleName
        1 * simpleName.toString() >> 'String'
        0 * _

        expect:
        result == 'String'
    }

    def 'simpleName falls back to the text form for a non-declared type'() {
        TypeMirror type = Mock()

        when:
        def result = ctx.simpleName(type)

        then:
        1 * type.kind >> TypeKind.INT
        1 * type.toString() >> 'int'
        0 * _

        expect:
        result == 'int'
    }

    def 'qualifiedName reads a declared type\'s fully-qualified element name'() {
        DeclaredType declared = Mock()
        TypeElement element = Mock()
        Name qualifiedName = Mock()

        when:
        def result = ctx.qualifiedName(declared)

        then:
        1 * declared.kind >> TypeKind.DECLARED
        1 * types.asElement(declared) >> element
        1 * element.qualifiedName >> qualifiedName
        1 * qualifiedName.toString() >> 'java.lang.String'
        0 * _

        expect:
        result == 'java.lang.String'
    }

    def 'qualifiedName falls back to the text form for a non-declared type'() {
        TypeMirror type = Mock()

        when:
        def result = ctx.qualifiedName(type)

        then:
        1 * type.kind >> TypeKind.INT
        1 * type.toString() >> 'int'
        0 * _

        expect:
        result == 'int'
    }

    def 'asTypeElement resolves the backing TypeElement of a declared type'() {
        DeclaredType declared = Mock()
        TypeElement element = Mock()

        when:
        def result = ctx.asTypeElement(declared)

        then:
        1 * declared.kind >> TypeKind.DECLARED
        1 * types.asElement(declared) >> element
        0 * _

        expect:
        result.present
        result.get().is(element)
    }

    def 'asTypeElement is empty when the declared element is not a TypeElement'() {
        DeclaredType declared = Mock()
        Element nonTypeElement = Mock()

        when:
        def result = ctx.asTypeElement(declared)

        then:
        1 * declared.kind >> TypeKind.DECLARED
        1 * types.asElement(declared) >> nonTypeElement
        0 * _

        expect:
        !result.present
    }

    def 'asTypeElement is empty for a non-declared type, without consulting Types'() {
        TypeMirror type = Mock()

        when:
        def result = ctx.asTypeElement(type)

        then:
        1 * type.kind >> TypeKind.INT
        0 * _

        expect:
        !result.present
    }

    def 'typeElementNamed delegates to Elements.getTypeElement'() {
        TypeElement element = Mock()

        when:
        def result = ctx.typeElementNamed('java.lang.String')

        then:
        1 * elements.getTypeElement('java.lang.String') >> element
        0 * _

        expect:
        result.is(element)
    }

    def 'isEnum is true when the backing element is an enum declaration'() {
        DeclaredType declared = Mock()
        TypeElement element = Mock()

        when:
        def result = ctx.isEnum(declared)

        then:
        1 * declared.kind >> TypeKind.DECLARED
        1 * types.asElement(declared) >> element
        1 * element.kind >> ElementKind.ENUM
        0 * _

        expect:
        result
    }

    def 'isEnum is false when the backing element is a class'() {
        DeclaredType declared = Mock()
        TypeElement element = Mock()

        when:
        def result = ctx.isEnum(declared)

        then:
        1 * declared.kind >> TypeKind.DECLARED
        1 * types.asElement(declared) >> element
        1 * element.kind >> ElementKind.CLASS
        0 * _

        expect:
        !result
    }

    // The orElse arm: a type with no backing element is not an enum, and asking must not consult Types/Elements.
    def 'isEnum is false when the type has no backing element'() {
        TypeMirror type = Mock()

        when:
        def result = ctx.isEnum(type)

        then:
        1 * type.kind >> TypeKind.INT
        0 * _

        expect:
        !result
    }

    def 'isType is false for a non-declared type, without asking for the named element'() {
        TypeMirror type = Mock()

        when:
        def result = ctx.isType(type, 'java.util.List')

        then:
        1 * type.kind >> TypeKind.INT
        0 * _

        expect:
        !result
    }

    def 'isType is false when the named type is absent from the compile classpath'() {
        DeclaredType declared = Mock()

        when:
        def result = ctx.isType(declared, 'java.util.List')

        then:
        1 * declared.kind >> TypeKind.DECLARED
        1 * elements.getTypeElement('java.util.List') >> null
        0 * _

        expect:
        !result
    }

    // Both sides are erased before comparison, so List<String> answers isType('java.util.List'). The strict
    // interaction pins that: an unerased operand reaching isSameType is a different call than the one declared.
    def 'isType compares the erasure of the type against the erasure of the named type'() {
        DeclaredType declared = Mock()
        TypeMirror namedType = Mock()
        TypeElement named = Mock()
        TypeMirror erasedDeclared = Mock()
        TypeMirror erasedNamed = Mock()

        when:
        def result = ctx.isType(declared, 'java.util.List')

        then:
        1 * declared.kind >> TypeKind.DECLARED
        1 * elements.getTypeElement('java.util.List') >> named
        1 * named.asType() >> namedType
        1 * types.erasure(declared) >> erasedDeclared
        1 * types.erasure(namedType) >> erasedNamed
        1 * types.isSameType(erasedDeclared, erasedNamed) >> same
        0 * _

        expect:
        result == same

        where:
        same << [true, false]
    }

    def 'isAssignableToNamed is false for a non-declared type, without asking for the named element'() {
        TypeMirror type = Mock()

        when:
        def result = ctx.isAssignableToNamed(type, 'java.lang.Iterable')

        then:
        1 * type.kind >> TypeKind.INT
        0 * _

        expect:
        !result
    }

    def 'isAssignableToNamed is false when the named type is absent from the compile classpath'() {
        DeclaredType declared = Mock()

        when:
        def result = ctx.isAssignableToNamed(declared, 'java.lang.Iterable')

        then:
        1 * declared.kind >> TypeKind.DECLARED
        1 * elements.getTypeElement('java.lang.Iterable') >> null
        0 * _

        expect:
        !result
    }

    def 'isAssignableToNamed asks Types.isAssignable about the two erasures'() {
        DeclaredType declared = Mock()
        TypeMirror namedType = Mock()
        TypeElement named = Mock()
        TypeMirror erasedDeclared = Mock()
        TypeMirror erasedNamed = Mock()

        when:
        def result = ctx.isAssignableToNamed(declared, 'java.lang.Iterable')

        then:
        1 * declared.kind >> TypeKind.DECLARED
        1 * elements.getTypeElement('java.lang.Iterable') >> named
        1 * named.asType() >> namedType
        1 * types.erasure(declared) >> erasedDeclared
        1 * types.erasure(namedType) >> erasedNamed
        1 * types.isAssignable(erasedDeclared, erasedNamed) >> assignable
        0 * _

        expect:
        result == assignable

        where:
        assignable << [true, false]
    }

    def 'containerOf gives no view of a type without type arguments, and asks no container'() {
        ctx.containers.add(Mock(Container))

        when:
        def result = ctx.containerOf(TypeUse.nonNull(a))

        then:
        0 * _

        expect:
        result.empty
    }

    def 'containerOf gives the view of the first container that is the type itself'() {
        Container other = Mock()
        Container matching = Mock()
        LeafDefaultsCtx spy = Spy(constructorArgs: [types, elements])
        spy.containers.addAll([other, matching])
        def use = TypeUse.nonNull(a, TypeUse.nonNull(b))

        when:
        def result = spy.containerOf(use)

        then:
        1 * spy.containers() >> [other, matching]
        1 * spy.isContainer(a, other) >> false
        1 * spy.isContainer(a, matching) >> true
        1 * spy._
        0 * _

        expect:
        result.get().container.is(matching)
        result.get().type == use
    }

    def 'a type is a container by its type name: #name'() {
        Container container = Mock()
        LeafDefaultsCtx spy = Spy(constructorArgs: [types, elements])

        when:
        def result = spy.isContainer(a, container)

        then:
        1 * container.typeName() >> name
        arrayAsked * spy.isArray(a) >> true
        typeAsked * spy.isType(a, name) >> true
        1 * spy._
        0 * _

        expect:
        result

        where:
        name             | arrayAsked | typeAsked
        Container.ARRAY  | 1          | 0
        'java.util.List' | 0          | 1
    }

    def 'the declaration of a container is that of its type name, and arrays have none'() {
        Container arrays = Mock()
        Container list = Mock()
        TypeElement declaration = Mock()
        LeafDefaultsCtx spy = Spy(constructorArgs: [types, elements])

        when:
        def none = spy.declarationOf(arrays)
        def found = spy.declarationOf(list)

        then:
        1 * arrays.typeName() >> Container.ARRAY
        1 * list.typeName() >> 'java.util.List'
        1 * spy.typeElementNamed('java.util.List') >> declaration
        2 * spy.declarationOf(_ as Container)
        0 * _

        expect:
        none.empty
        found == Optional.of(declaration)
    }

    def 'viewOf gives the view of the supertype that a container matches'() {
        Container container = Mock()
        ctx.containers.add(container)
        TypeElement erasure = Mock()
        def use = TypeUse.nonNull(a)
        def supertype = TypeUse.nonNull(b, TypeUse.nonNull(a))
        LeafDefaultsCtx spy = Spy(constructorArgs: [types, elements])
        spy.containers.add(container)

        when:
        def result = spy.viewOf(use)

        then:
        1 * spy.containerOf(use) >> Optional.empty()
        1 * spy.declarationOf(container) >> Optional.of(erasure)
        1 * spy.asSuper(use, erasure) >> Optional.of(supertype)
        1 * spy.containers() >> [container]
        1 * spy._
        0 * _

        expect:
        result.get().type == supertype
    }

    def 'viewOf gives no view of a type whose supertype has no type argument, such as a raw one'() {
        Container container = Mock()
        TypeElement erasure = Mock()
        def use = TypeUse.nonNull(a)
        LeafDefaultsCtx spy = Spy(constructorArgs: [types, elements])

        when:
        def result = spy.viewOf(use)

        then:
        1 * spy.containerOf(use) >> Optional.empty()
        1 * spy.declarationOf(container) >> Optional.of(erasure)
        1 * spy.asSuper(use, erasure) >> Optional.of(TypeUse.nonNull(b))
        1 * spy.containers() >> [container]
        1 * spy._
        0 * _

        expect:
        result.empty
    }

    def 'the forms of a type are those that match it: #matching of two'() {
        TextForm first = Mock()
        TextForm second = Mock()
        LeafDefaultsCtx spy = Spy(constructorArgs: [types, elements])

        when:
        def result = spy.textFormsOf(a)

        then:
        1 * spy.textForms() >> [first, second]
        1 * first.matches(a, spy) >> (matching > 0)
        1 * second.matches(a, spy) >> (matching > 1)
        1 * spy._
        0 * _

        expect:
        result == [first, second].take(matching)

        where:
        matching << [0, 1, 2]
    }

    /** Implements only the abstract {@link ResolveCtx} members, leaving every other method as the real default. */
    private static class LeafDefaultsCtx implements ResolveCtx {
        private final Types typesDelegate
        private final Elements elementsDelegate
        final List<Container> containers = []

        LeafDefaultsCtx(final Types types, final Elements elements) {
            this.typesDelegate = types
            this.elementsDelegate = elements
        }

        @Override
        Types types() {
            typesDelegate
        }

        @Override
        Elements elements() {
            elementsDelegate
        }

        @Override
        CallableMethods callableMethods() {
            null
        }

        @Override
        List<Container> containers() {
            containers
        }

        @Override
        List<TextForm> textForms() {
            []
        }

        @Override
        TypeUse typeUse(final TypeMirror type, final Element declaration) {
            null
        }

        @Override
        boolean fits(final TypeUse value, final TypeUse demanded) {
            false
        }

        @Override
        boolean isAssignable(final TypeUse value, final TypeUse demanded) {
            false
        }

        @Override
        Optional<TypeUse> asSuper(final TypeUse use, final TypeElement supertype) {
            Optional.empty()
        }

        @Override
        Stream<Member> members(final TypeUse type) {
            Stream.empty()
        }

        @Override
        Stream<Member> everyMember(final TypeUse type) {
            Stream.empty()
        }

        @Override
        Optional<String> option(final String key) {
            Optional.empty()
        }
    }

    def 'without an answer of the compiler, no type permits a subtype and each type can be named'() {
        TypeMirror type = Mock()

        when:
        def permitted = ctx.permittedSubtypes(type)
        def nameable = ctx.isNameable(type)

        then:
        0 * _

        expect:
        permitted == []
        nameable
    }
}
