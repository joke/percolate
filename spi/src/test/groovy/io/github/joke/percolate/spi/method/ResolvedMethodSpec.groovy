package io.github.joke.percolate.spi.method

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.type.TypeMirror

@Tag('unit')
class ResolvedMethodSpec extends Specification {

    ExecutableElement method = Mock()
    TypeMirror first = Mock()
    TypeMirror second = Mock()

    def 'two resolutions of one element are equal'() {
        def one = new ResolvedMethod(method, first, [first], [])
        def other = new ResolvedMethod(method, second, [second], [second])

        expect:
        one == other
        one.hashCode() == other.hashCode()
    }

    def 'resolutions of different elements are not equal'() {
        ExecutableElement otherMethod = Mock()

        expect:
        new ResolvedMethod(method, first, [], []) != new ResolvedMethod(otherMethod, first, [], [])
    }
}
