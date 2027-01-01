package io.github.joke.percolate.builtins.reverse

import io.github.joke.percolate.spi.directive.DirectiveSink
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.AnnotationMirror
import javax.lang.model.element.AnnotationValue
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name

@Tag('unit')
class ReverseDirectiveReaderSpec extends Specification {

    ReverseDirectiveReader reader = new ReverseDirectiveReader()
    DirectiveSink sink = Mock()
    ExecutableElement method = Mock()
    AnnotationMirror mirror = Mock()

    def 'a written name is the first method'() {
        ExecutableElement member = Mock()
        Name name = Mock()
        AnnotationValue value = Mock()

        when:
        reader.readEntry(method, mirror, sink)

        then:
        1 * mirror.elementValues >> [(member): value]
        1 * member.simpleName >> name
        1 * name.toString() >> 'value'
        1 * value.value >> written
        1 * sink.reverse(expected) { Subjects.resolve(it, method).mirror.is(mirror) }
        0 * _

        where:
        written | expected
        'toDto' | Optional.of('toDto')
        ''      | Optional.empty()
    }

    def 'a missing name is no name'() {
        when:
        reader.readEntry(method, mirror, sink)

        then:
        1 * mirror.elementValues >> [:]
        1 * sink.reverse(Optional.empty()) { Subjects.resolve(it, method).element.is(method) }
        0 * _
    }
}
