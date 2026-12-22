package io.github.joke.percolate.docs.usedmappers

import spock.lang.Specification
import spock.lang.Tag

import java.time.LocalDate

/**
 * Backs the manual's "Used mappers" page. {@code OrderMapper} is real source compiled by the ordinary
 * {@code compileTestJava} task through the real starter — no compile-testing.
 */
@Tag('integration')
class UsedMappersDocExampleSpec extends Specification {

    def 'a new mapper creates its used mapper and helper'() {
        OrderMapper mapper = new OrderMapperImpl()

        when:
        def view = mapper.map(new Order(new Customer('Ada'), LocalDate.of(2026, 3, 1)))

        then:
        0 * _

        expect:
        view.customer.name == 'Ada'
        view.date == '1.3.2026'
    }

    def 'the mapper uses the instances it is given'() {
        CustomerMapper customerMapper = Mock()
        OrderMapper mapper = new OrderMapperImpl(customerMapper, new DateHelper())
        def customer = new Customer('Ada')

        when:
        def view = mapper.map(new Order(customer, LocalDate.of(2026, 3, 1)))

        then:
        1 * customerMapper.map(customer) >> new CustomerView('supplied')
        0 * _

        expect:
        view.customer.name == 'supplied'
    }
}
