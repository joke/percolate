package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.spi.Member
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import java.util.stream.Stream
import javax.lang.model.element.ElementKind
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/** {@link MapCreation}: how the result of a map mapping is created. */
@Tag('unit')
class MapCreationSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeElement element = Mock()
    Name qualified = Mock()
    TypeMirror target = Mock(name: 'target')
    TypeMirror key = Mock(name: 'key')
    TypeMirror erasure = Mock(name: 'erasure')

    @Subject
    MapCreation creation = new MapCreation()

    def use = TypeUse.nonNull(target)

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
        1 * ctx.isDeclared(key) >> true
        1 * ctx.erasure(key) >> erasure
        1 * erasure.accept({ it != null }, null) >> ClassName.get('p', 'Color')
        0 * _

        expect:
        result.get().className == 'java.util.EnumMap'
        result.get().supplier.toString() == '() -> new java.util.EnumMap<>(p.Color.class)'
    }

    def 'an EnumMap with a key that names no class cannot be created'() {
        when:
        def result = creation.enumMap(key, ctx)

        then:
        1 * ctx.isDeclared(key) >> false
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
        1 * ctx.erasure(target) >> erasure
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

    def 'a type that is no class has no way to be created'() {
        when:
        def result = creation.of(use, key, ctx)

        then:
        1 * ctx.asTypeElement(target) >> Optional.empty()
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
        1 * ctx.asTypeElement(target) >> Optional.of(element)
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
