package io.github.joke.percolate.docs.nullness

import spock.lang.Specification
import spock.lang.Tag

/**
 * Backs the manual's Defaults & nullness chapter. {@code OrderMapper} is real source compiled by the ordinary
 * {@code compileTestJava} task through the real starter — no compile-testing. It has one binding for each solution of a
 * source that can be null: a nullable target, a default, and a method that accepts null. {@code ShipmentMapper} has the
 * same rule for the result of a conversion method, and {@code SurveyMapper} for the elements of a container.
 */
@Tag('integration')
class NullnessDocExampleSpec extends Specification {

    OrderMapper mapper = new OrderMapperImpl()
    ShipmentMapper shipments = new ShipmentMapperImpl()

    def 'present values are converted'() {
        when:
        def order = mapper.map(new OrderForm('ABC123', 'shop', 9))

        then:
        0 * _

        expect:
        verifyAll(order) {
            trackingCode.value == 'ABC123'
            channel == 'shop'
            priority == Priority.HIGH
        }
    }

    def 'null passes the conversion, gives the default, or reaches the method that accepts it'() {
        when:
        def order = mapper.map(new OrderForm(null, null, null))

        then:
        0 * _

        expect:
        verifyAll(order) {
            trackingCode == null
            channel == 'web'
            priority == Priority.NORMAL
        }
    }

    def 'a null conversion result stays null, gives an empty Optional, or gives the default'() {
        when:
        def shipment = shipments.map(form('none', 2))

        then:
        0 * _

        expect:
        verifyAll(shipment) {
            carrier == null
            nextCarrier.empty
            status == 'UNKNOWN'
        }
    }

    def 'a list that permits null keeps each element'() {
        when:
        def shipment = shipments.map(form('DHL', 1))

        then:
        0 * _

        expect:
        verifyAll(shipment) {
            carrier.name == 'DHL'
            nextCarrier.get().name == 'DHL'
            status == 'SENT'
            carriers*.name == ['DHL', null]
        }
    }

    def 'a null element stays null, and a method of the author removes or replaces it'() {
        def survey = new Survey([new Answer(1), null], ['good', null], [Ada: '101', Bob: null])
        SurveyMapper surveys = new SurveyMapperImpl()

        when:
        def result = surveys.map(survey)

        then:
        0 * _

        expect:
        verifyAll(result) {
            scores*.value == [10, null]
            comments == ['good']
            rooms == [Ada: '101', Bob: 'unknown']
        }
    }

    private ShipmentForm form(final String carrier, final int status) {
        def code = new CarrierCode(carrier)
        new ShipmentForm(code, code, new StatusCode(status), [new CarrierCode('DHL'), new CarrierCode('none')])
    }
}
