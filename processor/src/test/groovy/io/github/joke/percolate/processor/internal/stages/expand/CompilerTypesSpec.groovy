package io.github.joke.percolate.processor.internal.stages.expand

import javax.lang.model.type.TypeKind
import io.github.joke.percolate.processor.nullability.Supertypes
import io.github.joke.percolate.spi.type.Modifiability
import io.github.joke.percolate.spi.type.Nullability
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.DeclaredType
import javax.lang.model.type.PrimitiveType
import javax.lang.model.type.TypeMirror
import javax.lang.model.util.Elements
import javax.lang.model.util.Types

/** The answers of the compiler about types. */
@Tag('unit')
class CompilerTypesSpec extends Specification {

    Elements elements = Mock()
    Types types = Mock()
    Supertypes supertypes = Mock()

    @Subject
    CompilerTypes compiler = new CompilerTypes(elements, types, supertypes)

    def 'two type uses are the same, or assignable, if the compiler says so of their types: #answer'() {
        def a = TypeUse.nonNull(Mock(TypeMirror))
        def b = TypeUse.nullable(Mock(TypeMirror))

        when:
        def answers = [compiler.isSameType(a, b), compiler.isAssignableType(a, b)]

        then:
        1 * types.isSameType(a.type, b.type) >> answer
        1 * types.isAssignable(a.type, b.type) >> answer
        0 * _

        expect:
        answers == [answer, answer]

        where:
        answer << [true, false]
    }

    def 'the erasure keeps the nullness and the modifiability, and has no parts'() {
        def use = new TypeUse(Mock(TypeMirror), Nullability.NULLABLE, [TypeUse.nonNull(Mock(TypeMirror))], Modifiability.UNMODIFIABLE)
        TypeMirror erased = Mock()

        when:
        def erasure = compiler.erasure(use)

        then:
        1 * types.erasure(use.type) >> erased
        0 * _

        expect:
        erasure.type.is(erased)
        erasure.nullness == Nullability.NULLABLE
        erasure.modifiability == Modifiability.UNMODIFIABLE
        erasure.arguments == []
    }

    def 'the primitive type of a kind is never null'() {
        PrimitiveType primitive = Mock()

        when:
        def found = compiler.primitiveType(TypeKind.INT)

        then:
        1 * types.getPrimitiveType(TypeKind.INT) >> primitive
        0 * _

        expect:
        found.type.is(primitive)
        !found.nullable
    }

    def 'the box and the primitive of a type are never null'() {
        PrimitiveType primitive = Mock()
        TypeMirror wrapper = Mock()
        TypeElement wrapperElement = Mock()

        when:
        def boxed = compiler.boxed(TypeUse.nullable(primitive))
        def unboxed = compiler.unboxed(TypeUse.nullable(wrapper))

        then:
        1 * types.boxedClass(primitive) >> wrapperElement
        1 * wrapperElement.asType() >> wrapper
        1 * types.unboxedType(wrapper) >> primitive
        0 * _

        expect:
        boxed.type.is(wrapper)
        unboxed.type.is(primitive)
        !boxed.nullable
        !unboxed.nullable
    }

    def 'a type is found by its name with the arguments'() {
        TypeElement element = Mock()
        DeclaredType declared = Mock()
        def argument = TypeUse.nullable(Mock(TypeMirror))

        when:
        def found = compiler.typeNamed('java.util.Optional', argument)

        then:
        1 * elements.getTypeElement('java.util.Optional') >> element
        1 * types.getDeclaredType(element) { it.toList() == [argument.type] } >> declared
        0 * _

        expect:
        verifyAll(found.get()) {
            type.is(declared)
            !nullable
            arguments == [argument]
        }
    }

    def 'no type has an unknown name'() {
        when:
        def found = compiler.typeNamed('java.sql.Timestamp')

        then:
        1 * elements.getTypeElement('java.sql.Timestamp') >> null
        0 * _

        expect:
        found.empty
    }

    def 'a wrong number of arguments is an error that names the type and the arguments'() {
        TypeElement element = Mock()
        def argument = TypeUse.nonNull(Mock(TypeMirror))
        def cause = new IllegalArgumentException('wrong number')

        when:
        compiler.applied(element, argument)

        then:
        1 * types.getDeclaredType(element) { it.toList() == [argument.type] } >> { throw cause }
        def error = thrown(IllegalArgumentException)
        0 * _

        expect:
        error.message == "${element} does not take the type arguments [${argument}]"
        error.cause.is(cause)
    }

    def 'a type with other arguments is the same class, with the same nullness'() {
        DeclaredType declared = Mock()
        DeclaredType applied = Mock()
        TypeElement element = Mock()
        TypeMirror enclosing = Mock()
        def argument = TypeUse.nonNull(Mock(TypeMirror))
        def use = new TypeUse(declared, Nullability.NULLABLE, [], Modifiability.UNMODIFIABLE)

        when:
        def answer = compiler.withArguments(use, argument)

        then:
        1 * declared.asElement() >> element
        1 * declared.enclosingType >> enclosing
        1 * types.getDeclaredType(element) { it.toList() == [argument.type] } >> applied
        0 * _

        expect:
        verifyAll(answer) {
            type.is(applied)
            nullness == Nullability.NULLABLE
            modifiability == Modifiability.UNMODIFIABLE
            arguments == [argument]
        }
    }

    def 'a wrong number of other arguments is an error that names the type and the arguments'() {
        DeclaredType declared = Mock()
        TypeElement element = Mock()
        TypeMirror enclosing = Mock()
        def argument = TypeUse.nonNull(Mock(TypeMirror))
        def cause = new IllegalArgumentException('wrong number')

        when:
        compiler.withArguments(TypeUse.nonNull(declared), argument)

        then:
        1 * declared.asElement() >> element
        1 * declared.enclosingType >> enclosing
        1 * types.getDeclaredType(element) { it.toList() == [argument.type] } >> { throw cause }
        def error = thrown(IllegalArgumentException)
        0 * _

        expect:
        error.message == "${element} does not take the type arguments [${argument}]"
        error.cause.is(cause)
    }

    def 'a class in a generic class takes the use of that class: #typeArguments'() {
        DeclaredType enclosing = Mock()
        DeclaredType inner = Mock()
        DeclaredType plain = Mock()
        TypeElement element = Mock()
        TypeMirror argument = Mock()

        when:
        def answer = compiler.declaredType(enclosing, element, argument)

        then:
        1 * enclosing.typeArguments >> typeArguments
        generic * types.getDeclaredType(enclosing, element) { it.toList() == [argument] } >> inner
        (1 - generic) * types.getDeclaredType(element) { it.toList() == [argument] } >> plain
        0 * _

        expect:
        answer.is(generic == 1 ? inner : plain)

        where:
        typeArguments      | generic
        [Stub(TypeMirror)] | 1
        []                 | 0
    }

    def 'the supertype with a name is the one of the class of this name'() {
        TypeElement element = Mock()
        def use = TypeUse.nonNull(Mock(TypeMirror))
        def supertype = TypeUse.nonNull(Mock(TypeMirror))

        when:
        def answer = compiler.asSuper(use, 'a.B')

        then:
        1 * elements.getTypeElement('a.B') >> element
        1 * supertypes.asSuper(use, element) >> Optional.of(supertype)
        0 * _

        expect:
        answer.get().is(supertype)
    }

    def 'no type is a supertype of an unknown name'() {
        def use = TypeUse.nonNull(Mock(TypeMirror))

        when:
        def answer = compiler.asSuper(use, 'a.B')

        then:
        1 * elements.getTypeElement('a.B') >> null
        0 * _

        expect:
        answer.empty
    }
}
