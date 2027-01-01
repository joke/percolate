package io.github.joke.percolate.processor.nullability

import io.github.joke.percolate.spi.type.Modifiability
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.AnnotatedConstruct
import javax.lang.model.element.AnnotationMirror
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.type.DeclaredType

import static io.github.joke.percolate.spi.type.Modifiability.MODIFIABLE
import static io.github.joke.percolate.spi.type.Modifiability.UNMODIFIABLE
import static io.github.joke.percolate.spi.type.Modifiability.VIEW

/** {@link ModifiabilityReader}: the mark that the annotations of the places of a type say. */
@Tag('unit')
class ModifiabilityReaderSpec extends Specification {

    @Subject
    ModifiabilityReader reader = new ModifiabilityReader()

    def 'the annotations #names of one place say #expected'() {
        AnnotatedConstruct construct = Mock()
        def mirrors = names.collect { annotation(it) }

        when:
        def found = reader.annotated([construct])

        then:
        1 * construct.annotationMirrors >> mirrors
        0 * _

        expect:
        found == Optional.ofNullable(expected)

        where:
        names                                | expected
        []                                   | null
        ['Unmodifiable']                     | UNMODIFIABLE
        ['Unmutable']                        | UNMODIFIABLE
        ['Immutable']                        | UNMODIFIABLE
        ['UnmodifiableView']                 | VIEW
        ['Modifiable']                       | MODIFIABLE
        ['Mutable']                          | MODIFIABLE
        ['Nullable']                         | null
        ['ReadOnly']                         | null
        ['Modifiable', 'Mutable']            | MODIFIABLE
        ['Immutable', 'Unmodifiable']        | UNMODIFIABLE
        ['Unmodifiable', 'UnmodifiableView'] | VIEW
        ['Modifiable', 'Unmodifiable']       | null
        ['Mutable', 'UnmodifiableView']      | null
    }

    def 'the annotations of one place count together'() {
        AnnotatedConstruct type = Mock()
        AnnotatedConstruct member = Mock()
        def modifiable = annotation('Mutable')
        def unmodifiable = annotation('Immutable')

        when:
        def found = reader.annotated([type, member])

        then:
        1 * type.annotationMirrors >> [modifiable]
        1 * member.annotationMirrors >> [unmodifiable]
        0 * _

        expect:
        found.empty
    }

    def 'the first place with an answer decides: #name'() {
        ModifiabilityReader subject = Spy()
        AnnotatedConstruct first = Mock()
        AnnotatedConstruct second = Mock()

        when:
        def read = subject.read([[first], [second]])

        then:
        1 * subject.annotated([first]) >> Optional.ofNullable(firstAnswer)
        (firstAnswer ? 0 : 1) * subject.annotated([second]) >> Optional.ofNullable(secondAnswer)
        1 * subject._
        0 * _

        expect:
        read == expected

        where:
        name                 | firstAnswer | secondAnswer | expected
        'the first'          | MODIFIABLE  | VIEW         | MODIFIABLE
        'the second'         | null        | VIEW         | VIEW
        'none, so no mark'   | null        | null         | MODIFIABLE
    }

    private AnnotationMirror annotation(final String simpleName) {
        def name = [toString: { -> simpleName }] as Name
        def element = [getSimpleName: { -> name }] as TypeElement
        def type = [asElement: { -> element }] as DeclaredType
        [getAnnotationType: { -> type }] as AnnotationMirror
    }
}
