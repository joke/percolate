package io.github.joke.percolate.docs.migration

import spock.lang.Specification
import spock.lang.Tag

/**
 * Backs the migration page: each method of {@code AccountMapper} restores a behaviour from before 2.0.0. It is real
 * source compiled by the ordinary {@code compileTestJava} task through the real starter — no compile-testing.
 */
@Tag('integration')
class MigrationDocExampleSpec extends Specification {

    AccountMapper mapper = new AccountMapperImpl()

    def 'empty elements and null results are left out, as before'() {
        def phone = new Phone()
        def email = new Email()

        when:
        def account = mapper.map(new AccountForm('ada', Optional.of(phone), [Optional.of(email), Optional.empty()], [1, 0]))

        then:
        0 * _

        expect:
        verifyAll(account) {
            it.owner == 'ada'
            it.phone.is(phone)
            emails == [email]
            groups*.id == [1]
        }
    }

    def 'an absent #what throws, as before'() {
        when:
        mapper.map(new AccountForm(owner, phone, [], []))

        then:
        thrown(expected)
        0 * _

        where:
        what    | owner | phone                    | expected
        'owner' | null  | Optional.of(new Phone()) | NullPointerException
        'phone' | 'ada' | Optional.empty()         | NoSuchElementException
    }
}
