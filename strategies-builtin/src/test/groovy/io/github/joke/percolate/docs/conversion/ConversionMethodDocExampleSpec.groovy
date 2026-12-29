package io.github.joke.percolate.docs.conversion

import spock.lang.Specification
import spock.lang.Tag

/**
 * Backs the manual's conversion-methods page. {@code CustomerMapper} is real source compiled by the ordinary
 * {@code compileTestJava} task through the real starter — no compile-testing. {@code map} needs an
 * {@code AddressView} for the nested {@code address} field, and reuses the sibling {@code toView} method as the
 * conversion rather than inlining the assembly.
 */
@Tag('integration')
class ConversionMethodDocExampleSpec extends Specification {

    def 'map reuses the sibling conversion method for the nested address field'() {
        def mapper = new CustomerMapperImpl()

        expect:
        mapper.map(new Customer(new Address('Elm Street'))).address.street == 'Elm Street'
    }

    def 'the conversion method is independently callable and generated'() {
        def mapper = new CustomerMapperImpl()

        expect:
        mapper.toView(new Address('Oak Street')).street == 'Oak Street'
    }

    def 'a subtype feeds its supertype, and the method with the more specific parameter converts the note'() {
        def invoice = new Invoice(12.5G, [1, 2], new StringBuilder('Deliver before noon'))

        when:
        def view = new InvoiceMapperImpl().map(invoice)

        then:
        0 * _

        expect:
        verifyAll(view) {
            total == 12.5G
            quantities == [1, 2]
            note == 'Deliver be'
        }
    }

    def 'using selects the method, also for equal types and for a list'() {
        def product = new Product(new UUID(0x1234567800000000L, 1), 'lamp', ['red', 'glass'])

        when:
        def view = new ProductMapperImpl().map(product)

        then:
        0 * _

        expect:
        verifyAll(view) {
            id == '12345678'
            name == 'LAMP'
            tags == ['glass', 'red']
        }
    }

    def 'without a source, the parameters get their values by name'() {
        when:
        def view = new ProfileMapperImpl().map(new Account('ann'), new Settings('en'))

        then:
        0 * _

        expect:
        view.label == 'ann (en)'
    }

    def 'the declared type selects the overload, not the value'() {
        def mapper = new GreetingMapperImpl()

        expect:
        mapper.duck(new Duck(), 'ann') == 'Quack, duck of ann'
        mapper.pet(new Duck(), 'ann') == 'Hello, pet of ann'
    }
}
