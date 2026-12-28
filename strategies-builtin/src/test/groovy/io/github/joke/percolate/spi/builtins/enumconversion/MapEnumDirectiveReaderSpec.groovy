package io.github.joke.percolate.spi.builtins.enumconversion

import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Tag

/** What one {@code @MapEnum} entry becomes in a reverse. */
@Tag('unit')
class MapEnumDirectiveReaderSpec extends Specification {

    MapEnumDirectiveReader reader = new MapEnumDirectiveReader()

    def 'an entry has the slot of its source constant'() {
        expect:
        reader.entry('GREY', 'GRAY', Subjects.none()).slot == 'GREY'
    }

    def 'the reverse of #from -> #to is the exchanged entry'() {
        when:
        def reversal = reader.reversal(from, to, Subjects.none(), constants as Set, declared as Set)

        then:
        0 * _

        expect:
        reversal.replacement.get() == reader.entry(to, from, Subjects.none())
        reversal.slot == to

        where:
        from   | to     | constants        | declared
        'GREY' | 'GRAY' | ['GREY', 'RED']  | ['GREY']
        'X'    | 'Y'    | ['X', 'Y']       | ['X', 'Y']
        'A'    | 'A'    | ['A']            | ['A']
    }

    def 'an entry whose target also goes there by its name cannot be reversed'() {
        when:
        def reversal = reader.reversal('B', 'A', Subjects.none(), ['A', 'B'] as Set, ['B'] as Set)

        then:
        0 * _

        expect:
        !reversal.replacement.present
        reversal.slot == 'A'
        reversal.refusal.get() == '@MapEnum(source = "B", target = "A") cannot be reversed, because A also goes to A ' +
                'by its name. Add @MapEnum(source = "A", target = ...) to this method'
    }

    def 'constants that cannot be seen refuse the reverse'() {
        when:
        def reversal = reader.reversal('B', 'A', Subjects.none(), [] as Set, ['B'] as Set)

        then:
        0 * _

        expect:
        reversal.refusal.get().contains('the constants of the source are not known here')
    }
}
