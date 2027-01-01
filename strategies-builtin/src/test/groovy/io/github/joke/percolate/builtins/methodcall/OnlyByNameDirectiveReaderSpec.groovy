package io.github.joke.percolate.builtins.methodcall

import io.github.joke.percolate.OnlyByName
import io.github.joke.percolate.spi.directive.CallableSink
import io.github.joke.percolate.spi.directive.DirectiveSink
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement

@Tag('unit')
class OnlyByNameDirectiveReaderSpec extends Specification {

    @Subject
    OnlyByNameDirectiveReader reader = new OnlyByNameDirectiveReader()

    ExecutableElement method = Mock()
    CallableSink sink = Mock()

    def 'a method with @OnlyByName is declared as called only by its name: #annotated'() {
        when:
        reader.readCallable(method, sink)

        then:
        1 * method.getAnnotation(OnlyByName) >> (annotated ? Stub(OnlyByName) : null)
        (annotated ? 1 : 0) * sink.onlyByName()
        0 * _

        where:
        annotated << [true, false]
    }

    def 'the annotation declares no mapping'() {
        DirectiveSink mappings = Mock()

        when:
        reader.readMethod(method, mappings)

        then:
        0 * _
    }
}
