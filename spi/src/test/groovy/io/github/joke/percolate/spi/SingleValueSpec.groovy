package io.github.joke.percolate.spi

import io.github.joke.percolate.lib.javapoet.CodeBlock
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/** {@link SingleValue}: one expression stands for the port, and everything else comes from the operation. */
@Tag('unit')
class SingleValueSpec extends Specification {

    IncomingValues inputs = Mock()
    def value = CodeBlock.of('present')
    def single = new SingleValue(value, inputs)

    def 'each question for the port gives the value'() {
        when:
        def answers = [single.single(), single.byGroupPosition(0), single.byName('value')]

        then:
        0 * _

        expect:
        answers == [value, value, value]
    }

    def 'members and lambda names come from the operation'() {
        TypeMirror type = Mock()
        def reference = CodeBlock.of('FORMAT')

        when:
        def answers = [single.member('key'), single.lambdaName(type)]

        then:
        1 * inputs.member('key') >> reference
        1 * inputs.lambdaName(type) >> 'x'
        0 * _

        expect:
        answers == [reference, 'x']
    }
}
