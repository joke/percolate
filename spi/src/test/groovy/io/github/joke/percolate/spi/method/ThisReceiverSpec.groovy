package io.github.joke.percolate.spi.method

import io.github.joke.percolate.lib.javapoet.CodeBlock
import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class ThisReceiverSpec extends Specification {

    def 'INSTANCE renders the this expression'() {
        when:
        def expression = ThisReceiver.INSTANCE.asExpression()

        then:
        0 * _

        expect:
        expression == CodeBlock.of('this')
    }
}
