package io.github.joke.percolate.docs.temporal

import spock.lang.Specification
import spock.lang.Tag

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Backs the manual's temporal-mapping page. {@code TemporalMapper} is real source compiled by the ordinary
 * {@code compileTestJava} task through the real starter — no compile-testing. Exercises the two-hub composition,
 * the zone bridge's precedence, and {@code @Map(format = …)} parse/render round-trips.
 */
@Tag('integration')
class TemporalMappingDocExampleSpec extends Specification {

    def mapper = new TemporalMapperImpl()
    def instantText = new InstantTextMapperImpl()

    @SuppressWarnings('NoJavaUtilDate') // java.util.Date is the type under test — an auto-roster absolute spoke
    def 'a same-family spoke composes through the Instant hub with no truncation'() {
        def date = new Date(1_752_230_400_000L)

        when:
        def instant = mapper.toInstant(date)

        then:
        0 * _

        expect:
        instant == date.toInstant()
    }

    def 'a cross-spoke absolute pair composes through Instant, preserving the instant'() {
        // java.util.Date has only millisecond resolution, so the source instant is pinned to a millisecond boundary
        def offsetDateTime = Instant.ofEpochMilli(1_752_230_400_000L).atOffset(ZoneOffset.ofHours(3))

        when:
        def result = mapper.toDate(offsetDateTime)

        then:
        0 * _

        expect:
        result.toInstant() == offsetDateTime.toInstant()
    }

    def 'crossing families with no zone declared defers to the runtime default zone'() {
        def instant = Instant.ofEpochMilli(1_752_230_400_000L)

        when:
        def localDateTime = mapper.toLocalDateTime(instant)

        then:
        0 * _

        expect:
        localDateTime == instant.atZone(ZoneId.systemDefault()).toLocalDateTime()
    }

    def 'a directive-declared zone is frozen into the generated code'() {
        def instant = Instant.ofEpochMilli(1_752_230_400_000L)

        when:
        def berlinTime = mapper.toBerlinTime(instant)

        then:
        0 * _

        expect:
        berlinTime == instant.atZone(ZoneId.of('Europe/Berlin')).toLocalDateTime()
    }

    def '@Map(format) parses a String into a LocalDate via the hoisted formatter'() {
        when:
        def date = mapper.parseDate('2026-07-11')

        then:
        0 * _

        expect:
        date == LocalDate.of(2026, 7, 11)
    }

    def '@Map(format) renders a LocalDate as a String via the same hoisted formatter'() {
        when:
        def text = mapper.formatDate(LocalDate.of(2026, 7, 11))

        then:
        0 * _

        expect:
        text == '2026-07-11'
    }

    def '@Map(format) parses the text #text into the Instant #expected'() {
        when:
        def instant = instantText.parseInstant(text)

        then:
        0 * _

        expect:
        instant == Instant.parse(expected)

        where:
        text                     | expected
        '2026-07-11 14:30'       | '2026-07-11T12:30:00Z'
        '2026-07-11 14:30+09:00' | '2026-07-11T05:30:00Z'
    }

    def '@Map(format) renders an Instant in the declared zone, and the text gives the same Instant again'() {
        def instant = Instant.parse('2026-07-11T12:30:00Z')

        when:
        def text = instantText.formatInstant(instant)
        def parsed = instantText.parseInstant(text)

        then:
        0 * _

        expect:
        text == '2026-07-11 14:30+02:00'
        parsed == instant
    }
}
