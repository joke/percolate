package io.github.joke.percolate.spi

import io.github.joke.percolate.spi.container.Container
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/** The questions about containers that other questions answer. */
@Tag('unit')
class ExtensionQuestionsSpec extends Specification {

    ExtensionQuestions questions = Spy()
    TypeUse plain = TypeUse.nonNull(Mock(TypeMirror))
    TypeUse argument = TypeUse.nonNull(Mock(TypeMirror))
    TypeUse generic = TypeUse.nonNull(Mock(TypeMirror), argument)

    def 'containerOf gives no view of a type without type arguments, and asks no container'() {
        when:
        def result = questions.containerOf(plain)

        then:
        1 * questions._
        0 * _

        expect:
        result.empty
    }

    def 'containerOf gives the view of the first container that is the type itself'() {
        Container other = Mock()
        Container matching = Mock()

        when:
        def result = questions.containerOf(generic)

        then:
        1 * questions.containers() >> [other, matching]
        1 * questions.isContainer(generic, other) >> false
        1 * questions.isContainer(generic, matching) >> true
        1 * questions._
        0 * _

        expect:
        result.get().container.is(matching)
        result.get().type == generic
    }

    def 'viewOf gives the view of the supertype that a container matches'() {
        Container container = Mock()

        when:
        def result = questions.viewOf(plain)

        then:
        1 * questions.containerOf(plain) >> Optional.empty()
        1 * container.typeName() >> 'x.Container'
        1 * questions.asSuper(plain, 'x.Container') >> Optional.of(generic)
        1 * questions.containers() >> [container]
        1 * questions._
        0 * _

        expect:
        result.get().type == generic
    }

    def 'viewOf gives no view of a type whose supertype has no type argument, such as a raw one'() {
        Container container = Mock()

        when:
        def result = questions.viewOf(plain)

        then:
        1 * questions.containerOf(plain) >> Optional.empty()
        1 * container.typeName() >> 'x.Container'
        1 * questions.asSuper(plain, 'x.Container') >> Optional.of(argument)
        1 * questions.containers() >> [container]
        1 * questions._
        0 * _

        expect:
        result.empty
    }

    def 'a type use is a container by its type name: #name'() {
        Container container = Mock()

        when:
        def result = questions.isContainer(plain, container)

        then:
        1 * container.typeName() >> name
        arrays * questions.isArray(plain) >> isArray
        declared * questions.isType(plain, name) >> isType
        1 * questions._
        0 * _

        expect:
        result == expected

        where:
        name             | arrays | isArray | declared | isType | expected
        Container.ARRAY  | 1      | true    | 0        | false  | true
        Container.ARRAY  | 1      | false   | 0        | false  | false
        'java.util.List' | 0      | false   | 1        | true   | true
        'java.util.List' | 0      | false   | 1        | false  | false
    }
}
