package io.github.joke.percolate.docs.mapall

import spock.lang.Specification
import spock.lang.Tag

/**
 * Backs the manual's page on {@code @MapAll}. The mappers are real source that the ordinary {@code compileTestJava}
 * task compiles.
 */
@Tag('integration')
class MapAllDocExampleSpec extends Specification {

    def 'the properties with equal names are mapped'() {
        def contact = new ContactMapperImpl().map(new Person('ann', 7, 'a@b'))

        expect:
        contact.name == 'ann'
        contact.age == 7L
        contact.email == 'a@b'
    }

    def 'two sources fill one object, and a declaration resolves the property of both'() {
        def delivery = new DeliveryMapperImpl().map(new Customer('c1', 'carl'), new Shipping('s1', 'rome'))

        expect:
        delivery.id == 'c1'
        delivery.name == 'carl'
        delivery.city == 'rome'
    }

    def 'a nested object is filled from its own source'() {
        def profile = new ProfileMapperImpl().map(new Account('ann', new Home('main', 'rome')))

        expect:
        profile.login == 'ann'
        profile.address.street == 'main'
        profile.address.city == 'rome'
    }
}
