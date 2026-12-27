package io.github.joke.percolate.matrix

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Compilations.compile
import static io.github.joke.percolate.matrix.Compilations.errors
import static io.github.joke.percolate.matrix.Compilations.generated
import static io.github.joke.percolate.matrix.Compilations.outcome
import static io.github.joke.percolate.matrix.Compilations.run
import static io.github.joke.percolate.matrix.Compilations.warnings
import static io.github.joke.percolate.test.MapperRunner.REFUSED

/**
 * The level for a property of a target that nothing sets: refused, a warning or no message, with each form of
 * construction, and set by the option, the mapper or the method.
 */
@Tag('integration')
class UnmappedTargetMatrixSpec extends Specification {

    private static final String PERSON = 'public class Person { public String getName() { return "ann"; } }'

    private static final String TEXT = 'public String toString() { return name + " " + version; } }'

    private static final Map<String, List<String>> FORMS = [
            'a constructor and a setter': ['public class Human { final String name; String version = "old"; ' +
                    'public Human(String name) { this.name = name; } ' +
                    'public void setVersion(String version) { this.version = version; } ' + TEXT],
            'a bean': ['public class Human { String name; String version = "old"; ' +
                    'public void setName(String name) { this.name = name; } ' +
                    'public void setVersion(String version) { this.version = version; } ' + TEXT],
            'a builder': ['public class Human { String name; String version; public static Builder builder() ' +
                    '{ return new Builder(); } public static class Builder { private final Human human = new Human(); ' +
                    'public Builder() { human.version = "old"; } ' +
                    'public Builder name(String name) { human.name = name; return this; } ' +
                    'public Builder version(String version) { human.version = version; return this; } ' +
                    'public Human build() { return human; } } ' + TEXT],
    ]

    private static final String NAME = '@Map(target = "name", source = "person.name") '

    private static final String WARNS = '@Unmapped(target = Unmapped.Level.WARN) '
    private static final String IGNORES = '@Unmapped(target = Unmapped.Level.IGNORE) '
    private static final String FAILS = '@Unmapped(target = Unmapped.Level.ERROR) '

    def '#form with a property that nothing sets is #outcome at the level of #place'() {
        def mapper = "@Mapper ${atMapper}public interface TheMapper { ${NAME}${atMethod}Human map(Person person); }"
        def compilation = compile(options, [mapper.toString(), PERSON] + FORMS[form])

        expect:
        outcome(compilation) == outcome

        where:
        [form, row] << [FORMS.keySet(), [
                ['the default', [], '', '', REFUSED],
                ['the method with an error', [], '', FAILS, REFUSED],
                ['the method with a warning', [], '', WARNS, 'warning'],
                ['the method without a message', [], '', IGNORES, 'silent'],
                ['the mapper with an error', [], FAILS, '', REFUSED],
                ['the option with an error', ['-Apercolate.unmapped.target=error'], '', '', REFUSED],
                ['the mapper with a warning', [], WARNS, '', 'warning'],
                ['the mapper without a message', [], IGNORES, '', 'silent'],
                ['the option with a warning', ['-Apercolate.unmapped.target=warn'], '', '', 'warning'],
                ['the option without a message', ['-Apercolate.unmapped.target=ignore'], '', '', 'silent'],
                ['the method over the mapper', [], IGNORES, FAILS, REFUSED],
                ['the mapper over the option', ['-Apercolate.unmapped.target=ignore'], FAILS, '', REFUSED],
                ['a property that is left out', [], '', '@Ignore(target = "version") ', 'silent'],
                ['a property that is left out with a warning level', [], WARNS, '@Ignore(target = "version") ',
                 'silent'],
        ]].combinations()
        place = row[0]
        options = row[1]
        atMapper = row[2]
        atMethod = row[3]
        outcome = row[4]
    }

    def '#form keeps the default of its class at the level #level, with the same code as @Ignore'() {
        def lowered = "@Mapper public interface TheMapper { ${NAME}@Unmapped(target = Unmapped.Level.${level}) " +
                'Human map(Person person); }'
        def ignored = "@Mapper public interface TheMapper { ${NAME}@Ignore(target = \"version\") " +
                'Human map(Person person); }'

        expect:
        generated(compile([], [lowered.toString(), PERSON] + FORMS[form])) ==
                generated(compile([], [ignored.toString(), PERSON] + FORMS[form]))
        run([lowered.toString(), PERSON] + FORMS[form], 'new Person()') == 'ann old'

        where:
        [form, level] << [FORMS.keySet(), ['WARN', 'IGNORE']].combinations()
    }

    def 'a record needs each component at the level #level'() {
        def mapper = "@Mapper public interface TheMapper { ${NAME}@Unmapped(target = Unmapped.Level.${level}) " +
                'Human map(Person person); }'
        def record = 'public record Human(String name, String version) {}'

        expect:
        outcome(compile([], [mapper.toString(), PERSON, record])) == REFUSED

        where:
        level << ['ERROR', 'WARN', 'IGNORE']
    }

    def 'a nested target at the level #level is #outcome, and @Ignore gives the same code'() {
        def place = 'public class Place { String city; String zip = "old"; ' +
                'public void setCity(String city) { this.city = city; } ' +
                'public void setZip(String zip) { this.zip = zip; } public String toString() { return city + " " + zip; } }'
        def human = 'public record Human(Place address) {}'
        def city = '@Map(target = "address.city", source = "person.name") '
        def lowered = "@Mapper public interface TheMapper { ${city}@Unmapped(target = Unmapped.Level.${level}) " +
                'Human map(Person person); }'
        def ignored = "@Mapper public interface TheMapper { ${city}@Ignore(target = \"address.zip\") " +
                'Human map(Person person); }'

        expect:
        outcome(compile([], [lowered.toString(), PERSON, place, human])) == outcome
        generated(compile([], [lowered.toString(), PERSON, place, human])) ==
                generated(compile([], [ignored.toString(), PERSON, place, human]))
        run([lowered.toString(), PERSON, place, human], 'new Person()') == 'Human[address=ann old]'

        where:
        level    | outcome
        'WARN'   | 'warning'
        'IGNORE' | 'silent'
    }

    def 'a mapping of all equal names at the level #level has the same code as @Ignore'() {
        def bean = FORMS['a bean'].first()
        def lowered = '@Mapper public interface TheMapper { @MapAll(source = "person") ' +
                "@Unmapped(target = Unmapped.Level.${level}) Human map(Person person); }"
        def ignored = '@Mapper public interface TheMapper { @MapAll(source = "person") @Ignore(target = "version") ' +
                'Human map(Person person); }'

        expect:
        generated(compile([], [lowered.toString(), PERSON, bean])) ==
                generated(compile([], [ignored.toString(), PERSON, bean]))

        where:
        level << ['WARN', 'IGNORE']
    }

    def 'an inherited method keeps its level, and a supertype of the mapper has none: #name'() {
        def mapper = "@Mapper ${atMapper}public interface TheMapper extends Base {}"
        def base = "${atBase}public interface Base { ${NAME}Human map(Person person); }"

        expect:
        outcome(compile([], [mapper.toString(), base.toString(), PERSON] + FORMS['a bean'])) == expected

        where:
        name                                | atMapper | atBase  | expected
        'the level of the mapper applies'   | IGNORES  | ''      | 'silent'
        'a supertype with a level'          | ''       | IGNORES | REFUSED
        'the supertype does not win'        | WARNS    | IGNORES | 'warning'
    }

    def 'a mandatory property is an error at the level #level'() {
        def mapper = "@Mapper public interface TheMapper { @Unmapped(target = Unmapped.Level.${level}) " +
                '@Map(target = "version", source = "person.name") Human map(Person person); }'
        def errors = compile([], [mapper.toString(), PERSON] + FORMS['a constructor and a setter']).errors()

        expect:
        errors.size() == 1
        errors.first().getMessage(Locale.ROOT).contains("nothing sets 'name' of Human")

        where:
        level << ['ERROR', 'WARN', 'IGNORE']
    }

    def 'at the level #level one error names only the mandatory property'() {
        def mapper = "@Mapper public interface TheMapper { @Unmapped(target = Unmapped.Level.${level}) " +
                '@Map(target = "note", source = "person.name") Human map(Person person); }'
        def human = 'public class Human { public Human(String id) {} public void setNote(String note) {} ' +
                'public void setVersion(String version) {} }'
        def messages = errors(compile([], [mapper.toString(), PERSON, human]))

        expect:
        messages == [expected]

        where:
        level    | expected
        'WARN'   | 'map(m.Person): nothing sets \'id\' of Human. Add @Map(target = "id", ...)'
        'IGNORE' | 'map(m.Person): nothing sets \'id\' of Human. Add @Map(target = "id", ...)'
        'ERROR'  | 'map(m.Person): nothing sets \'id\', \'version\' of Human. Add @Map(target = "id", ...) and one for ' +
                'each other name, or keep the default of the class with @Ignore(target = "version")'
    }

    def 'a mapping of all equal names without an effect is an error at the level #level'() {
        def mapper = "@Mapper public interface TheMapper { @Unmapped(target = Unmapped.Level.${level}) " +
                '@MapAll(source = "person") Human map(Person person); }'
        def human = 'public class Human { public void setVersion(String version) {} }'
        def messages = errors(compile([], [mapper.toString(), PERSON, human]))

        expect:
        messages.size() == 1
        messages.first().contains('@MapAll from \'person\' has no effect')

        where:
        level << ['ERROR', 'WARN', 'IGNORE']
    }

    def 'a warning names the property and stands at the method'() {
        def mapper = "@Mapper public interface TheMapper { ${NAME}${WARNS}Human map(Person person); }"
        def compilation = compile([], [mapper.toString(), PERSON] + FORMS['a bean'])

        expect:
        warnings(compilation) ==
                ['map(m.Person): nothing sets \'version\' of Human. Add @Map(target = "version", ...), or keep the ' +
                         'default of the class with @Ignore(target = "version")']
    }

    def 'a mapper with an error has no warning'() {
        def mapper = "@Mapper public interface TheMapper { ${NAME}${WARNS}Human map(Person person); " +
                "${WARNS}@Map(target = \"name\", source = \"person.nmae\") Human other(Person person); }"
        def compilation = compile([], [mapper.toString(), PERSON] + FORMS['a bean'])

        expect:
        compilation.errors().size() == 1
        compilation.warnings().empty
    }
}
