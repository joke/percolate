package io.github.joke.percolate.spi.type

import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class NullabilitySpec extends Specification {

    def 'enum declares exactly two constants in documented order'() {
        when:
        def constants = Nullability.values()

        then:
        0 * _

        expect:
        constants == [Nullability.NULLABLE, Nullability.NON_NULL] as Nullability[]
    }

    def 'a #nullness value fits a #demanded demand: #expected'() {
        when:
        def fits = nullness.fits(demanded)

        then:
        0 * _

        expect:
        fits == expected

        where:
        nullness             | demanded             | expected
        Nullability.NULLABLE | Nullability.NULLABLE | true
        Nullability.NULLABLE | Nullability.NON_NULL | false
        Nullability.NON_NULL | Nullability.NULLABLE | true
        Nullability.NON_NULL | Nullability.NON_NULL | true
    }
}
