package io.github.joke.percolate.spi

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/**
 * {@link DeclaredSource} is the type and the nullness of the one source of a demand. It can be absent as {@code null} or
 * as an empty {@code Optional}.
 */
@Tag('unit')
class DeclaredSourceSpec extends Specification {

    TypeMirror type = Mock()
    ResolveCtx ctx = Mock()

    def 'a #nullness source can be absent: #expected, if it is an Optional: #optional'() {
        when:
        def absent = new DeclaredSource(type, nullness).canBeAbsent(ctx)

        then:
        calls * ctx.isOptional(type) >> optional
        0 * _

        expect:
        absent == expected

        where:
        nullness             | optional | calls | expected
        Nullability.NULLABLE | false    | 0     | true
        Nullability.NON_NULL | false    | 1     | false
        Nullability.UNKNOWN  | false    | 1     | false
        Nullability.NON_NULL | true     | 1     | true
        Nullability.UNKNOWN  | true     | 1     | true
    }

    def 'a declared source is a value: equal by fields, hashing alike, printing its nullness'() {
        def source = new DeclaredSource(type, Nullability.NULLABLE)
        def same = new DeclaredSource(type, Nullability.NULLABLE)
        def other = new DeclaredSource(type, Nullability.UNKNOWN)

        when:
        def equal = source == same
        def unequal = source != other

        then:
        0 * _

        expect:
        equal
        unequal
        source.hashCode() == same.hashCode()
        source.toString().contains('NULLABLE')
    }
}
