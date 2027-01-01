package io.github.joke.percolate.builtins.container

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.spi.type.Member
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import java.util.stream.Stream
import javax.lang.model.element.ElementKind
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.element.TypeParameterElement
import javax.lang.model.type.DeclaredType
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror

/** {@link MapCreation}: how the result of a map mapping is created. */
@Tag('unit')
class MapCreationSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeElement element = Mock()
    Name qualified = Mock()
    TypeMirror target = Mock(name: 'target')
    TypeMirror keyMirror = Mock(name: 'key')
    TypeMirror erasure = Mock(name: 'erasure')

    @Subject
    MapCreation creation = new MapCreation()

    def use = TypeUse.nonNull(target)

    def key = TypeUse.nonNull(keyMirror)

    def 'the interface #name is created as a #created'() {
        when:
        def result = creation.of(use, element, key, ctx)

        then:
        1 * element.qualifiedName >> qualified
        1 * qualified.toString() >> name
        0 * _

        expect:
        result.get().className == created
        result.get().supplier.toString() == "${created}::new"

        where:
        name                                          | created
        'java.util.Map'                               | 'java.util.LinkedHashMap'
        'java.util.SequencedMap'                      | 'java.util.LinkedHashMap'
        'java.util.SortedMap'                         | 'java.util.TreeMap'
        'java.util.NavigableMap'                      | 'java.util.TreeMap'
        'java.util.concurrent.ConcurrentMap'          | 'java.util.concurrent.ConcurrentHashMap'
        'java.util.concurrent.ConcurrentNavigableMap' | 'java.util.concurrent.ConcurrentSkipListMap'
    }

    def 'an EnumMap is created for the class of its key'() {
        when:
        def result = creation.of(use, element, key, ctx)

        then:
        1 * element.qualifiedName >> qualified
        1 * qualified.toString() >> 'java.util.EnumMap'
        1 * ctx.isEnum(key) >> true
        1 * ctx.erasure(key) >> TypeUse.nonNull(erasure)
        1 * erasure.accept({ it != null }, null) >> ClassName.get('p', 'Color')
        0 * _

        expect:
        result.get().className == 'java.util.EnumMap'
        result.get().supplier.toString() == '() -> new java.util.EnumMap<>(p.Color.class)'
    }

    def 'an EnumMap with a key that names no enum cannot be created'() {
        when:
        def result = creation.enumMap(key, ctx)

        then:
        1 * ctx.isEnum(key) >> false
        0 * _

        expect:
        result.empty
    }

    def 'a class with a constructor without parameters is created with it'() {
        MapCreation subject = Spy()

        when:
        def result = subject.of(use, element, key, ctx)

        then:
        1 * element.qualifiedName >> qualified
        1 * qualified.toString() >> 'p.Own'
        1 * element.kind >> ElementKind.CLASS
        1 * subject.hasNoArgConstructor(use, ctx) >> true
        1 * subject.acceptsWildcards(use, element, ctx) >> true
        1 * ctx.erasure(TypeUse.nonNull(target)) >> TypeUse.nonNull(erasure)
        1 * erasure.accept({ it != null }, null) >> ClassName.get('p', 'Own')
        1 * subject._
        0 * _

        expect:
        result.get().className == 'p.Own'
        result.get().supplier.toString() == 'p.Own::new'
    }

    def 'no class is created for #name'() {
        MapCreation subject = Spy()

        when:
        def result = subject.of(use, element, key, ctx)

        then:
        1 * element.qualifiedName >> qualified
        1 * qualified.toString() >> 'p.Own'
        1 * element.kind >> kind
        (kind == ElementKind.CLASS ? 1 : 0) * subject.hasNoArgConstructor(use, ctx) >> false
        1 * subject._
        0 * _

        expect:
        result.empty

        where:
        name                                                     | kind
        'an interface of its own'                                | ElementKind.INTERFACE
        'an abstract class or one without an accessible constructor' | ElementKind.CLASS
    }

    def 'no class is created for a wildcard that the class does not accept'() {
        MapCreation subject = Spy()

        when:
        def result = subject.of(use, element, key, ctx)

        then:
        1 * element.qualifiedName >> qualified
        1 * qualified.toString() >> 'p.Own'
        1 * element.kind >> ElementKind.CLASS
        1 * subject.hasNoArgConstructor(use, ctx) >> true
        1 * subject.acceptsWildcards(use, element, ctx) >> false
        1 * subject._
        0 * _

        expect:
        result.empty
    }

    def 'each bound of the parameter of a wildcard must accept it: #answers gives #expected'() {
        MapCreation subject = Spy()
        TypeParameterElement parameter = Mock()
        TypeParameterElement other = Mock()
        TypeMirror wildcard = Mock(name: 'wildcard')
        TypeMirror plain = Mock(name: 'plain')
        TypeMirror first = Mock(name: 'first')
        TypeMirror second = Mock(name: 'second')
        def written = TypeUse.nonNull(target, TypeUse.nonNull(plain), TypeUse.nonNull(wildcard))

        when:
        def accepted = subject.acceptsWildcards(written, element, ctx)

        then:
        1 * element.typeParameters >> [other, parameter]
        1 * ctx.kind(TypeUse.nonNull(plain)) >> TypeKind.DECLARED
        1 * ctx.kind(TypeUse.nonNull(wildcard)) >> TypeKind.WILDCARD
        1 * parameter.bounds >> [first, second]
        1 * ctx.typeUse(first, parameter) >> TypeUse.nonNull(first)
        (answers[0] ? 1 : 0) * ctx.typeUse(second, parameter) >> TypeUse.nonNull(second)
        1 * subject.accepts(TypeUse.nonNull(first), written.arguments[1], ctx) >> answers[0]
        (answers[0] ? 1 : 0) * subject.accepts(TypeUse.nonNull(second), written.arguments[1], ctx) >> answers[1]
        1 * subject._
        0 * _

        expect:
        accepted == expected

        where:
        answers        | expected
        [true, true]   | true
        [true, false]  | false
        [false, true]  | false
    }

    def 'a bound of Object accepts each wildcard'() {
        MapCreation subject = Spy()
        def bound = TypeUse.nonNull(Mock(TypeMirror, name: 'bound'))

        when:
        def accepted = subject.accepts(bound, use, ctx)

        then:
        1 * ctx.isType(bound, 'java.lang.Object') >> true
        1 * subject._
        0 * _

        expect:
        accepted
    }

    def 'each other bound must be satisfied: #satisfied'() {
        MapCreation subject = Spy()
        def bound = TypeUse.nonNull(Mock(TypeMirror, name: 'bound'))

        when:
        def accepted = subject.accepts(bound, use, ctx)

        then:
        1 * ctx.isType(bound, 'java.lang.Object') >> false
        1 * subject.satisfies(use, bound, ctx) >> satisfied
        1 * subject._
        0 * _

        expect:
        accepted == satisfied

        where:
        satisfied << [true, false]
    }

    def 'a wildcard without a bound satisfies no bound'() {
        when:
        def satisfied = creation.satisfies(use, key, ctx)

        then:
        0 * _

        expect:
        !satisfied
    }

    def 'a bound that is not plain is not satisfied'() {
        MapCreation subject = Spy()
        def bound = TypeUse.nonNull(Mock(TypeMirror, name: 'bound'))

        when:
        def satisfied = subject.satisfies(TypeUse.nonNull(target, key), bound, ctx)

        then:
        1 * subject.isPlain(bound, ctx) >> false
        1 * subject._
        0 * _

        expect:
        !satisfied
    }

    def 'a plain bound is satisfied if the bound of the wildcard is assignable to it: #assignable'() {
        MapCreation subject = Spy()
        def bound = TypeUse.nonNull(Mock(TypeMirror, name: 'bound'))

        when:
        def satisfied = subject.satisfies(TypeUse.nonNull(target, key), bound, ctx)

        then:
        1 * subject.isPlain(bound, ctx) >> true
        1 * ctx.isAssignableType(key, bound) >> assignable
        1 * subject._
        0 * _

        expect:
        satisfied == assignable

        where:
        assignable << [true, false]
    }

    def 'a bound is plain if it is a declared type without type arguments: #arguments'() {
        def bound = TypeUse.nonNull(Mock(DeclaredType), *arguments)

        when:
        def plain = creation.isPlain(bound, ctx)

        then:
        1 * ctx.isDeclared(bound) >> true
        0 * _

        expect:
        plain == expected

        where:
        arguments          | expected
        []                 | true
        [TypeUse.nonNull(Stub(TypeMirror))] | false
    }

    def 'a type variable is no plain bound'() {
        def bound = TypeUse.nonNull(Mock(TypeMirror, name: 'bound'))

        when:
        def plain = creation.isPlain(bound, ctx)

        then:
        1 * ctx.isDeclared(bound) >> false
        0 * _

        expect:
        !plain
    }

    def 'a type that is no class has no way to be created'() {
        when:
        def result = creation.of(use, key, ctx)

        then:
        1 * ctx.asTypeElement(TypeUse.nonNull(target)) >> Optional.empty()
        0 * _

        expect:
        result.empty
    }

    def 'the way to create a class is that of its element'() {
        MapCreation subject = Spy()
        def created = new MapCreation.Created('p.Own', null)

        when:
        def result = subject.of(use, key, ctx)

        then:
        1 * ctx.asTypeElement(TypeUse.nonNull(target)) >> Optional.of(element)
        1 * subject.of(use, element, key, ctx) >> Optional.of(created)
        1 * subject._
        0 * _

        expect:
        result.get().is(created)
    }

    def 'a member is the constructor to use if it is one without parameters: #name'() {
        Member member = Mock()

        when:
        def found = creation.hasNoArgConstructor(use, ctx)

        then:
        1 * ctx.members(use) >> Stream.of(member)
        1 * member.constructor >> constructor
        (constructor ? 1 : 0) * member.parameters >> parameters
        0 * _

        expect:
        found == expected

        where:
        name                 | constructor | parameters                   | expected
        'a plain one'        | true        | []                           | true
        'with a parameter'   | true        | [Stub(Member.Parameter)]     | false
        'a method'           | false       | []                           | false
    }
}
