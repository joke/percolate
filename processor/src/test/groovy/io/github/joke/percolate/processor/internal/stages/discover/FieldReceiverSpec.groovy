package io.github.joke.percolate.processor.internal.stages.discover

import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class FieldReceiverSpec extends Specification {

    def 'the receiver of a used type renders its field through this'() {
        def receiver = new FieldReceiver('customerMapper')

        when:
        def rendered = receiver.asExpression().toString()

        then:
        0 * _

        expect:
        rendered == 'this.customerMapper'
    }
}
