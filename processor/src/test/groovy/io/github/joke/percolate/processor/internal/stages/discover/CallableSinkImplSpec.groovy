package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.model.ScopeInputOverride
import io.github.joke.percolate.spi.directive.Visibility
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.VariableElement

/** What the readers declare about one method, as data. */
@Tag('unit')
class CallableSinkImplSpec extends Specification {

    CallableSinkImpl sink = new CallableSinkImpl()

    def 'scopeInput records the parameter, name and visibility'() {
        VariableElement parameter = Mock()

        when:
        sink.scopeInput(parameter, 'locale', Visibility.INHERITED)

        then:
        0 * _

        expect:
        sink.declarations().scopeInputs == [new ScopeInputOverride(parameter, 'locale', Visibility.INHERITED)]
    }

    def 'onlyByName is recorded: #declared'() {
        if (declared) {
            sink.onlyByName()
        }

        expect:
        sink.declarations().onlyByName == declared

        where:
        declared << [true, false]
    }
}
