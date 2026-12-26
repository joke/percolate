package io.github.joke.percolate.docs.optionals

import spock.lang.Specification
import spock.lang.Tag

/**
 * Backs the manual's Optionals chapter. {@code PreferencesMapper} is real source compiled by the ordinary
 * {@code compileTestJava} task through the real starter — no compile-testing. Each method witnesses one
 * Optional mechanism: wrapping a nullable scalar, and unwrapping into both a non-null and a nullable target.
 */
@Tag('integration')
class OptionalsDocExampleSpec extends Specification {

    PreferencesMapper mapper = new PreferencesMapperImpl()

    def 'wrapBio lifts a present scalar into a present Optional'() {
        when:
        def bio = mapper.wrapBio('hello')

        then:
        0 * _

        expect:
        bio == Optional.of('hello')
    }

    def 'wrapBio lifts a null scalar into an empty Optional, via ofNullable'() {
        when:
        def bio = mapper.wrapBio(null)

        then:
        0 * _

        expect:
        bio == Optional.empty()
    }

    def 'unwrapHandle collapses a present Optional into its value'() {
        when:
        def handle = mapper.unwrapHandle(Optional.of('ada'))

        then:
        0 * _

        expect:
        handle == 'ada'
    }

    def 'unwrapHandle gives the default for an empty Optional, via orElse'() {
        when:
        def handle = mapper.unwrapHandle(Optional.empty())

        then:
        0 * _

        expect:
        handle == 'anonymous'
    }

    def 'unwrapAge collapses a present Optional into its value'() {
        when:
        def age = mapper.unwrapAge(Optional.of(36))

        then:
        0 * _

        expect:
        age == 36
    }

    def 'unwrapAge collapses an absent Optional into null, via orElse(null)'() {
        when:
        def age = mapper.unwrapAge(Optional.empty())

        then:
        0 * _

        expect:
        age == null
    }
}
