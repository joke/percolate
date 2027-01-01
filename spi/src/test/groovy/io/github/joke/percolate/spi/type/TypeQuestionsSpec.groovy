package io.github.joke.percolate.spi.type

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.element.ElementKind
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.type.ArrayType
import javax.lang.model.type.DeclaredType
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror

/** The questions that other questions answer. */
@Tag('unit')
class TypeQuestionsSpec extends Specification {

    TypeQuestions questions = Spy()
    DeclaredType mirror = Mock()
    TypeElement element = Mock()
    TypeUse use = TypeUse.nonNull(mirror)
    TypeUse plain = TypeUse.nonNull(Mock(TypeMirror))
    TypeUse named = TypeUse.nonNull(Mock(TypeMirror))
    TypeUse erased = TypeUse.nonNull(Mock(TypeMirror))
    TypeUse erasedName = TypeUse.nonNull(Mock(TypeMirror))

    def 'kind and primitive read the type of the compiler: #kind'() {
        TypeMirror type = Mock()

        when:
        def read = questions.kind(TypeUse.nonNull(type))
        def primitive = questions.isPrimitive(TypeUse.nonNull(type))

        then:
        2 * type.kind >> kind
        2 * questions._
        0 * _

        expect:
        read == kind
        primitive == expected

        where:
        kind              | expected
        TypeKind.INT      | true
        TypeKind.DECLARED | false
    }

    def 'an array is an array type'() {
        when:
        def array = questions.isArray(TypeUse.nonNull(Mock(ArrayType)))
        def other = questions.isArray(use)

        then:
        2 * questions._
        0 * _

        expect:
        array
        !other
    }

    def 'a declared type has the kind of one: #kind'() {
        when:
        def declared = questions.isDeclared(use)

        then:
        1 * mirror.kind >> kind
        1 * questions._
        0 * _

        expect:
        declared == expected

        where:
        kind              | expected
        TypeKind.DECLARED | true
        TypeKind.ARRAY    | false
    }

    def 'each type but a primitive one is a type argument: #declared, #array, #kind'() {
        when:
        def reference = questions.isReferenceType(use)

        then:
        1 * questions.isDeclared(use) >> declared
        (declared ? 0 : 1) * questions.isArray(use) >> array
        (declared || array ? 0 : 1) * mirror.kind >> kind
        1 * questions._
        0 * _

        expect:
        reference == expected

        where:
        declared | array | kind             | expected
        true     | false | null             | true
        false    | true  | null             | true
        false    | false | TypeKind.TYPEVAR | true
        false    | false | TypeKind.INT     | false
    }

    def 'the class of a declared type is its element'() {
        when:
        def found = questions.asTypeElement(use)

        then:
        1 * questions.isDeclared(use) >> true
        1 * mirror.asElement() >> element
        1 * questions._
        0 * _

        expect:
        found == Optional.of(element)
    }

    def 'a type that is not declared has no class'() {
        when:
        def found = questions.asTypeElement(use)

        then:
        1 * questions.isDeclared(use) >> false
        1 * questions._
        0 * _

        expect:
        found.empty
    }

    def 'an element that is no class is none'() {
        when:
        def found = questions.asTypeElement(use)

        then:
        1 * questions.isDeclared(use) >> true
        1 * mirror.asElement() >> Mock(Element)
        1 * questions._
        0 * _

        expect:
        found.empty
    }

    def 'a type without a class is no enum'() {
        when:
        def answer = questions.isEnum(use)

        then:
        1 * questions.asTypeElement(use) >> Optional.empty()
        1 * questions._
        0 * _

        expect:
        !answer
    }

    def 'the names are those of the class'() {
        Name simple = Mock()
        Name qualified = Mock()

        when:
        def names = [questions.simpleName(use), questions.qualifiedName(use)]

        then:
        2 * questions.asTypeElement(use) >> Optional.of(element)
        1 * element.simpleName >> simple
        1 * element.qualifiedName >> qualified
        1 * simple.toString() >> 'A'
        1 * qualified.toString() >> 'p.A'
        2 * questions._
        0 * _

        expect:
        names == ['A', 'p.A']
    }

    def 'a type without a class is named by its text'() {
        when:
        def names = [questions.simpleName(plain), questions.qualifiedName(plain)]

        then:
        2 * questions.asTypeElement(plain) >> Optional.empty()
        2 * questions._
        0 * _

        expect:
        names == [plain.type.toString()] * 2
    }

    def 'an enum is a class of that kind: #kind'() {
        when:
        def answer = questions.isEnum(use)

        then:
        1 * questions.asTypeElement(use) >> Optional.of(element)
        1 * element.kind >> kind
        1 * questions._
        0 * _

        expect:
        answer == expected

        where:
        kind              | expected
        ElementKind.ENUM  | true
        ElementKind.CLASS | false
    }

    def 'a type is the named one if the two erasures are the same: #same'() {
        when:
        def answer = questions.isType(plain, 'p.A')

        then:
        1 * questions.isDeclared(plain) >> true
        1 * questions.typeNamed('p.A') >> Optional.of(named)
        1 * questions.erasure(plain) >> erased
        1 * questions.erasure(named) >> erasedName
        1 * questions.isSameType(erased, erasedName) >> same
        1 * questions._
        0 * _

        expect:
        answer == same

        where:
        same << [true, false]
    }

    def 'a type is assignable to the named one if the erasures are: #assignable'() {
        when:
        def answer = questions.isAssignableToNamed(plain, 'p.A')

        then:
        1 * questions.isDeclared(plain) >> true
        1 * questions.typeNamed('p.A') >> Optional.of(named)
        1 * questions.erasure(plain) >> erased
        1 * questions.erasure(named) >> erasedName
        1 * questions.isAssignableType(erased, erasedName) >> assignable
        1 * questions._
        0 * _

        expect:
        answer == assignable

        where:
        assignable << [true, false]
    }

    def 'no type is the one of an unknown name, and a type that is not declared is none: #declared'() {
        when:
        def answers = [questions.isType(plain, 'p.A'), questions.isAssignableToNamed(plain, 'p.A')]

        then:
        2 * questions.isDeclared(plain) >> declared
        asked * questions.typeNamed('p.A') >> Optional.empty()
        2 * questions._
        0 * _

        expect:
        answers == [false, false]

        where:
        declared | asked
        true     | 2
        false    | 0
    }
}
