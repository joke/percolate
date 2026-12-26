package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.CallableMethods
import io.github.joke.percolate.spi.Container
import io.github.joke.percolate.processor.nullability.NullabilityResolver
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import javax.lang.model.util.Elements
import javax.lang.model.util.Types
import java.util.function.Consumer

/**
 * {@link CompileResolveCtx} unit-tested mock-only: it hands back the injected javac utilities and callable methods
 * as-is, and answers the raw option lookup from the option map, empty when the key is absent. The use of a type at its declaration is
 * the answer of the resolver.
 */
@Tag('unit')
class CompileResolveCtxSpec extends Specification {

    Elements elements = Mock()
    Types types = Mock()
    CallableMethods callableMethods = Mock()
    NullabilityResolver resolver = Mock()
    Consumer<TypeElement> incomplete = Mock()

    @Subject
    CompileResolveCtx ctx = new CompileResolveCtx(elements, types, callableMethods, ['percolate.zone': 'UTC'], resolver, [], incomplete)

    def 'exposes the injected types, elements and callable methods unchanged'() {
        when:
        def resolvedTypes = ctx.types()
        def resolvedElements = ctx.elements()
        def resolvedCallables = ctx.callableMethods()

        then:
        0 * _

        expect:
        resolvedTypes.is(types)
        resolvedElements.is(elements)
        resolvedCallables.is(callableMethods)
    }

    def 'the containers are the injected ones'() {
        Container container = Mock()
        def with = new CompileResolveCtx(elements, types, null, [:], resolver, [container], incomplete)

        when:
        def containers = with.containers()

        then:
        0 * _

        expect:
        containers == [container]
    }

    def 'callable methods are absent when none were injected'() {
        def bare = new CompileResolveCtx(elements, types, null, [:], resolver, [], incomplete)

        when:
        def resolved = bare.callableMethods()

        then:
        0 * _

        expect:
        resolved == null
    }

    def 'option returns the raw value when present and is empty when absent'() {
        when:
        def zone = ctx.option('percolate.zone')
        def missing = ctx.option('percolate.missing')

        then:
        0 * _

        expect:
        zone == Optional.of('UTC')
        missing.empty
    }

    def 'typeUse is the answer of the resolver for the type at its declaration'() {
        TypeMirror type = Mock()
        Element declaration = Mock()
        def use = TypeUse.nullable(type)

        when:
        def answer = ctx.typeUse(type, declaration)

        then:
        1 * resolver.resolve(type, declaration) >> use
        0 * _

        expect:
        answer.is(use)
    }

    def 'a value fits if its type is a subtype and its nullness fits: #expected'() {
        TypeMirror type = Mock()
        TypeMirror demandedType = Mock()

        when:
        def answer = ctx.fits(new TypeUse(type, nullness, []), TypeUse.nonNull(demandedType))

        then:
        1 * type.kind >> TypeKind.DECLARED
        1 * demandedType.kind >> TypeKind.DECLARED
        1 * types.isSubtype(type, demandedType) >> subtype
        0 * _

        expect:
        answer == expected

        where:
        nullness             | subtype | expected
        Nullability.NON_NULL | true    | true
        Nullability.NULLABLE | true    | false
        Nullability.NON_NULL | false   | false
    }

    def 'a primitive type is a subtype only of itself: #kind and #demandedKind'() {
        TypeMirror type = Mock()
        TypeMirror demandedType = Mock()

        when:
        def answer = ctx.isSubtype(type, demandedType)

        then:
        1 * type.kind >> kind
        (0..1) * demandedType.kind >> demandedKind
        1 * types.isSameType(type, demandedType) >> same
        0 * _

        expect:
        answer == same

        where:
        kind              | demandedKind      | same
        TypeKind.INT      | TypeKind.INT      | true
        TypeKind.INT      | TypeKind.LONG     | false
        TypeKind.DECLARED | TypeKind.INT      | false
        TypeKind.INT      | TypeKind.DECLARED | false
    }

    def 'a value is assignable if Java assigns its type and its nullness fits: #expected'() {
        TypeMirror type = Mock()
        TypeMirror demandedType = Mock()

        when:
        def answer = ctx.isAssignable(new TypeUse(type, nullness, []), TypeUse.nonNull(demandedType))

        then:
        1 * types.isAssignable(type, demandedType) >> assignable
        0 * _

        expect:
        answer == expected

        where:
        nullness             | assignable | expected
        Nullability.NON_NULL | true       | true
        Nullability.NULLABLE | true       | false
        Nullability.NON_NULL | false      | false
    }

    def 'asSuper gives the use itself for its own class'() {
        TypeMirror type = Mock()
        TypeMirror erased = Mock()
        TypeElement element = Mock()
        def use = TypeUse.nullable(type)

        when:
        def answer = ctx.asSuper(use, element)

        then:
        1 * element.asType() >> type
        2 * types.erasure(type) >> erased
        1 * types.isSubtype(erased, erased) >> true
        1 * types.asElement(type) >> element
        0 * _

        expect:
        answer.get().is(use)
    }

    def 'the members of a type are all of them, and a type that lacks a supertype is reported'() {
        TypeElement type = Mock()
        Element member = Mock()
        CompileResolveCtx spied = Spy(constructorArgs: [elements, types, null, [:], resolver, [], incomplete])

        when:
        def members = spied.membersOf(type).toList()

        then:
        1 * spied.hasAllSupertypes(type) >> complete
        (complete ? 0 : 1) * incomplete.accept(type)
        1 * spied.elements() >> elements
        1 * elements.getAllMembers(type) >> [member]
        1 * spied._
        0 * _

        expect:
        members == [member]

        where:
        complete << [true, false]
    }

    def 'a type that lacks a supertype is reported one time'() {
        TypeElement type = Mock()
        CompileResolveCtx spied = Spy(constructorArgs: [elements, types, null, [:], resolver, [], incomplete])

        when:
        spied.membersOf(type)
        spied.membersOf(type)

        then:
        2 * spied.hasAllSupertypes(type) >> false
        1 * incomplete.accept(type)
        2 * spied.elements() >> elements
        2 * elements.getAllMembers(type) >> []
        2 * spied._
        0 * _
    }

    def 'a type has all supertypes if none of them, at any depth, is missing'() {
        TypeElement type = Mock()
        TypeElement parent = Mock()
        TypeMirror superclass = Mock()
        TypeMirror contract = Mock()
        CompileResolveCtx spied = Spy(constructorArgs: [elements, types, null, [:], resolver, [], incomplete])

        when:
        def complete = spied.hasAllSupertypes(type)

        then:
        1 * type.superclass >> superclass
        1 * type.interfaces >> [contract]
        1 * superclass.kind >> TypeKind.DECLARED
        1 * spied.asTypeElement(superclass) >> Optional.of(parent)
        1 * spied.hasAllSupertypes(parent) >> parentComplete
        (parentComplete ? 1 : 0) * contract.kind >> contractKind
        (parentComplete && contractKind != TypeKind.ERROR ? 1 : 0) * spied.asTypeElement(contract) >> Optional.empty()
        1 * spied._
        0 * _

        expect:
        complete == expected

        where:
        parentComplete | contractKind      | expected
        true           | TypeKind.DECLARED | true
        true           | TypeKind.ERROR    | false
        false          | TypeKind.DECLARED | false
    }
}
