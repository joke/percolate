package io.github.joke.percolate.processor.nullability

import io.github.joke.percolate.TypeAnnotationProbe
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.AnnotationMirror
import javax.lang.model.element.ElementKind
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror
import javax.lang.model.util.Elements

@Tag('unit')
class HiddenTypeAnnotationsSpec extends Specification {

    Elements elements = Mock()

    def 'type annotations are hidden only if the annotation of the probe is missing: #annotations.size() found'() {
        TypeElement probe = Mock()
        ExecutableElement method = Mock()
        TypeMirror result = Mock()

        when:
        def hidden = new HiddenTypeAnnotations(elements).hidden

        then:
        1 * elements.getTypeElement(TypeAnnotationProbe.canonicalName) >> probe
        1 * probe.enclosedElements >> [method]
        (1.._) * method.kind >> ElementKind.METHOD
        1 * method.returnType >> result
        1 * result.annotationMirrors >> annotations
        0 * _

        expect:
        hidden == expected

        where:
        annotations              || expected
        []                       || true
        [Mock(AnnotationMirror)] || false
    }

    def 'nothing is hidden if the probe is not on the classpath'() {
        when:
        def hidden = new HiddenTypeAnnotations(elements).probe()

        then:
        1 * elements.getTypeElement(TypeAnnotationProbe.canonicalName) >> null
        0 * _

        expect:
        !hidden
    }

    def 'the compiler is asked one time'() {
        HiddenTypeAnnotations subject = Spy(constructorArgs: [elements])

        when:
        def answers = [subject.hidden, subject.hidden]

        then:
        1 * subject.probe() >> true
        2 * subject._
        0 * _

        expect:
        answers == [true, true]
    }
}
