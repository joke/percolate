package io.github.joke.percolate.matrix

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Compilations.compile
import static io.github.joke.percolate.matrix.Compilations.errors
import static io.github.joke.percolate.matrix.Compilations.warnings

/** The texts of the check of the source: the message for what nothing reads, and each wrong name in {@code @Ignore}. */
@Tag('integration')
class UnmappedSourceErrorSpec extends Specification {

    private static final List<String> TYPES = [
            'public class Person { private final String name = "ann"; private final String password = "p"; ' +
                    'private final int age = 7; public String getName() { return name; } ' +
                    'public String getPassword() { return password; } public int getAge() { return age; } ' +
                    'public String getFullName() { return name; } }',
            'public record Order(Customer customer, String number) {}',
            'public record Customer(String id, String name) {}',
            'public record Human(String name) {}',
            'public record View(String id, String number) {}',
    ]

    private static final String NAME = '@Map(target = "name", source = "person.name") '

    def '@Ignore of #name is an error at the level #level'() {
        def mapper = "@Mapper public interface TheMapper { @Unmapped(source = Unmapped.Level.${level}) " +
                "${declarations} ${method} }"
        def messages = errors(compile([], [mapper.toString()] + TYPES))

        expect:
        messages == [expected]

        where:
        [row, level] << [[
                ['a property that does not exist', NAME + '@Ignore(source = "person.fax")', 'Human map(Person person);',
                 'map(m.Person): @Ignore: the source \'person.fax\' does not exist. Person has the properties name, ' +
                         'password, age, fullName.'],
                ['a property that a @Map reads', NAME + '@Ignore(source = "person.name")', 'Human map(Person person);',
                 'map(m.Person): @Ignore names \'person.name\', which the method reads. Remove it from @Ignore'],
                ['a property that a @MapAll reads', '@MapAll @Ignore(source = "person.name")',
                 'Human map(Person person);',
                 'map(m.Person): @Ignore names \'person.name\', which the method reads. Remove it from @Ignore'],
                ['a calculated value', NAME + '@Ignore(source = "person.fullName")', 'Human map(Person person);',
                 'map(m.Person): @Ignore names \'person.fullName\', which percolate does not ask for: it is no data ' +
                         'of Person, because it has no field and no abstract accessor'],
                ['a property of an object that a path goes through',
                 '@Map(target = "id", source = "order.customer.id") @Map(target = "number", source = "order.number") ' +
                         '@Ignore(source = "order.customer.name")', 'View map(Order order);',
                 'map(m.Order): @Ignore names \'order.customer.name\', which percolate does not ask for: it asks for ' +
                         'the properties of a parameter and of a source of @MapAll only, and ' +
                         '\'order.customer\' is none'],
                ['a property of a parameter that nothing reads', NAME + '@Ignore(source = "other.age")',
                 'Human map(Person person, Person other);',
                 'map(m.Person,m.Person): @Ignore names \'other.age\', which percolate does not ask for: nothing ' +
                         'reads \'other\', so only \'other\' itself can be left out'],
                ['an ambient parameter', NAME + '@Ignore(source = "locale")',
                 'Human map(Person person, @Ambient java.util.Locale locale);',
                 'map(m.Person,java.util.Locale): @Ignore names \'locale\', which percolate does not ask for: it is ' +
                         'a parameter with @Ambient'],
                ['a method that converts its complete source', '@Ignore(source = "person.password")',
                 'Human map(Person person); default Human human(Person person) { return new Human("h"); }',
                 'map(m.Person): @Ignore names \'person.password\', which percolate does not ask for: the method has ' +
                         'no declaration that builds its target from parts'],
                ['a name without its parameter', NAME + '@Ignore(source = "password")', 'Human map(Person person);',
                 'map(m.Person): @Ignore: the source \'password\' does not exist. A source starts with a parameter: ' +
                         'person. Did you mean \'person.password\'?'],
        ], ['ERROR', 'WARN', 'IGNORE']].combinations()
        name = row[0]
        declarations = row[1]
        method = row[2]
        expected = row[3]
    }

    def '@Ignore of #name compiles at the level #level'() {
        def mapper = "@Mapper public interface TheMapper { @Unmapped(source = Unmapped.Level.${level}) " +
                "${declarations} ${method} }"
        def compilation = compile([], [mapper.toString()] + TYPES)

        expect:
        compilation.errors().empty

        where:
        [row, level] << [[
                ['data properties that nothing reads', NAME + '@Ignore(source = {"person.password", "person.age"})',
                 'Human map(Person person);'],
                ['data properties, one in each annotation',
                 NAME + '@Ignore(source = "person.password") @Ignore(source = "person.age")', 'Human map(Person person);'],
                ['a complete parameter',
                 NAME + '@Ignore(source = {"person.password", "person.age", "other"})',
                 'Human map(Person person, Person other);'],
        ], ['ERROR', 'WARN', 'IGNORE']].combinations()
        name = row[0]
        declarations = row[1]
        method = row[2]
    }

    def 'one message names all properties, and the @Ignore that it proposes compiles'() {
        def mapper = { String added ->
            '@Mapper public interface TheMapper { @Unmapped(source = Unmapped.Level.ERROR) ' +
                    "${NAME}${added} Human map(Person person); }"
        }
        def messages = errors(compile([], [mapper('')] + TYPES))
        def proposed = messages.first().find(/@Ignore\(source = \{[^}]*\}\)/)

        expect:
        messages == ['map(m.Person): nothing reads \'person.password\', \'person.age\' of Person. Map them with ' +
                             '@Map(target = "...", source = "person.password") and one for each other name, or leave ' +
                             'them out with @Ignore(source = {"person.password", "person.age"})']
        errors(compile([], [mapper(proposed)] + TYPES)).empty
    }

    def 'one property and a parameter have their own messages'() {
        def mapper = '@Mapper public interface TheMapper { @Unmapped(source = Unmapped.Level.WARN) ' +
                NAME + '@Ignore(source = "person.age") Human map(Person person, String note); }'

        expect:
        warnings(compile([], [mapper] + TYPES)).sort() == [
                'map(m.Person,java.lang.String): nothing reads \'person.password\' of Person. Map it with ' +
                        '@Map(target = "...", source = "person.password"), or leave it out with ' +
                        '@Ignore(source = "person.password")',
                'map(m.Person,java.lang.String): nothing reads the parameter \'note\'. Map it with ' +
                        '@Map(target = "...", source = "note"), or leave it out with @Ignore(source = "note")',
        ]
    }

    def 'the message stands at #place'() {
        def mapper = '@Mapper public interface TheMapper {\n' +
                '@Unmapped(source = Unmapped.Level.ERROR)\n' +
                declarations +
                'Human map(Person person);\n}'
        def found = compile([], [mapper] + TYPES).errors()

        expect:
        found*.lineNumber == [line]

        where:
        place | declarations | line
        'the @MapAll that reads the object' | '@MapAll\n' | 3
        'the method' | '@Map(target = "name", source = "person.name")\n' | 4
    }

    def 'a wrong declaration suppresses the check: #name'() {
        def mapper = '@Mapper public interface TheMapper { @Unmapped(source = Unmapped.Level.ERROR) ' +
                declarations + ' Human map(Person person, String note); }'
        def messages = errors(compile([], [mapper] + TYPES))

        expect:
        messages.size() == 1
        messages.first().contains(problem)

        where:
        name | declarations | problem
        'a source that does not exist' | '@Map(target = "name", source = "person.nmae")' | 'person.nmae'
        'a rejected declaration' | '@Map(target = "name")' | 'must declare'
        'a property without a supply' | '@Ignore(source = "person.age") @Map(target = "nmae", source = "person.name")' |
                'nmae'
    }
}
