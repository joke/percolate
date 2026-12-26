package io.github.joke.percolate.docs.extending

import reactor.core.publisher.Mono
import spock.lang.Specification
import spock.lang.Tag

/**
 * Backs the manual's Extending (SPI) page. {@code PreferenceMapper} is real source compiled by the ordinary
 * {@code compileTestJava} task through the real starter plus {@code reactor} — a genuine, separately
 * shipped strategy module added exactly as a consumer would, proving a third-party strategy needs no special
 * engine wiring: it is simply discovered via {@code ServiceLoader} and its operations participate like a
 * built-in's.
 */
@Tag('integration')
class ExtendingDocExampleSpec extends Specification {

    PreferenceMapper mapper = new PreferenceMapperImpl()

    def 'a Mono with a value gives that value in an Optional'() {
        when:
        def value = mapper.wrap(Mono.just('ada')).block()

        then:
        0 * _

        expect:
        value == Optional.of('ada')
    }

    def 'an empty Mono gives an empty Optional'() {
        when:
        def value = mapper.wrap(Mono.empty()).block()

        then:
        0 * _

        expect:
        value == Optional.empty()
    }
}
