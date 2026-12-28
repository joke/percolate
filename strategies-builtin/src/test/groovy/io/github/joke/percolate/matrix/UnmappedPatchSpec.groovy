package io.github.joke.percolate.matrix

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Compilations.compile
import static io.github.joke.percolate.matrix.Compilations.errors
import static io.github.joke.percolate.matrix.Compilations.warnings

/**
 * What the check of the source says for a mapping with an {@code over}: a value of the patch is never lost, and a value
 * that is replaced is not reported.
 */
@Tag('integration')
class UnmappedPatchSpec extends Specification {

    private static final List<String> TYPES = [
            'public record Current(String id, String firstName, String lastName, String notes) {}',
            'public record Patch(String firstName, String surname) {}',
            'public record Human(String id, String firstName, String lastName) {}',
    ]

    private static final String OVER = '@MapAll(source = "patch", over = "current") '
    private static final String METHOD = 'Human map(Current current, Patch patch);'
    private static final String RENAMED = '@Map(target = "lastName", source = "patch.surname") '
    private static final String LEFT_OUT = '@Ignore(source = "patch.surname") '
    private static final String ERROR = '@Unmapped(source = Unmapped.Level.ERROR) '
    private static final String WARN = '@Unmapped(source = Unmapped.Level.WARN) '
    private static final String IGNORE = '@Unmapped(source = Unmapped.Level.IGNORE) '

    private static final String LOST = 'map(m.Current,m.Patch): nothing reads \'patch.surname\' of Patch. Map it with ' +
            '@Map(target = "...", source = "patch.surname"), or leave it out with @Ignore(source = "patch.surname")'

    def 'a value of a patch is never lost, with the level of #place'() {
        def mapper = "@Mapper ${atMapper}public interface TheMapper { ${OVER}${atMethod}${METHOD} }".toString()
        def compilation = compile(options, [mapper] + TYPES)

        expect:
        errors(compilation).contains(LOST)
        errors(compilation).size() == count
        warnings(compilation).every { it.contains('current.notes') }

        where:
        place               | options                                | atMapper | atMethod | count
        'the default'       | []                                     | ''       | ''       | 1
        'the method, ignore' | []                                    | ''       | IGNORE   | 1
        'the method, warn'  | []                                     | ''       | WARN     | 1
        'the method, error' | []                                     | ''       | ERROR    | 2
        'the mapper, ignore' | []                                    | IGNORE   | ''       | 1
        'the option, ignore' | ['-Apercolate.unmapped.source=ignore'] | ''       | ''       | 1
    }

    def 'the value is left out or read, and the mapper compiles: #declaration'() {
        def mapper = "@Mapper public interface TheMapper { ${OVER}${declaration}${METHOD} }".toString()
        def compilation = compile([], [mapper] + TYPES)

        expect:
        errors(compilation) == []
        warnings(compilation) == []

        where:
        declaration << [LEFT_OUT, RENAMED]
    }

    def 'the current object keeps the level: #level'() {
        def mapper = "@Mapper public interface TheMapper { ${OVER}${RENAMED}${level}${METHOD} }".toString()
        def compilation = compile([], [mapper] + TYPES)
        def message = 'map(m.Current,m.Patch): nothing reads \'current.notes\' of Current. Map it with ' +
                '@Map(target = "...", source = "current.notes"), or leave it out with @Ignore(source = "current.notes")'

        expect:
        errors(compilation) == (level == ERROR ? [message] : [])
        warnings(compilation) == (level == WARN ? [message] : [])

        where:
        level << ['', IGNORE, WARN, ERROR]
    }

    def 'a replaced value is not reported, also with a different name in the patch: #property'() {
        def types = ['public record Current(String id, String lastName) {}',
                     "public record Patch(String firstName, String ${property}) {}".toString(),
                     'public record Human(String id, String firstName, String lastName) {}']
        def mapper = "@Mapper public interface TheMapper { ${OVER}${declaration}${ERROR}${METHOD} }".toString()

        expect:
        errors(compile([], [mapper] + types)) == []

        where:
        property   | declaration
        'lastName' | ''
        'surname'  | RENAMED
    }

    def 'the source of a mapping without an over is not excused'() {
        def types = ['public record Current(String id, String lastName) {}', 'public record Patch(String surname) {}',
                     'public record Human(String id, String lastName) {}']
        def mapper = "@Mapper public interface TheMapper { @MapAll(source = \"current\") ${RENAMED}${ERROR}${METHOD} }"

        when:
        def messages = errors(compile([], [mapper.toString()] + types))

        then:
        0 * _

        expect:
        messages.size() == 1
        messages.first().contains('nothing reads \'current.lastName\'')
    }

    def 'an ignored target does not keep the current value, so it is reported'() {
        def types = ['public record Current(String id, String name, String version) {}',
                     'public record Patch(String name) {}',
                     'public class Human { public void setName(String name) {} public void setId(String id) {} ' +
                             'public void setVersion(String version) {} }']
        def mapper = "@Mapper public interface TheMapper { ${OVER}@Ignore(target = \"version\") ${ERROR}${METHOD} }"

        when:
        def messages = errors(compile([], [mapper.toString()] + types))

        then:
        0 * _

        expect:
        messages.size() == 1
        messages.first().contains('nothing reads \'current.version\'')
    }

    def 'an @Ignore for a replaced value is an error at the level #level'() {
        def types = ['public record Current(String id, String lastName) {}', 'public record Patch(String lastName) {}',
                     'public record Human(String id, String lastName) {}']
        def mapper = "@Mapper public interface TheMapper { ${OVER}@Ignore(source = \"current.lastName\") " +
                "${level}${METHOD} }"

        expect:
        errors(compile([], [mapper.toString()] + types)) == ['map(m.Current,m.Patch): @Ignore names ' +
                '\'current.lastName\', which percolate does not ask for: a different declaration supplies \'lastName\'']

        where:
        level << ['', ERROR]
    }

    def 'an ambient object below a patch has the level of the method: #declaration'() {
        def method = '@MapAll(source = "patch", over = "current") Human map(@Ambient Current current, Patch patch);'
        def mapper = "@Mapper public interface TheMapper { ${RENAMED}${declaration}${method} }".toString()
        def found = errors(compile([], [mapper] + TYPES))

        expect:
        found.size() == count
        found.every { it.contains(problem) }

        where:
        declaration                                       | count | problem
        ''                                                | 0     | ''
        ERROR                                             | 1     | 'nothing reads \'current.notes\' of Current'
        ERROR + '@Ignore(source = "current.notes") '      | 0     | ''
        '@Ignore(source = "current.firstName") '          | 1     | 'a different declaration supplies \'firstName\''
    }

    def 'a patch is checked in a method with branches for subtypes'() {
        def types = ['public record Current(String id) {}',
                     'public class Patch { private String name = ""; private String left = ""; ' +
                             'public String getName() { return name; } ' +
                             'public String getLeft() { return left; } }',
                     'public class SpecialPatch extends Patch {}',
                     'public class Human { public Human(String id, String name) {} }',
                     'public class Special extends Human { public Special() { super("", ""); } }']
        def mapper = '@Mapper public interface TheMapper { ' +
                '@MapSubtype(source = SpecialPatch.class, target = Special.class) ' +
                '@MapAll(source = "patch", over = "current") Human map(@Ambient Current current, Patch patch); ' +
                'default Special special(SpecialPatch patch) { return new Special(); } }'

        when:
        def messages = errors(compile([], [mapper] + types))

        then:
        0 * _

        expect:
        messages.size() == 1
        messages.first().contains('nothing reads \'patch.left\' of Patch')
    }

    def 'the object below a patch is checked, without its replaced values'() {
        def types = ['public record Address(String city, String country, String floor) {}',
                     'public record Current(String name, Address address) {}',
                     'public record Patch(String city) {}',
                     'public record Place(String city, String country) {}',
                     'public record Human(String name, Place address) {}']
        def mapper = '@Mapper public interface TheMapper { @MapAll(source = "current") ' +
                "@MapAll(target = \"address\", source = \"patch\", over = \"current.address\") ${ERROR}${METHOD} }"

        when:
        def messages = errors(compile([], [mapper.toString()] + types))

        then:
        0 * _

        expect:
        messages == ['map(m.Current,m.Patch): nothing reads \'current.address.floor\' of Address. Map it with ' +
                '@Map(target = "...", source = "current.address.floor"), or leave it out with ' +
                '@Ignore(source = "current.address.floor")']
    }

    def 'the source of two mappings, of which one has an over, is checked as a patch one time: #first'() {
        def types = ['public record Current(String id) {}', 'public record Patch(String name, String code, String left) {}',
                     'public record Extra(String code) {}', 'public record Human(String id, String name, Extra extra) {}']
        def plain = '@MapAll(target = "extra", source = "patch") '
        def declarations = first == 'the over' ? OVER + plain : plain + OVER
        def mapper = "@Mapper public interface TheMapper { ${declarations}${METHOD} }".toString()

        when:
        def messages = errors(compile([], [mapper] + types))

        then:
        0 * _

        expect:
        messages.size() == 1
        messages.first().contains('nothing reads \'patch.left\' of Patch')

        where:
        first << ['the over', 'the plain mapping']
    }

    def 'an object below one mapping and the source of a different one keeps the level: #level'() {
        def types = ['public record Current(String id, String code, String notes) {}',
                     'public record Patch(String name) {}', 'public record Copy(String code) {}',
                     'public record Human(String id, String name, Copy copy) {}']
        def mapper = "@Mapper public interface TheMapper { ${OVER}@MapAll(target = \"copy\", source = \"current\") " +
                "${level}${METHOD} }"
        def found = errors(compile([], [mapper.toString()] + types))

        expect:
        found.size() == count
        found.every { it.contains('nothing reads \'current.notes\' of Current') }

        where:
        level | count
        ''    | 0
        ERROR | 1
    }

    def 'the object below one mapping that is laid over a different one is checked as a patch'() {
        def types = ['public record Current(String id, String code, String notes) {}',
                     'public record Patch(String name) {}', 'public record Fallback(String other) {}',
                     'public record Copy(String code, String other) {}',
                     'public record Human(String id, String name, Copy copy) {}']
        def mapper = "@Mapper public interface TheMapper { ${OVER}" +
                '@MapAll(target = "copy", source = "current", over = "fallback") ' +
                'Human map(Current current, Patch patch, Fallback fallback); }'

        when:
        def messages = errors(compile([], [mapper.toString()] + types))

        then:
        0 * _

        expect:
        messages.size() == 1
        messages.first().contains('nothing reads \'current.notes\' of Current')
    }

    def 'the proposal #copied for a lost value compiles'() {
        def mapper = "@Mapper public interface TheMapper { ${OVER}${copied} ${METHOD} }".toString()

        expect:
        errors(compile([], [mapper] + TYPES)) == []

        where:
        copied << ['@Map(target = "lastName", source = "patch.surname")', '@Ignore(source = "patch.surname")']
    }

    def 'the proposal for several lost values compiles: #copied'() {
        def types = ['public record Current(String id) {}', 'public record Patch(String name, String a, String b) {}',
                     'public record Human(String id, String name) {}']
        def mapper = "@Mapper public interface TheMapper { ${OVER}${copied} ${METHOD} }".toString()

        expect:
        errors(compile([], [mapper] + types)) == []

        where:
        copied << ['@Ignore(source = {"patch.a", "patch.b"})']
    }

    def 'each proposal for a duplicate compiles: #declarations'() {
        def types = ['public record Current(String id, String name) {}',
                     'public record Patch(String name, String extra) {}',
                     'public record Human(String id, String name, String extra) {}']
        def mapper = "@Mapper public interface TheMapper { ${declarations} ${METHOD} }".toString()

        expect:
        errors(compile([], [mapper] + types)) == []

        where:
        declarations << [
                '@MapAll(source = "current") @MapAll(source = "patch") @Map(target = "name", source = "current.name")',
                OVER,
        ]
    }

    def 'an over without an effect can be removed'() {
        def types = ['public record Current(String id) {}', 'public record Patch(String id) {}',
                     'public record Human(String id) {}']
        def mapper = '@Mapper public interface TheMapper { @MapAll(source = "patch") ' + METHOD + ' }'

        expect:
        errors(compile([], [mapper] + types)) == []
    }
}
