package io.github.joke.percolate.docs.genericbase

import spock.lang.Specification
import spock.lang.Tag

/**
 * Backs the manual's mapper-structure "Generic base types" section. {@code CustomerMapper} is real source compiled by
 * the ordinary {@code compileTestJava} task through the real starter — no compile-testing.
 */
@Tag('integration')
class GenericBaseDocExampleSpec extends Specification {

    def 'the mapper implements the inherited method with its own type arguments'() {
        CustomerMapper mapper = new CustomerMapperImpl()

        expect:
        mapper.toView(new Customer('Ada')).name == 'Ada'
    }
}
