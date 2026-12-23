package io.github.joke.percolate.spi

import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class NullabilitySpec extends Specification {

    def 'enum declares exactly three constants in documented order'() {
        when:
        def constants = Nullability.values()

        then:
        0 * _

        expect:
        constants == [
                Nullability.NULLABLE,
                Nullability.NON_NULL,
                Nullability.UNKNOWN,
        ] as Nullability[]
    }

    def 'join absorbs NULLABLE on the left'() {
        when:
        def result = Nullability.join(Nullability.NULLABLE, other)

        then:
        0 * _

        expect:
        result == Nullability.NULLABLE

        where:
        other << [Nullability.NULLABLE, Nullability.NON_NULL, Nullability.UNKNOWN]
    }

    def 'join absorbs NULLABLE on the right'() {
        when:
        def result = Nullability.join(other, Nullability.NULLABLE)

        then:
        0 * _

        expect:
        result == Nullability.NULLABLE

        where:
        other << [Nullability.NULLABLE, Nullability.NON_NULL, Nullability.UNKNOWN]
    }

    def 'join propagates uncertainty when NON_NULL meets UNKNOWN'() {
        when:
        def nonNullFirst = Nullability.join(Nullability.NON_NULL, Nullability.UNKNOWN)
        def unknownFirst = Nullability.join(Nullability.UNKNOWN, Nullability.NON_NULL)

        then:
        0 * _

        expect:
        nonNullFirst == Nullability.UNKNOWN
        unknownFirst == Nullability.UNKNOWN
    }

    def 'join of two equal non-NULLABLE values is identity'() {
        when:
        def nonNull = Nullability.join(Nullability.NON_NULL, Nullability.NON_NULL)
        def unknown = Nullability.join(Nullability.UNKNOWN, Nullability.UNKNOWN)

        then:
        0 * _

        expect:
        nonNull == Nullability.NON_NULL
        unknown == Nullability.UNKNOWN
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
        Nullability.NULLABLE | Nullability.UNKNOWN  | true
        Nullability.NULLABLE | Nullability.NON_NULL | false
        Nullability.UNKNOWN  | Nullability.NULLABLE | true
        Nullability.UNKNOWN  | Nullability.UNKNOWN  | true
        Nullability.UNKNOWN  | Nullability.NON_NULL | true
        Nullability.NON_NULL | Nullability.NULLABLE | true
        Nullability.NON_NULL | Nullability.UNKNOWN  | true
        Nullability.NON_NULL | Nullability.NON_NULL | true
    }

    def 'either is true when the receiver is on either side'() {
        when:
        def leftReceiver = Nullability.NULLABLE.either(Nullability.NULLABLE, Nullability.NON_NULL)
        def rightReceiver = Nullability.NULLABLE.either(Nullability.NON_NULL, Nullability.NULLABLE)
        def unknownBoth = Nullability.UNKNOWN.either(Nullability.UNKNOWN, Nullability.UNKNOWN)

        then:
        0 * _

        expect:
        verifyAll {
            leftReceiver
            rightReceiver
            unknownBoth
        }
    }

    def 'either is false when the receiver is on neither side'() {
        when:
        def nullableNeither = Nullability.NULLABLE.either(Nullability.NON_NULL, Nullability.UNKNOWN)
        def unknownNeither = Nullability.UNKNOWN.either(Nullability.NULLABLE, Nullability.NON_NULL)

        then:
        0 * _

        expect:
        !nullableNeither
        !unknownNeither
    }
}
