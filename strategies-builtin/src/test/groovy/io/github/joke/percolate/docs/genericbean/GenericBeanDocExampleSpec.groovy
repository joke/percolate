package io.github.joke.percolate.docs.genericbean

import spock.lang.Specification
import spock.lang.Tag

/**
 * Backs the manual's mapper-structure "Generic beans and base classes" section. {@code OrderMapper} is real source
 * compiled by the ordinary {@code compileTestJava} task through the real starter — no compile-testing.
 */
@Tag('integration')
class GenericBeanDocExampleSpec extends Specification {

    def 'the members of a generic bean and of a generic base class have the types of their use'() {
        OrderMapper mapper = new OrderMapperImpl()
        def page = new Page<Order>()
        page.items = [new Order(7L, 'A-7')]

        expect:
        mapper.page(page).items*.id == [7L]
        mapper.page(page).items*.reference == ['A-7']
    }
}
