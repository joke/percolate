package io.github.joke.percolate.matrix

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Compilations.SILENT
import static io.github.joke.percolate.matrix.Compilations.WARNING
import static io.github.joke.percolate.matrix.Compilations.compile
import static io.github.joke.percolate.matrix.Compilations.errors
import static io.github.joke.percolate.matrix.Compilations.outcome
import static io.github.joke.percolate.matrix.Compilations.run
import static io.github.joke.percolate.matrix.Compilations.warnings
import static io.github.joke.percolate.test.MapperRunner.REFUSED

/**
 * The level for a property of a source that nothing reads, and when a property is read.
 */
@Tag('integration')
class UnmappedSourceMatrixSpec extends Specification {

    private static final Map<String, List<String>> SOURCES = [
            'a record': ['public record Person(String name, String password) {}', 'new Person("ann", "p")'],
            'a class with getters': ['public class Person { private final String name = "ann"; ' +
                    'private final String password = "p"; public String getName() { return name; } ' +
                    'public String getPassword() { return password; } }', 'new Person()'],
            'a class with public fields': ['public class Person { public String name = "ann"; ' +
                    'public String password = "p"; }', 'new Person()'],
            'an interface': ['public interface Person { String getName(); String getPassword(); ' +
                    'static Person of() { return new Person() { public String getName() { return "ann"; } ' +
                    'public String getPassword() { return "p"; } }; } }', 'Person.of()'],
            'a class with a superclass': ['public class Person extends Base {}', 'new Person()'],
    ]

    private static final String BASE = 'public class Base { private final String name = "ann"; ' +
            'private final String password = "p"; public String getName() { return name; } ' +
            'public String getPassword() { return password; } }'

    private static final String HUMAN = 'public record Human(String name) {}'
    private static final String NAME = '@Map(target = "name", source = "person.name") '

    private static final String FAILS = '@Unmapped(source = Unmapped.Level.ERROR) '
    private static final String WARNS = '@Unmapped(source = Unmapped.Level.WARN) '
    private static final String IGNORES = '@Unmapped(source = Unmapped.Level.IGNORE) '
    private static final String LEFT_OUT = '@Ignore(source = "person.password") '

    def '#source with a property that nothing reads is #expected at the level of #place'() {
        def mapper = "@Mapper ${atMapper}public interface TheMapper { ${NAME}${atMethod}Human map(Person person); }"
        def declarations = [mapper.toString(), SOURCES[source][0], HUMAN, BASE]

        expect:
        outcome(compile(options, declarations)) == expected

        where:
        [source, row] << [SOURCES.keySet(), [
                ['the default', [], '', '', SILENT],
                ['the method with an error', [], '', FAILS, REFUSED],
                ['the method with a warning', [], '', WARNS, WARNING],
                ['the method without a message', [], '', IGNORES, SILENT],
                ['the mapper with an error', [], FAILS, '', REFUSED],
                ['the mapper with a warning', [], WARNS, '', WARNING],
                ['the mapper without a message', [], IGNORES, '', SILENT],
                ['the option without a message', ['-Apercolate.unmapped.source=ignore'], '', '', SILENT],
                ['the option with an error', ['-Apercolate.unmapped.source=error'], '', '', REFUSED],
                ['the option with a warning', ['-Apercolate.unmapped.source=warn'], '', '', WARNING],
                ['the method over the mapper', [], FAILS, IGNORES, SILENT],
                ['the two sides on their own', [], FAILS, '@Unmapped(target = Unmapped.Level.WARN) ', REFUSED],
                ['the mapper over the option', ['-Apercolate.unmapped.source=error'], IGNORES, '', SILENT],
                ['a property that is left out with an error', [], '', FAILS + LEFT_OUT, SILENT],
                ['a property that is left out with a warning', [], '', WARNS + LEFT_OUT, SILENT],
                ['a property that is left out without a message', [], '', IGNORES + LEFT_OUT, SILENT],
        ]].combinations()
        place = row[0]
        options = row[1]
        atMapper = row[2]
        atMethod = row[3]
        expected = row[4]
    }

    def 'the level #level does not change the value of #source'() {
        def mapper = "@Mapper public interface TheMapper { ${NAME}@Unmapped(source = Unmapped.Level.${level}) " +
                'Human map(Person person); }'

        expect:
        run([mapper.toString(), SOURCES[source][0], HUMAN, BASE], SOURCES[source][1]) == 'Human[name=ann]'

        where:
        [source, level] << [SOURCES.keySet(), ['WARN', 'IGNORE']].combinations()
    }

    def 'each side has the level of its own place'() {
        def mapper = "@Mapper ${FAILS.replace('ERROR', 'WARN')}public interface TheMapper { ${NAME}" +
                '@Unmapped(target = Unmapped.Level.WARN) Bean map(Person person); }'
        def bean = 'public class Bean { public void setName(String name) {} public void setVersion(String version) {} }'
        def found = warnings(compile([], [mapper.toString(), SOURCES['a record'][0], bean]))

        expect:
        found.size() == 2
        found.any { it.contains('nothing sets \'version\'') }
        found.any { it.contains('nothing reads \'person.password\'') }
    }

    def 'an inherited method keeps its own level of the source'() {
        def mapper = '@Mapper public interface TheMapper extends Parent {}'
        def parent = "public interface Parent { ${NAME}${FAILS}Human map(Person person); }"

        expect:
        outcome(compile([], [mapper, parent.toString(), SOURCES['a record'][0], HUMAN])) == REFUSED
    }

    def 'an inherited method has the level of the mapper'() {
        def mapper = "@Mapper ${FAILS}public interface TheMapper extends Parent {}"
        def parent = "public interface Parent { ${NAME}Human map(Person person); }"

        expect:
        outcome(compile([], [mapper.toString(), parent.toString(), SOURCES['a record'][0], HUMAN])) == REFUSED
    }

    def '#name has the messages #expected'() {
        def mapper = "@Mapper ${FAILS}public interface TheMapper { ${methods} }"
        def messages = errors(compile([], [mapper.toString()] + types))

        expect:
        messages*.find(/nothing reads (?:the parameter )?'[^ ]*'(?:, '[^ ]*')*/) == expected

        where:
        name | methods | types | expected
        'an object that a path only goes through' |
                '@Map(target = "id", source = "order.customer.id") ' +
                '@Map(target = "number", source = "order.number") View map(Order order);' |
                orders('public record View(String id, String number) {}') | []
        'the object of a second mapping of equal names' |
                '@MapAll(source = "order") @MapAll(source = "order.customer") View map(Order order);' |
                orders('public record View(String id, String number) {}') |
                ['nothing reads \'order.customer.name\'']
        'a parameter that nothing reads' |
                '@Map(target = "name", source = "person.name") @Ignore(source = "person.password") ' +
                'Human map(Person person, Note note);' |
                [SOURCES['a record'][0], HUMAN, 'public record Note(String text) {}'] |
                ['nothing reads the parameter \'note\'']
        'a parameter that is a sequence and that nothing reads' |
                '@Map(target = "name", source = "name") Human map(String name, List<String> others);' |
                [HUMAN] | ['nothing reads the parameter \'others\'']
        'a parameter that is a sequence and that is read' |
                '@Map(target = "all", source = "others") Names map(List<String> others);' |
                ['public record Names(List<String> all) {}'] | []
        'an ambient parameter that nothing reads' |
                '@Map(target = "name", source = "name") Human map(String name, @Ambient java.util.Locale locale);' |
                [HUMAN] | []
        'only branches for a sealed source' |
                '@MapSubtype(source = Dog.class, target = Pet.class) Pet map(Animal animal); ' +
                '@Map(target = "name", source = "dog.name") Pet dog(Dog dog);' |
                ['public sealed interface Animal permits Dog { String getName(); String getSound(); }',
                 'public record Dog(String name, String sound) implements Animal { ' +
                         'public String getName() { return name; } public String getSound() { return sound; } }',
                 'public record Pet(String name) {}'] | ['nothing reads \'dog.sound\'']
        'branches with a declaration for the other values' |
                '@MapSubtype(source = Dog.class, target = Pet.class) @Map(target = "name", source = "animal.name") ' +
                'Pet map(Animal animal); @Map(target = "name", source = "dog.name") @Ignore(source = "dog.sound") ' +
                'Pet dog(Dog dog);' |
                ['public class Animal { public String name; public String sound; }',
                 'public class Dog extends Animal {}', 'public record Pet(String name) {}'] |
                ['nothing reads \'animal.sound\'']
        'a value of a mapping of equal names' |
                '@MapAll Human map(Person person);' | [SOURCES['a record'][0], HUMAN] |
                ['nothing reads \'person.password\'']
        'an equal name with a different supply' |
                '@MapAll(source = "person") @Map(target = "id", source = "customer.id") ' +
                'Ids map(Person person, Customer customer);' |
                ['public record Person(String id, String name) {}', 'public record Customer(String id) {}',
                 'public record Ids(String id, String name) {}'] | ['nothing reads \'person.id\'']
        'a method that gets the complete object' |
                '@Map(target = "name", source = "person.name") @Map(target = "label", source = "person", ' +
                'using = "label") Labelled map(Person person); default String label(Person person) { return "l"; }' |
                [SOURCES['a record'][0], 'public record Labelled(String name, String label) {}'] | []
        'a method that converts its complete source' |
                'Human map(Person person); default Human human(Person person) { return new Human("h"); }' |
                [SOURCES['a record'][0], HUMAN] | []
        'a value that a default replaces' |
                '@Map(target = "name", source = "person.name", defaultValue = "none") ' +
                '@Ignore(source = "person.password") Human map(Person person);' |
                ['public record Person(@Nullable String name, String password) {}', HUMAN] | []
        'a part of a nested target' |
                '@Map(target = "address.city", source = "person.name") Place map(Person person);' |
                [SOURCES['a record'][0], 'public record Place(Address address) {}',
                 'public record Address(String city) {}'] | ['nothing reads \'person.password\'']
        'a path with the name of the getter' |
                '@Map(target = "name", source = "person.getName") Human map(Person person);' |
                ['public interface Person { String getName(); }', HUMAN] | []
    }

    def 'a warning is one for each method and names the method'() {
        def mapper = "@Mapper ${WARNS}public interface TheMapper { ${NAME}Human map(Person person); " +
                "${NAME}Human other(Person person); }"
        def found = warnings(compile([], [mapper.toString(), SOURCES['a record'][0], HUMAN]))

        expect:
        found.size() == 2
        found.every { it.contains('nothing reads \'person.password\' of Person.') }
    }

    def 'a named method reads each parameter that it gets by name: #parameters'() {
        def mapper = "@Mapper ${FAILS}public interface TheMapper { " +
                "@Map(target = \"name\", using = \"label\") Human map(${parameters}); " +
                'default String label(Account account, Settings settings) { return ""; } }'
        def declarations = [mapper.toString(), HUMAN, 'public record Account(String id) {}',
                            'public record Settings(String theme) {}', 'public record Theme(String color) {}']

        expect:
        errors(compile([], declarations))*.contains("nothing reads the parameter 'theme'") == found

        where:
        parameters                                        | found
        'Account account, Settings settings'              | []
        'Account account, Settings settings, Theme theme' | [true]
    }

    private static List<String> orders(String view) {
        ['public record Order(Customer customer, String number) {}',
         'public record Customer(String id, String name) {}', view]
    }
}
