package io.github.joke.percolate.processor

import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.TypeElement

/**
 * What a diagnostic says about a mapper and its methods.
 */
@Tag('unit')
class MapperContextSpec extends Specification {

    TypeElement mapperType = Mock()
    def context = new MapperContext(mapperType)

    def 'a diagnostic without a method: an error is one of the mapper, #severity'() {
        def diagnostic = Diagnostic."$severity"(Subjects.none(), 'text')

        when:
        context.report(diagnostic)

        then:
        0 * _

        expect:
        context.mapperError == mapperError
        context.hasErrors() == mapperError
        context.diagnostics == [diagnostic]

        where:
        severity  | mapperError
        'error'   | true
        'warning' | false
    }

    def 'an error of the mapper stays one after a warning'() {
        when:
        context.report(Diagnostic.error(Subjects.none(), 'first'))
        context.report(Diagnostic.warning(Subjects.none(), 'second'))

        then:
        0 * _

        expect:
        context.mapperError
        context.diagnostics*.message == ['first', 'second']
    }

    def 'a diagnostic of a method breaks only that method'() {
        ExecutableElement broken = Mock()
        ExecutableElement other = Mock()

        when:
        context.report(broken, Diagnostic.error(Subjects.none(), 'text'))

        then:
        0 * _

        expect:
        context.isBroken(broken)
        !context.isBroken(other)
        !context.mapperError
        context.hasErrors()
    }
}
