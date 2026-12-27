package io.github.joke.percolate.processor

import io.github.joke.percolate.spi.CompilerOption
import io.github.joke.percolate.spi.ExpansionStrategy
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.annotation.processing.Messager
import javax.tools.Diagnostic
import java.util.stream.Stream

/**
 * The check of the values of the options, of the processor and of the strategies.
 */
@Tag('unit')
class OptionCheckSpec extends Specification {

    ExpansionStrategy first = Mock()
    ExpansionStrategy second = Mock()
    Messager messager = Mock()

    @Subject
    OptionCheck check = new OptionCheck([first, second], messager)

    def scale = CompilerOption.oneOf('money.scale', '2', '4')

    def 'the options of the strategies are known by name, each one time'() {
        when:
        def names = check.strategyOptions()

        then:
        1 * first.options() >> Stream.of(scale)
        1 * second.options() >> Stream.of(scale, CompilerOption.anyValue('other'))
        0 * _

        expect:
        names == ['money.scale', 'other'] as Set
    }

    def 'a value that an option does not take is one error, also if two strategies declare the option'() {
        when:
        check.check(['money.scale': '3', 'percolate.docTags': 'true', 'unknown': 'x'])

        then:
        1 * first.options() >> Stream.of(scale)
        1 * second.options() >> Stream.of(scale)
        1 * messager.printMessage(Diagnostic.Kind.ERROR, "the option money.scale has the value '3'. It takes 2 or 4")
        0 * _
    }

    def 'an option of the processor is checked, also without a value'() {
        when:
        check.check(Collections.singletonMap('percolate.docTags', null))

        then:
        1 * first.options() >> Stream.empty()
        1 * second.options() >> Stream.empty()
        1 * messager.printMessage(
                Diagnostic.Kind.ERROR, 'the option percolate.docTags has no value. It takes true or false')
        0 * _
    }

    def 'the processor checks each of its options with a fixed list of values'() {
        expect:
        check.own().map { it.name }.toList() as Set == [
                'percolate.debug.graphs',
                'percolate.locals.final',
                'percolate.locals.var',
                'percolate.parameters.final',
                'percolate.methods.final',
                'percolate.classes.final',
                'percolate.docTags',
                'percolate.helpers.static',
                'percolate.nullness.default',
                'percolate.nullness.unreadable',
                'percolate.helpers.visibility',
                'percolate.unmapped.target',
                'percolate.unmapped.source',
        ] as Set
    }
}
