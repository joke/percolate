package io.github.joke.percolate.spi.builtins.temporal

import spock.lang.Specification
import spock.lang.Tag

/**
 * Whether a text that an author wrote is a zone or a pattern.
 */
@Tag('unit')
class TemporalValuesSpec extends Specification {

    TemporalValues values = new TemporalValues()

    def '#zone is a zone: #expected'() {
        expect:
        values.isZone(zone) == expected

        where:
        zone            | expected
        'Europe/Berlin' | true
        '+01:00'        | true
        'Europ/Berlin'  | false
        'not a zone'    | false
    }

    def 'DateTimeFormatter and SimpleDateFormat each take their own patterns: #pattern'() {
        expect:
        values.timeFormatterProblem(pattern).empty == time
        values.dateFormatProblem(pattern).empty == date

        where:
        pattern      | time  | date
        'yyyy-MM-dd' | true  | true
        '{'          | false | true
        'bbbb'       | false | false
    }

    def 'a problem names the pattern and the formatter'() {
        expect:
        values.timeFormatterProblem('{').get().startsWith('format "{" is not a pattern of java.time.format.DateTimeFormatter: ')
        values.dateFormatProblem('b').get().startsWith('format "b" is not a pattern of java.text.SimpleDateFormat: ')
        values.dateFormatProblem('b').get().endsWith(": Illegal pattern character 'b'")
    }
}
