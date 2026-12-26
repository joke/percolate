package io.github.joke.percolate.processor.internal.stages.generate

import javax.lang.model.element.Name
import javax.lang.model.element.PackageElement
import javax.lang.model.element.TypeElement
import spock.lang.Specification
import spock.lang.Tag

import static javax.lang.model.element.ElementKind.CLASS
import static javax.lang.model.element.ElementKind.ENUM
import static javax.lang.model.element.ElementKind.INTERFACE
import static javax.lang.model.element.Modifier.FINAL
import static javax.lang.model.element.Modifier.PUBLIC

/**
 * {@link MapperTypeDecisions} unit-tested on plain inputs — the pure assembly decisions split out of
 * {@code AssembleMapperType}'s {@code TypeName.get(mirror)} render/{@code Filer}-write leaf: the finality of a
 * generated {@code public} member and of a parameter, and whether a mapper's {@code ElementKind} means the impl
 * {@code implements} or {@code extends}. No javac substrate — booleans and the {@code ElementKind} enum only.
 */
@Tag('unit')
class MapperTypeDecisionsSpec extends Specification {

    MapperTypeDecisions decisions = new MapperTypeDecisions()

    def 'publicModifiers is PUBLIC, plus FINAL exactly when the finality switch is on'() {
        when:
        def actual = decisions.publicModifiers(makeFinal).toList()

        then:
        0 * _

        expect:
        actual == expected

        where:
        makeFinal | expected
        false     | [PUBLIC]
        true      | [PUBLIC, FINAL]
    }

    def 'the implementation of a mapper is named after it'() {
        TypeElement mapper = Mock()
        PackageElement enclosing = Mock()
        Name name = Mock()

        when:
        def actual = decisions.implementationName(mapper)

        then:
        1 * mapper.enclosingElement >> enclosing
        1 * mapper.simpleName >> name
        1 * name.toString() >> 'OrderMapper'
        0 * _

        expect:
        actual == 'OrderMapperImpl'
    }

    def 'the name of a nested mapper has the names of its outer types'() {
        TypeElement mapper = Mock()
        TypeElement outer = Mock()
        PackageElement enclosing = Mock()
        Name inner = Mock()
        Name container = Mock()

        when:
        def actual = decisions.implementationName(mapper)

        then:
        1 * mapper.enclosingElement >> outer
        1 * outer.enclosingElement >> enclosing
        1 * mapper.simpleName >> inner
        1 * outer.simpleName >> container
        (1.._) * inner.toString() >> 'In'
        (1.._) * container.toString() >> 'Outer'
        0 * _

        expect:
        actual == 'Outer_InImpl'
    }

    def 'parameterModifiers is FINAL when on, and no modifier at all when off'() {
        when:
        def actual = decisions.parameterModifiers(makeFinal).toList()

        then:
        0 * _

        expect:
        actual == expected

        where:
        makeFinal | expected
        false     | []
        true      | [FINAL]
    }

    def 'isInterface is true only for an INTERFACE kind'() {
        when:
        def actual = decisions.isInterface(kind)

        then:
        0 * _

        expect:
        actual == expected

        where:
        kind      | expected
        INTERFACE | true
        CLASS     | false
        ENUM      | false
    }
}
