package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.spi.conversion.Place
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.ResolveCtx
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.key
import static io.github.joke.percolate.processor.test.Graphs.nullable
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * Why a step whose result does not fit the target is not used.
 */
@Tag('unit')
class ResultCheckSpec extends Specification {

    ResolveCtx ctx = Mock()
    @Subject
    ResultCheck check = new ResultCheck(ctx)

    Place place = Mock()

    def 'a rule without a result, or with one that fits, is not refused'() {
        when:
        def none = check.refusalOf(key(), rule('a'))
        def fitting = check.refusalOf(key(), rule('a').returning(type('Target')))

        then:
        1 * ctx.isAssignable(type('Target'), type('Target')) >> true
        0 * _

        expect:
        none.empty
        fitting.empty
    }

    def 'an unfit result is refused, only as a fallback if no premise reads the source'() {
        def subject = rule('m', 1, Premise.from(type('A'))).returning(type('B'))

        when:
        def refusal = check.refusalOf(key(source: type('A')), subject).get()

        then:
        1 * ctx.isAssignable(type('B'), type('Target')) >> false
        1 * ctx.fits(type('A'), type('A')) >> reads
        0 * _

        expect:
        refusal.fallback == !reads

        where:
        reads << [true, false]
    }

    def 'an ambient premise does not read the source'() {
        def subject = rule('m', 1, Premise.named('p', type('A'), 'k'))

        when:
        def reads = check.readsSource(key(source: type('A')), subject)

        then:
        0 * _

        expect:
        !reads
    }

    def 'a wrong type says what the result is and what is necessary'() {
        def reason = check.reason(place, type('B'), type('Target'))

        expect:
        reason == "' cannot produce null, because its result has the type B and Target is necessary"
        check.correction(place, type('B'), type('Target')) == 'Declare the same nullness, or add a method that converts it'
    }

    def 'a nullable result of a declared place names what the author can do'() {
        when:
        def reason = check.reason(place, nullable('B'), type('Target'))

        def correction = check.correction(place, nullable('B'), type('Target'))

        then:
        2 * place.declared >> true
        1 * place.description() >> 'the place'
        1 * place.element >> element
        0 * _

        expect:
        reason == "' cannot produce the place, because its result can be null and the target is not @Nullable"
        correction == 'Make the target @Nullable,' + extra + ' or use a method whose result is not @Nullable'

        where:
        element | extra
        false   | ' declare a defaultValue in @Map,'
        true    | ''
    }

    def 'a nullable result inside of a conversion is only not used'() {
        when:
        def reason = check.nullableResult(place)

        def correction = check.nullableCorrection(place)

        then:
        2 * place.declared >> false
        1 * place.description() >> 'the place'
        0 * _

        expect:
        reason == "' is not used for the place, because its result can be null and the next conversion does not accept null"
        correction == 'Use a method whose result is not @Nullable'
    }

    def 'the refusal text starts with the label of the rule'() {
        def subject = rule('m', 1).returning(type('B'))

        when:
        def refusal = check.refusalOf(key(), subject).get()
        def text = refusal.reason.apply(place).get()

        then:
        1 * ctx.isAssignable(type('B'), type('Target')) >> false
        1 * place.description() >> 'the place'
        0 * _

        expect:
        text.startsWith("'m' cannot produce the place, because its result has the type B")
    }

    def 'the advice for a declared target names a defaultValue only for a binding: element #isElement'() {
        when:
        def advice = check.nullableTarget(place, 'do this')

        then:
        1 * place.element >> isElement
        0 * _

        expect:
        advice == expected

        where:
        isElement | expected
        false     | 'Make the target @Nullable, declare a defaultValue in @Map, or do this'
        true      | 'Make the target @Nullable, or do this'
    }
}
