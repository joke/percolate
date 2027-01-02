package io.github.joke.percolate.processor.lombok

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.AnnotationMirror
import javax.lang.model.element.Element
import javax.lang.model.element.TypeElement
import javax.lang.model.type.DeclaredType

import static io.github.joke.percolate.processor.test.FakeElements.name

/**
 * When percolate can read the classes of a compilation in which Lombok adds members.
 */
@Tag('unit')
class LombokRoundsSpec extends Specification {

    def 'without Lombok on the processor path there is no wait'() {
        TypeElement type = Mock()
        def rounds = new LombokRounds(false)

        when:
        def done = rounds.isDone([type] as Set)

        then:
        0 * _

        expect:
        done
    }

    def 'there is no wait while no class uses Lombok'() {
        def rounds = new LombokRounds(true)

        expect:
        rounds.isDone([element(['java.lang.Deprecated'])] as Set)
        rounds.isDone([] as Set)
    }

    def 'a class that uses Lombok waits for two rounds without new classes'() {
        def rounds = new LombokRounds(true)

        expect:
        !rounds.isDone([element(['lombok.Value'])] as Set)
        !rounds.isDone([] as Set)
        rounds.isDone([] as Set)
        rounds.isDone([] as Set)
    }

    def 'a new class starts the wait again, also one that does not use Lombok'() {
        def rounds = new LombokRounds(true)

        expect:
        !rounds.isDone([element(['lombok.Value'])] as Set)
        !rounds.isDone([] as Set)
        !rounds.isDone([element([])] as Set)
        !rounds.isDone([] as Set)
        rounds.isDone([] as Set)
    }

    def 'a Lombok class directly after a round with new classes waits one round more'() {
        def rounds = new LombokRounds(true)

        expect:
        rounds.isDone([element([])] as Set)
        !rounds.isDone([element(['lombok.Value'])] as Set)
        !rounds.isDone([] as Set)
        !rounds.isDone([] as Set)
        rounds.isDone([] as Set)
    }

    def 'a Lombok class after a round without new classes waits for two rounds'() {
        def rounds = new LombokRounds(true)

        expect:
        rounds.isDone([element([])] as Set)
        rounds.isDone([] as Set)
        !rounds.isDone([element(['lombok.Value'])] as Set)
        !rounds.isDone([] as Set)
        rounds.isDone([] as Set)
    }

    def 'a later class does not shorten the wait for an earlier one'() {
        def rounds = new LombokRounds(true)

        expect:
        rounds.isDone([element([])] as Set)
        !rounds.isDone([element(['lombok.Value'])] as Set)
        !rounds.isDone([element([])] as Set)
        !rounds.isDone([] as Set)
        rounds.isDone([] as Set)
    }

    def 'an annotation of Lombok at #place is found'() {
        def rounds = new LombokRounds(true)

        expect:
        rounds.usesLombok(type)

        where:
        place            | type
        'the class'      | element(['lombok.Getter'])
        'a subpackage'   | element(['lombok.experimental.Delegate'])
        'a member'       | element([], element(['lombok.Setter']))
        'a nested class' | element([], element([], element(['lombok.Builder'])))
    }

    def 'a class without an annotation of Lombok does not use it'() {
        def rounds = new LombokRounds(true)

        expect:
        !rounds.usesLombok(element(['org.lombok.Fake', 'lombokish.Getter'], element([])))
    }

    private Element element(final List<String> annotations, final Element... members) {
        TypeElement element = Stub()
        element.annotationMirrors >> annotations.collect { annotation(it) }
        element.enclosedElements >> members.toList()
        element
    }

    private AnnotationMirror annotation(final String qualifiedName) {
        TypeElement type = Stub()
        type.qualifiedName >> name(qualifiedName)
        DeclaredType declared = Stub()
        declared.asElement() >> type
        AnnotationMirror mirror = Stub()
        mirror.annotationType >> declared
        mirror
    }
}
