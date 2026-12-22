package io.github.joke.percolate.docs.nullness

import spock.lang.Specification
import spock.lang.Tag

/**
 * Backs the manual's Defaults & nullness chapter. {@code OrderMapper} is real source compiled by the
 * ordinary {@code compileTestJava} task through the real starter — no compile-testing. Witnesses the
 * {@code NULLABLE -> NON_NULL} crossing guard: a {@code @Nullable}-declared source with no {@code defaultValue}
 * is guarded by a {@code requireNonNull} check naming the target slot. {@code ShipmentMapper} witnesses the same rule for
 * the result of a conversion method.
 */
@Tag('integration')
class NullnessDocExampleSpec extends Specification {

    OrderMapper mapper = new OrderMapperImpl()

    def 'a present trackingCode flows through unguarded'() {
        when:
        def trackingCode = mapper.map(new OrderForm('ABC123')).trackingCode

        then:
        0 * _

        expect:
        trackingCode == 'ABC123'
    }

    def 'an absent trackingCode throws, naming the slot in the message'() {
        when:
        mapper.map(new OrderForm(null))

        then:
        def error = thrown(NullPointerException)
        0 * _

        expect:
        error.message == "source for slot 'trackingCode' is null but target is non-null"
    }

    def 'a found carrier is mapped, and the list leaves out the unknown one'() {
        ShipmentMapper shipments = new ShipmentMapperImpl()

        when:
        def shipment = shipments.map(form('DHL', 1))

        then:
        0 * _

        expect:
        verifyAll(shipment) {
            carrier.name == 'DHL'
            previousCarrier == null
            status == 'SENT'
            carriers*.name == ['DHL']
        }
    }

    def 'a null status result gives the default'() {
        ShipmentMapper shipments = new ShipmentMapperImpl()

        when:
        def shipment = shipments.map(form('DHL', 2))

        then:
        0 * _

        expect:
        shipment.status == 'UNKNOWN'
    }

    def 'an unknown carrier throws, naming the slot in the message'() {
        ShipmentMapper shipments = new ShipmentMapperImpl()

        when:
        shipments.map(form('none', 1))

        then:
        def error = thrown(NullPointerException)
        0 * _

        expect:
        error.message == "source for slot 'carrier' is null but target is non-null"
    }

    private ShipmentForm form(final String carrier, final int status) {
        def unknown = new CarrierCode('none')
        new ShipmentForm(new CarrierCode(carrier), unknown, new StatusCode(status), [new CarrierCode('DHL'), unknown])
    }
}
