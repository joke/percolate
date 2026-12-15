package io.github.joke.percolate.spi

import io.github.joke.percolate.spi.test.FakeName
import io.github.joke.percolate.spi.test.FakeResolveCtx
import io.github.joke.percolate.spi.test.FakeType
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.element.ElementKind
import javax.lang.model.element.Modifier
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror

/**
 * Pins the {@link ResolveCtx} type-query seam's own default-method composition (change {@code type-query-seam}):
 * {@code isType}/{@code isList}/{@code isCollection}/{@code isEnum}/{@code membersOf}-consumers and the rest are
 * real production logic, not just pass-through — this is the one spec that exercises them directly rather than
 * stubbing them away. Driven by a {@link FakeResolveCtx} over {@link FakeType}: the ~13 leaf type-algebra and
 * member-reflection methods are answered structurally (never by a compiler), while the higher-level defaults under
 * test run for real. No javac, no shared static substrate.
 */
@Tag('unit')
class ResolveCtxSpec extends Specification {

    TypeElement stringElement = standIn(TypeElement, [getSimpleName: { -> new FakeName('String') },
                                                      getQualifiedName: { -> new FakeName('java.lang.String') },
                                                      getKind: { -> ElementKind.CLASS },
                                                      getSuperclass: { -> objectType }])
    TypeElement integerElement = standIn(TypeElement, [asType: { -> INTEGER }])
    TypeElement listElement = standIn(TypeElement, [asType: { -> FakeType.declared(listElement) }])
    TypeElement setElement = standIn(TypeElement, [asType: { -> FakeType.declared(setElement) }])
    TypeElement streamElement = standIn(TypeElement, [asType: { -> FakeType.declared(streamElement) }])
    TypeElement optionalElement = standIn(TypeElement, [asType: { -> FakeType.declared(optionalElement) }])
    TypeElement collectionElement = standIn(TypeElement, [asType: { -> FakeType.declared(collectionElement) }])
    TypeElement iterableElement = standIn(TypeElement, [asType: { -> FakeType.declared(iterableElement) }])
    TypeElement objectElement = standIn(TypeElement, [getSuperclass: { -> FakeType.marker(TypeKind.NONE) }])
    TypeElement memberFixtureBaseElement = standIn(TypeElement, [:])
    TypeElement memberFixtureElement = standIn(TypeElement, [getSuperclass: { -> memberFixtureBase }])
    TypeElement dayOfWeekElement = standIn(TypeElement, [getKind: { -> ElementKind.ENUM }])

    Element fieldMember = member('field', ElementKind.FIELD, [])
    Element privateFieldMember = member('privateField', ElementKind.FIELD, [Modifier.PRIVATE])
    Element staticFieldMember = member('staticField', ElementKind.FIELD, [Modifier.STATIC])
    Element methodMember = member('method', ElementKind.METHOD, [])
    Element toStringMember = member('toString', ElementKind.METHOD, [])
    Element ctorMember = standIn(Element, [getKind: { -> ElementKind.CONSTRUCTOR }, getModifiers: { -> [] as Set }])

    FakeResolveCtx ctx = new FakeResolveCtx().tap {
        named('java.lang.String', stringElement)
        named('java.lang.Integer', integerElement)
        named('java.util.List', listElement)
        named('java.util.Set', setElement)
        named('java.util.stream.Stream', streamElement)
        named('java.util.Optional', optionalElement)
        named('java.util.Collection', collectionElement)
        named('java.lang.Iterable', iterableElement)
        assignable(FakeType.declared(listElement), FakeType.declared(collectionElement))
        assignable(FakeType.declared(listElement), FakeType.declared(iterableElement))
        members(memberFixtureElement,
                [fieldMember, privateFieldMember, staticFieldMember, methodMember, toStringMember, ctorMember])
    }

    TypeMirror STRING = FakeType.declared(stringElement)
    TypeMirror INT = FakeType.marker(TypeKind.INT)
    TypeMirror INTEGER = FakeType.declared(integerElement)
    TypeMirror stringArray = FakeType.array(STRING)
    TypeMirror listOfString = FakeType.declared(listElement, STRING)
    TypeMirror listOfInteger = FakeType.declared(listElement, INTEGER)
    TypeMirror setOfString = FakeType.declared(setElement, STRING)
    TypeMirror streamOfString = FakeType.declared(streamElement, STRING)
    TypeMirror optionalOfString = FakeType.declared(optionalElement, STRING)
    TypeMirror memberFixture = FakeType.declared(memberFixtureElement)
    TypeMirror memberFixtureBase = FakeType.declared(memberFixtureBaseElement)
    TypeMirror objectType = FakeType.declared(objectElement)
    TypeMirror dayOfWeek = FakeType.declared(dayOfWeekElement)

    def 'isSameType and isAssignable delegate to Types'() {
        when:
        def sameString = ctx.isSameType(STRING, STRING)
        def differentTypes = ctx.isSameType(STRING, INT)
        def assignableList = ctx.isAssignable(listOfString, listOfString)
        def unassignable = ctx.isAssignable(STRING, INT)

        then:
        0 * _

        expect:
        verifyAll {
            sameString
            !differentTypes
            assignableList
            !unassignable
        }
    }

    def 'erasure returns the raw type of a generic declaration'() {
        when:
        def erasedMatch = ctx.isSameType(ctx.erasure(listOfString), ctx.erasure(listOfInteger))

        then:
        0 * _

        expect:
        erasedMatch
    }

    def 'kind reads the TypeKind of a type'() {
        when:
        def intKind = ctx.kind(INT)
        def stringKind = ctx.kind(STRING)

        then:
        0 * _

        expect:
        intKind == TypeKind.INT
        stringKind == TypeKind.DECLARED
    }

    def 'isPrimitive/isArray/isDeclared/isTypeVariable classify a type'() {
        when:
        def primitiveInt = ctx.isPrimitive(INT)
        def primitiveString = ctx.isPrimitive(STRING)
        def arrayOfString = ctx.isArray(stringArray)
        def arrayString = ctx.isArray(STRING)
        def declaredString = ctx.isDeclared(STRING)
        def declaredInt = ctx.isDeclared(INT)
        def typeVariableString = ctx.isTypeVariable(STRING)

        then:
        0 * _

        expect:
        verifyAll {
            primitiveInt
            !primitiveString
            arrayOfString
            !arrayString
            declaredString
            !declaredInt
            !typeVariableString
        }
    }

    def 'typeArgument/typeArgumentCount read the generic arguments of a declared type'() {
        when:
        def argument = ctx.typeArgument(listOfString, 0)
        def argumentCount = ctx.typeArgumentCount(listOfString)

        then:
        0 * _

        expect:
        ctx.isSameType(argument, STRING)
        argumentCount == 1
    }

    def 'typeArgument throws on a non-declared type, naming the offending type'() {
        when:
        ctx.typeArgument(INT, 0)

        then:
        def error = thrown(IllegalArgumentException)
        0 * _

        expect:
        error.message == "Not a declared type: ${INT}"
    }

    def 'typeArgumentCount throws on a non-declared type, naming the offending type'() {
        when:
        ctx.typeArgumentCount(INT)

        then:
        def error = thrown(IllegalArgumentException)
        0 * _

        expect:
        error.message == "Not a declared type: ${INT}"
    }

    def 'typeArgument throws on an out-of-bounds index'() {
        when:
        ctx.typeArgument(listOfString, 5)

        then:
        def error = thrown(IndexOutOfBoundsException)
        0 * _

        expect:
        error.message == "Index 5 out of bounds for type arguments of ${listOfString}"
    }

    def 'arrayComponent reads the element type of an array'() {
        when:
        def component = ctx.arrayComponent(stringArray)

        then:
        0 * _

        expect:
        ctx.isSameType(component, STRING)
    }

    def 'arrayComponent throws on a non-array type, naming the offending type'() {
        when:
        ctx.arrayComponent(STRING)

        then:
        def error = thrown(IllegalArgumentException)
        0 * _

        expect:
        error.message == "Not an array type: ${STRING}"
    }

    def 'declaredType/arrayType construct a concrete type over an element/component'() {
        when:
        def declared = ctx.declaredType(listElement, STRING)
        def array = ctx.arrayType(STRING)

        then:
        0 * _

        expect:
        ctx.isSameType(declared, listOfString)
        ctx.isSameType(array, stringArray)
    }

    def 'boxed/unboxed convert between a primitive and its wrapper'() {
        when:
        def wrapper = ctx.boxed(INT)
        def primitive = ctx.unboxed(INTEGER)

        then:
        0 * _

        expect:
        ctx.isSameType(wrapper, INTEGER)
        ctx.isSameType(primitive, INT)
    }

    def 'primitiveType builds the primitive mirror for a TypeKind'() {
        when:
        def primitive = ctx.primitiveType(TypeKind.INT)

        then:
        0 * _

        expect:
        ctx.isSameType(primitive, INT)
    }

    def 'simpleName reads a declared type\'s simple name, else its text form'() {
        when:
        def declaredName = ctx.simpleName(STRING)
        def primitiveName = ctx.simpleName(INT)

        then:
        0 * _

        expect:
        declaredName == 'String'
        primitiveName == 'int'
    }

    def 'qualifiedName reads a declared type\'s fully-qualified name, else its text form'() {
        when:
        def declaredName = ctx.qualifiedName(STRING)
        def primitiveName = ctx.qualifiedName(INT)

        then:
        0 * _

        expect:
        declaredName == 'java.lang.String'
        primitiveName == 'int'
    }

    def 'asTypeElement resolves the backing element of a declared type, and is empty otherwise'() {
        when:
        def resolved = ctx.asTypeElement(STRING)
        def unresolved = ctx.asTypeElement(INT)

        then:
        0 * _

        expect:
        resolved.present
        !unresolved.present
    }

    def 'typeElementNamed resolves a type by FQN, or null when unresolvable'() {
        when:
        def found = ctx.typeElementNamed('java.lang.String')
        def missing = ctx.typeElementNamed('not.a.real.Type')

        then:
        0 * _

        expect:
        found != null
        missing == null
    }

    def 'superclassOf reads the direct superclass, and NONE when there is none'() {
        when:
        def superOfMember = ctx.superclassOf(memberFixture)
        def superOfString = ctx.superclassOf(STRING)
        def superOfObject = ctx.superclassOf(objectType)

        then:
        0 * _

        expect:
        ctx.isSameType(superOfMember, memberFixtureBase)
        superOfString.kind != TypeKind.NONE
        superOfObject.kind == TypeKind.NONE
    }

    def 'isList/isSet/isOptional/isStream/isCollection/isIterable classify container kinds'() {
        when:
        def list = ctx.isList(listOfString)
        def notList = ctx.isList(STRING)
        def set = ctx.isSet(setOfString)
        def notSet = ctx.isSet(STRING)
        def optional = ctx.isOptional(optionalOfString)
        def notOptional = ctx.isOptional(STRING)
        def stream = ctx.isStream(streamOfString)
        def notStream = ctx.isStream(STRING)
        def collection = ctx.isCollection(listOfString)
        def notCollection = ctx.isCollection(STRING)
        def iterable = ctx.isIterable(listOfString)
        def notIterable = ctx.isIterable(STRING)

        then:
        0 * _

        expect:
        verifyAll {
            list
            !notList
            set
            !notSet
            optional
            !notOptional
            stream
            !notStream
            collection
            !notCollection
            iterable
            !notIterable
        }
    }

    def 'isType classifies a type by its fully-qualified name'() {
        when:
        def listNamed = ctx.isType(listOfString, 'java.util.List')
        def intNotList = ctx.isType(INT, 'java.util.List')
        def unresolvable = ctx.isType(listOfString, 'not.a.real.Type')

        then:
        0 * _

        expect:
        verifyAll {
            listNamed
            !intNotList
            !unresolvable
        }
    }

    def 'isEnum recognises an enum declaration and rejects others'() {
        when:
        def enumResult = ctx.isEnum(dayOfWeek)
        def stringResult = ctx.isEnum(STRING)

        then:
        0 * _

        expect:
        enumResult
        !stringResult
    }

    def 'isReferenceType accepts declared/array/type-variable kinds and rejects primitives'() {
        TypeMirror typeVariable = FakeType.marker(TypeKind.TYPEVAR)

        when:
        def declaredReference = ctx.isReferenceType(STRING)
        def arrayReference = ctx.isReferenceType(stringArray)
        def typeVariableReference = ctx.isReferenceType(typeVariable)
        def primitiveReference = ctx.isReferenceType(INT)

        then:
        0 * _

        expect:
        verifyAll {
            declaredReference
            arrayReference
            typeVariableReference
            !primitiveReference
        }
    }

    def 'membersOf lists a type\'s members, including inherited ones'() {
        when:
        def members = ctx.membersOf(memberFixtureElement).toList()

        then:
        0 * _

        expect:
        members.any { it.simpleName.contentEquals('field') }
        members.any { it.simpleName.contentEquals('toString') }
    }

    def 'isField/isMethod/isConstructor/isPrivate/isStatic classify a member'() {
        when:
        def field = ctx.isField(fieldMember)
        def methodIsField = ctx.isField(methodMember)
        def method = ctx.isMethod(methodMember)
        def fieldIsMethod = ctx.isMethod(fieldMember)
        def constructor = ctx.isConstructor(ctorMember)
        def fieldIsConstructor = ctx.isConstructor(fieldMember)
        def privateMember = ctx.isPrivate(privateFieldMember)
        def fieldIsPrivate = ctx.isPrivate(fieldMember)
        def staticMember = ctx.isStatic(staticFieldMember)
        def fieldIsStatic = ctx.isStatic(fieldMember)

        then:
        0 * _

        expect:
        verifyAll {
            field
            !methodIsField
            method
            !fieldIsMethod
            constructor
            !fieldIsConstructor
            privateMember
            !fieldIsPrivate
            staticMember
            !fieldIsStatic
        }
    }

    /** A coerced stand-in: only the members listed are answered; the fake seam compares these by identity. */
    private static <T> T standIn(final Class<T> type, final Map<String, Closure> members) {
        members.asType(type)
    }

    private static Element member(final String name, final ElementKind kind, final List<Modifier> modifiers) {
        standIn(Element, [getSimpleName: { -> new FakeName(name) }, getKind: { -> kind }, getModifiers: { -> modifiers as Set }])
    }
}
