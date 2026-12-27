package io.github.joke.percolate.docs.unmapped

import spock.lang.Specification
import spock.lang.Tag

/**
 * Backs the manual's page on unmapped properties. The mapper is real source that the ordinary {@code compileTestJava}
 * task compiles.
 */
@Tag('integration')
class UnmappedDocExampleSpec extends Specification {

    def 'the mapper with a strict source maps the property that is read'() {
        def account = new AccountMapperImpl().map(new User('ann', 'secret'))

        expect:
        account.login == 'ann'
    }
}
