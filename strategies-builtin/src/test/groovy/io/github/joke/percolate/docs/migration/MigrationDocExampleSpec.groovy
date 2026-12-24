package io.github.joke.percolate.docs.migration

import spock.lang.Specification
import spock.lang.Tag

/**
 * Backs the migration page: each method of {@code AccountMapper} restores a behaviour from before 2.0.0, and
 * {@code ProfileMapper} shows the solutions for code without null marking. Both are real source compiled by the ordinary
 * {@code compileTestJava} task through the real starter — no compile-testing.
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

    def 'in code without null marking, each solution handles the absent source'() {
        ProfileMapper profiles = new ProfileMapperImpl()

        when:
        def profile = profiles.map(
                new ProfileForm(null, null, null, Optional.empty(), [Optional.of('ada'), Optional.empty()]))

        then:
        0 * _

        expect:
        verifyAll(profile) {
            it.nickname == null
            it.country == 'unknown'
            it.title.text == ''
            it.website == null
            it.aliases == ['ada', null]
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
