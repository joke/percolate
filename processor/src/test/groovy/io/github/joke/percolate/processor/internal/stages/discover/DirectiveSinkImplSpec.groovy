package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.spi.Constraint
import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.Visibility
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.VariableElement

/**
 * {@link DirectiveSinkImpl} unit-tested directly: each reader call is collected as plain data, keyed by the dotted
 * target path it names, and every rejection is recorded already permanent.
 */
@Tag('unit')
class DirectiveSinkImplSpec extends Specification {

    @Subject
    DirectiveSinkImpl sink = new DirectiveSinkImpl()

    def 'bind records its target path, source path and subject as a bind'() {
        when:
        sink.bind(['address', 'street'], ['p', 'street'], Subjects.none())

        then:
        0 * _

        expect:
        sink.binds.size() == 1
        sink.binds[0].targetPath == ['address', 'street']
        sink.binds[0].sourcePath == ['p', 'street']
    }

    def 'input files each input under its dotted target path, in order'() {
        def first = DirectiveInput.scalar('k', '1', Subjects.none())
        def second = DirectiveInput.scalar('k', '2', Subjects.none())

        when:
        sink.input(['a', 'b'], first)
        sink.input(['a', 'b'], second)

        then:
        0 * _

        expect:
        sink.inputsByTarget == ['a.b': [first, second]]
    }

    def 'scopeInput records the parameter, name and visibility of the override'() {
        VariableElement parameter = Mock()

        when:
        sink.scopeInput(parameter, 'locale', Visibility.INHERITED)

        then:
        0 * _

        expect:
        sink.scopeInputOverrides.size() == 1
        sink.scopeInputOverrides[0].parameter.is(parameter)
        sink.scopeInputOverrides[0].name == 'locale'
        sink.scopeInputOverrides[0].visibility == Visibility.INHERITED
    }

    def 'constrain attaches each constraint to its dotted target path'() {
        Constraint constraint = { candidate, boundPorts -> Optional.empty() } as Constraint

        when:
        sink.constrain(['address'], constraint)

        then:
        0 * _

        expect:
        sink.constraintsByTarget == ['address': [constraint]]
    }

    def 'reject records a permanent diagnostic at the subject'() {
        when:
        sink.reject(Subjects.none(), 'no such accessor')

        then:
        0 * _

        expect:
        sink.rejections.size() == 1
        sink.rejections[0].message == 'no such accessor'
        sink.rejections[0].permanent
    }
}
