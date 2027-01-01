package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.spi.type.Member
import io.github.joke.percolate.spi.type.Modifiability
import io.github.joke.percolate.spi.type.Nullability
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.method.CallableMethods
import io.github.joke.percolate.spi.container.Container
import io.github.joke.percolate.spi.conversion.TextForm
import io.github.joke.percolate.processor.nullability.NullabilityResolver
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.element.ElementKind
import javax.lang.model.element.Modifier
import javax.lang.model.element.Name
import javax.lang.model.element.NestingKind
import javax.lang.model.element.PackageElement
import javax.lang.model.element.TypeElement
import javax.lang.model.type.DeclaredType
import javax.lang.model.type.PrimitiveType
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import javax.lang.model.type.WildcardType
import javax.lang.model.util.Elements
import javax.lang.model.util.Types
import java.util.function.Consumer
import java.util.function.Predicate
import java.util.stream.Stream

/**
 * {@link CompileResolveCtx} unit-tested mock-only: it hands back the injected callable methods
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
    PackageElement from = Mock()

    @Subject
    CompileResolveCtx ctx = new CompileResolveCtx(elements, types, callableMethods, ['percolate.zone': 'UTC'], resolver, [], Mock(TextForms), from, incomplete)

    def 'exposes the injected callable methods unchanged'() {
        when:
        def resolved = ctx.callableMethods()

        then:
        0 * _

        expect:
        resolved.is(callableMethods)
    }

    def 'the containers are the injected ones'() {
        Container container = Mock()
        def with = new CompileResolveCtx(elements, types, callableMethods, [:], resolver, [container], Mock(TextForms), from, incomplete)

        when:
        def containers = with.containers()

        then:
        0 * _

        expect:
        containers == [container]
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

    def 'the class of a use with a missing supertype is reported one time: complete #complete'() {
        DeclaredType mirror = Mock()
        TypeElement type = Mock()
        TypeMirror superclass = Mock()
        CompileResolveCtx spied = Spy(constructorArgs: [elements, types, null, [:], resolver, [], Mock(TextForms), from, incomplete])
        def use = TypeUse.nonNull(mirror)

        when:
        def found = [spied.classOf(use), spied.classOf(use)]

        then:
        2 * spied.asTypeElement(use) >> Optional.of(type)
        2 * type.superclass >> superclass
        2 * type.interfaces >> []
        2 * superclass.kind >> (complete ? TypeKind.NONE : TypeKind.ERROR)
        (complete ? 0 : 1) * incomplete.accept(type)
        2 * spied._
        0 * _

        expect:
        found == [Optional.of(type), Optional.of(type)]

        where:
        complete << [true, false]
    }

    def 'a type that is no class has no member'() {
        TypeMirror type = Mock()
        CompileResolveCtx spied = Spy(constructorArgs: [elements, types, null, [:], resolver, [], Mock(TextForms), from, incomplete])
        def use = TypeUse.nonNull(type)

        when:
        def members = spied.members(use).toList()
        def all = spied.everyMember(use).toList()

        then:
        2 * spied.classOf(use) >> Optional.empty()
        2 * spied._
        0 * _

        expect:
        members == []
        all == []
    }

    def 'a member is given if it is usable or revealed: usable #usable, revealed #shown'() {
        Element member = Mock()
        TypeElement type = Mock()
        CompileResolveCtx spied = Spy(constructorArgs: [elements, types, null, [:], resolver, [], Mock(TextForms), from, incomplete])

        when:
        def given = spied.isGiven(member, type)

        then:
        1 * spied.canBeCalled(member, type) >> true
        1 * spied.isUsable(member, type) >> usable
        (usable ? 0 : 1) * spied.isRevealed(member) >> shown
        1 * spied._
        0 * _

        expect:
        given == expected

        where:
        usable | shown | expected
        true   | false | true
        false  | true  | true
        false  | false | false
    }

    def 'a constructor of a class that cannot be created is never given: creatable #creatable'() {
        Element member = Mock()
        TypeElement type = Mock()
        CompileResolveCtx spied = Spy(constructorArgs: [elements, types, null, [:], resolver, [], Mock(TextForms), from, incomplete])

        when:
        def given = spied.isGiven(member, type)

        then:
        1 * spied.canBeCalled(member, type) >> creatable
        (creatable ? 1 : 0) * spied.isUsable(member, type) >> true
        1 * spied._
        0 * _

        expect:
        given == creatable

        where:
        creatable << [true, false]
    }

    def 'only a constructor needs a class that can be created: #kind, creatable #creatable'() {
        Element member = Mock()
        TypeElement type = Mock()
        CompileResolveCtx spied = Spy(constructorArgs: [elements, types, null, [:], resolver, [], Mock(TextForms), from, incomplete])

        when:
        def callable = spied.canBeCalled(member, type)

        then:
        1 * member.kind >> kind
        (kind == ElementKind.CONSTRUCTOR ? 1 : 0) * spied.isCreatable(type) >> creatable
        1 * spied._
        0 * _

        expect:
        callable == expected

        where:
        kind                    | creatable | expected
        ElementKind.METHOD      | false     | true
        ElementKind.CONSTRUCTOR | false     | false
        ElementKind.CONSTRUCTOR | true      | true
    }

    def 'the rules of access decide if a class can be created and if a member can be used'() {
        TypeElement type = Mock()
        Element member = Mock()

        when:
        def creatable = ctx.isCreatable(type)
        def usable = ctx.isUsable(member, type)

        then:
        1 * type.kind >> ElementKind.INTERFACE
        1 * type.modifiers >> ([Modifier.PRIVATE] as Set)
        0 * _

        expect:
        !creatable
        !usable
    }

    def 'a context that reveals gives the member that its rule accepts, and else is the same'() {
        Element member = Mock()
        TypeElement type = Mock()

        when:
        def revealing = ctx.revealing({ it.is(member) } as Predicate)

        then:
        0 * _

        expect:
        revealing.isRevealed(member)
        !revealing.isRevealed(type)
        !ctx.isRevealed(member)
        revealing.callableMethods().is(callableMethods)
    }

    def 'a member is writable if the generated class can write its type and those of its parameters: #refused'() {
        def result = TypeUse.nonNull(Mock(TypeMirror))
        def argument = TypeUse.nullable(Mock(TypeMirror))
        CompileResolveCtx spied = Spy(constructorArgs: [elements, types, null, [:], resolver, [], Mock(TextForms), from, incomplete])
        def member = new Member(
                Member.Kind.METHOD, 'x', result, [new Member.Parameter('a', argument)], [], [] as Set, false, Mock(Element))

        when:
        def writable = spied.isWritable(member)

        then:
        _ * spied.isNameable(result) >> (refused != 'result')
        _ * spied.isNameable(argument) >> (refused != 'parameter')
        1 * spied._
        0 * _

        expect:
        writable == (refused == 'nothing')

        where:
        refused << ['nothing', 'result', 'parameter']
    }

    def 'a type that names no class can be written, and the reason of a member is asked from the package of the mapper'() {
        Element member = Mock()
        TypeElement owner = Mock()
        Name ownerName = [toString: { 'a.B' }] as Name

        when:
        def reason = ctx.reason(member)
        def nameable = ctx.isNameable(TypeUse.nonNull(Mock(TypeMirror)))

        then:
        _ * member.enclosingElement >> owner
        _ * member.modifiers >> ([Modifier.PRIVATE] as Set)
        _ * member.kind >> ElementKind.FIELD
        _ * owner.qualifiedName >> ownerName
        0 * _

        expect:
        nameable
        reason.endsWith('of a.B is not accessible from the generated class')
    }

    def 'the members that are given are those read whose types can be written, or that are revealed: #writable, #shown'() {
        def use = TypeUse.nonNull(Mock(TypeMirror))
        TypeElement element = Mock()
        Element declaration = Mock()
        def member = new Member(Member.Kind.FIELD, 'x', use, [], [], [] as Set, false, declaration)
        CompileResolveCtx spied = Spy(constructorArgs: [elements, types, null, [:], resolver, [], Mock(TextForms), from, incomplete])

        when:
        def found = spied.writable(use, element)

        then:
        1 * spied.read(use, element) >> Stream.of(member)
        1 * spied.isWritable(member) >> writable
        (writable ? 0 : 1) * spied.isRevealed(declaration) >> shown
        1 * spied._
        0 * _

        expect:
        found == (writable || shown ? [member] : [])

        where:
        writable | shown
        true     | false
        false    | true
        false    | false
    }

    def 'the members of one use are read one time, and the class is asked for each time'() {
        def use = TypeUse.nonNull(Mock(TypeMirror))
        TypeElement element = Mock()
        def member = new Member(Member.Kind.FIELD, 'x', use, [], [], [] as Set, false, Mock(Element))
        CompileResolveCtx spied = Spy(constructorArgs: [elements, types, null, [:], resolver, [], Mock(TextForms), from, incomplete])

        when:
        def first = spied.members(use).toList()
        def second = spied.members(use).toList()

        then:
        2 * spied.classOf(use) >> Optional.of(element)
        2 * spied.kept(use, element) >> { callRealMethod() }
        2 * spied.identity(use) >> ['key']
        1 * spied.writable(use, element) >> [member]
        2 * spied._
        0 * _

        expect:
        first == [member]
        second == [member]
    }

    def 'a use with a wildcard is read each time, so that each read has its own capture'() {
        DeclaredType declared = Mock()
        WildcardType wildcard = Mock()
        def use = TypeUse.nonNull(declared, TypeUse.nonNull(wildcard))
        TypeElement element = Mock()
        def member = new Member(Member.Kind.FIELD, 'x', use, [], [], [] as Set, false, Mock(Element))
        CompileResolveCtx spied = Spy(constructorArgs: [elements, types, null, [:], resolver, [], Mock(TextForms), from, incomplete])

        when:
        def first = spied.kept(use, element)
        def second = spied.kept(use, element)

        then:
        2 * spied.writable(use, element) >> [member]
        2 * spied._
        0 * _

        expect:
        first == [member]
        second == [member]
    }

    def 'uses that differ in a qualifier or in the type of the compiler are different keys'() {
        TypeMirror type = Mock()
        TypeMirror other = Mock()
        def use = TypeUse.nonNull(type, TypeUse.nonNull(other))

        expect:
        ctx.identity(use) == ctx.identity(TypeUse.nonNull(type, TypeUse.nonNull(other)))
        ctx.identity(use) != ctx.identity(use.withNullness(Nullability.NULLABLE))
        ctx.identity(use) != ctx.identity(use.withModifiability(Modifiability.UNMODIFIABLE))
        ctx.identity(use) != ctx.identity(TypeUse.nonNull(type, TypeUse.nullable(other)))
        ctx.identity(use) !=
                ctx.identity(TypeUse.nonNull(type, TypeUse.nonNull(other).withModifiability(Modifiability.UNMODIFIABLE)))
        ctx.identity(use) != ctx.identity(TypeUse.nonNull(other, TypeUse.nonNull(other)))
    }

    def 'every member is each one that is read'() {
        def use = TypeUse.nonNull(Mock(TypeMirror))
        TypeElement element = Mock()
        def member = new Member(Member.Kind.FIELD, 'x', use, [], [], [] as Set, false, Mock(Element))
        CompileResolveCtx spied = Spy(constructorArgs: [elements, types, null, [:], resolver, [], Mock(TextForms), from, incomplete])

        when:
        def found = spied.everyMember(use).toList()

        then:
        1 * spied.classOf(use) >> Optional.of(element)
        1 * spied.readEvery(use, element) >> Stream.of(member)
        1 * spied._
        0 * _

        expect:
        found == [member]
    }

    def 'a public top-level class can be created, and its public member used'() {
        Element member = Mock()
        TypeElement type = Mock()
        PackageElement pkg = Mock()

        when:
        def creatable = ctx.isCreatable(type)
        def usable = ctx.isUsable(member, type)

        then:
        _ * type.kind >> ElementKind.CLASS
        _ * type.modifiers >> ([Modifier.PUBLIC] as Set)
        _ * type.nestingKind >> NestingKind.TOP_LEVEL
        _ * type.enclosingElement >> pkg
        _ * member.modifiers >> ([Modifier.PUBLIC] as Set)
        0 * _

        expect:
        creatable
        usable
    }

    def 'a type without an element permits no subtype'() {
        TypeMirror type = Mock()

        when:
        def found = ctx.permittedSubtypes(TypeUse.nonNull(type))

        then:
        1 * type.kind >> TypeKind.INT
        0 * _

        expect:
        found == []
    }

    def 'a primitive type can be named'() {
        expect:
        ctx.isNameable(TypeUse.nonNull(Stub(PrimitiveType)))
    }

    def 'the answers about types are those of the compiler'() {
        def use = TypeUse.nonNull(Mock(TypeMirror))
        def other = TypeUse.nonNull(Mock(TypeMirror))

        when:
        def same = ctx.isSameType(use, other)
        def assignable = ctx.isAssignableType(use, other)
        def erasure = ctx.erasure(use)
        def named = ctx.typeNamed('a.B')
        def supertype = ctx.asSuper(use, 'a.B')

        then:
        1 * types.isSameType(use.type, other.type) >> true
        1 * types.isAssignable(use.type, other.type) >> true
        1 * types.erasure(use.type) >> other.type
        2 * elements.getTypeElement('a.B') >> null
        0 * _

        expect:
        same
        assignable
        erasure.type.is(other.type)
        named.empty
        supertype.empty
    }

    def 'the box, the primitive and other arguments are those of the compiler'() {
        PrimitiveType primitive = Mock()
        DeclaredType declared = Mock()
        TypeElement element = Mock()
        TypeElement wrapperElement = Mock()

        when:
        def boxed = ctx.boxed(TypeUse.nonNull(primitive))
        def unboxed = ctx.unboxed(TypeUse.nonNull(declared))
        def primitiveType = ctx.primitiveType(TypeKind.LONG)
        def applied = ctx.withArguments(TypeUse.nonNull(declared))

        then:
        1 * types.boxedClass(primitive) >> wrapperElement
        1 * wrapperElement.asType() >> declared
        1 * types.unboxedType(declared) >> primitive
        1 * types.getPrimitiveType(TypeKind.LONG) >> primitive
        1 * declared.asElement() >> element
        1 * declared.enclosingType >> Mock(TypeMirror)
        1 * types.getDeclaredType(element) { it.toList() == [] } >> declared
        0 * _

        expect:
        boxed.type.is(declared)
        unboxed.type.is(primitive)
        primitiveType.type.is(primitive)
        applied.type.is(declared)
    }

    def 'the permitted subtypes of a type use are uses that are never null'() {
        TypeMirror permitted = Mock()
        TypeElement element = Mock()
        def use = TypeUse.nullable(Mock(TypeMirror))
        CompileResolveCtx spied = Spy(constructorArgs: [elements, types, callableMethods, [:], resolver, [], Mock(TextForms), from, incomplete])

        when:
        def found = spied.permittedSubtypes(use)

        then:
        1 * spied.asTypeElement(use) >> Optional.of(element)
        1 * element.permittedSubclasses >> [permitted]
        1 * spied._
        0 * _

        expect:
        found == [TypeUse.nonNull(permitted)]
    }

    def 'the form of a type use is the one of its type'() {
        TextForms forms = Mock()
        TextForm form = Mock()
        def use = TypeUse.nullable(Mock(TypeMirror))
        def with = new CompileResolveCtx(elements, types, callableMethods, [:], resolver, [], forms, from, incomplete)

        when:
        def found = with.textForm(use)

        then:
        1 * forms.one(use, with) >> Optional.of(form)
        0 * _

        expect:
        found == Optional.of(form)
    }
}
