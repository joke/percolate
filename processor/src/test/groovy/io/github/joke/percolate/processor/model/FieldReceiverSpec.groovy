package io.github.joke.percolate.processor.model

import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class FieldReceiverSpec extends Specification {

    def 'the receiver of a used type renders its field through this and keeps its position in uses'() {
        def receiver = new FieldReceiver('customerMapper', 2)

        when:
        def rendered = receiver.asExpression().toString()

        then:
        0 * _

        expect:
        rendered == 'this.customerMapper'
        receiver.position == 2
    }
}
