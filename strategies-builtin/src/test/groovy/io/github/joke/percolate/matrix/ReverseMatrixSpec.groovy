package io.github.joke.percolate.matrix

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Compilations.compile
import static io.github.joke.percolate.matrix.Compilations.errors
import static io.github.joke.percolate.matrix.Compilations.run

/**
 * What a method with {@code @Reverse} gives. The method that is run is the reverse, with the name {@code map}. The first
 * method is {@code to}.
 */
@Tag('integration')
class ReverseMatrixSpec extends Specification {

    private static final String PERSON = 'public record Person(String lastName, String firstName) {}'
    private static final String DTO = 'public record Dto(String surname, String firstName) {}'

    def 'a rename is exchanged, and so is #name'() {
        expect:
        run([mapper(methods)] + types, argument) == outcome

        where:
        name | methods | types | argument | outcome
        'nothing else' |
                '@Map(target = "surname", source = "person.lastName") @Map(target = "firstName", source = "person.firstName") Dto to(Person person); @Reverse Person map(Dto dto);' |
                [PERSON, DTO] | 'new Dto("Lovelace", "Ada")' | 'Person[lastName=Lovelace, firstName=Ada]'
        'a nested path' |
                '@Map(target = "city", source = "person.address.city") Dto to(Person person); @Reverse Person map(Dto dto);' |
                ['public record Person(Address address) {}', 'public record Address(String city) {}', 'public record Dto(String city) {}'] |
                'new Dto("London")' | 'Person[address=Address[city=London]]'
        'a path into the target' |
                '@Map(target = "address.city", source = "person.city") Dto to(Person person); @Reverse Person map(Dto dto);' |
                ['public record Person(String city) {}', 'public record Address(String city) {}', 'public record Dto(Address address) {}'] |
                'new Dto(new Address("London"))' | 'Person[city=London]'
        'a default value' |
                '@Map(target = "surname", source = "person.lastName", defaultValue = "none") Dto to(Person person); @Reverse Person map(Dto dto);' |
                ['public record Person(@Nullable String lastName) {}', 'public record Dto(String surname) {}'] |
                'new Dto("Lovelace")' | 'Person[lastName=Lovelace]'
        'a default value that is not kept' |
                '@Map(target = "surname", source = "person.lastName", defaultValue = "none") Dto to(Person person); @Reverse Person map(Dto dto);' |
                ['public record Person(@Nullable String lastName) {}', 'public record Dto(@Nullable String surname) {}'] |
                'new Dto(null)' | 'Person[lastName=null]'
        'a format' |
                '@Map(target = "day", source = "person.born", format = "dd.MM.yyyy") Dto to(Person person); @Reverse Person map(Dto dto);' |
                ['public record Person(LocalDate born) {}', 'public record Dto(String day) {}'] |
                'new Dto("10.12.1815")' | 'Person[born=1815-12-10]'
        'a zone' |
                '@Map(target = "seen", source = "person.seen", zone = "Europe/Berlin") Dto to(Person person); @Reverse Person map(Dto dto);' |
                ['public record Person(Instant seen) {}', 'public record Dto(LocalDateTime seen) {}'] |
                'new Dto(LocalDateTime.of(2026, 1, 1, 13, 0))' | 'Person[seen=2026-01-01T12:00:00Z]'
        'a constant' |
                '@Map(target = "kind", constant = "human") @Map(target = "name", source = "person.name") Dto to(Person person); ' +
                        '@Unmapped(source = Unmapped.Level.ERROR) @Reverse Person map(Dto dto);' |
                ['public record Person(String name) {}', 'public record Dto(String kind, String name) {}'] |
                'new Dto("human", "Ada")' | 'Person[name=Ada]'
        'a nested constant' |
                '@Map(target = "meta.kind", constant = "human") @Map(target = "name", source = "person.name") Dto to(Person person); ' +
                        '@Unmapped(source = Unmapped.Level.ERROR) @Reverse Person map(Dto dto);' |
                ['public record Person(String name) {}', 'public record Meta(String kind) {}', 'public record Dto(Meta meta, String name) {}'] |
                'new Dto(new Meta("human"), "Ada")' | 'Person[name=Ada]'
        'a value of an ambient parameter' |
                '@Map(target = "name", source = "person.name") @Map(target = "tenant", source = "tenant") Dto to(Person person, @Ambient String tenant); ' +
                        '@Unmapped(source = Unmapped.Level.ERROR) @Reverse Person map(Dto dto);' |
                ['public record Person(String name) {}', 'public record Dto(String name, String tenant) {}'] |
                'new Dto("Ada", "t1")' | 'Person[name=Ada]'
    }

    def 'the first method is #name'() {
        expect:
        run([mapper(methods)] + types, argument) == outcome

        where:
        name | methods | types | argument | outcome
        'the one that the name selects' |
                '@Map(target = "surname", source = "person.lastName") @Map(target = "firstName", source = "person.firstName") Dto toFull(Person person); ' +
                        '@Map(target = "surname", source = "person.firstName") @Map(target = "firstName", source = "person.lastName") Dto toSwapped(Person person); ' +
                        '@Reverse("toSwapped") Person map(Dto dto);' |
                [PERSON, DTO] | 'new Dto("Ada", "Lovelace")' | 'Person[lastName=Lovelace, firstName=Ada]'
        'inherited from a generic type' |
                '@Mapper public interface TheMapper extends Base<Person, Dto> { @Reverse Person map(Dto dto); }' |
                [PERSON, DTO, 'public interface Base<S, T> { @Map(target = "surname", source = "value.lastName") ' +
                        '@Map(target = "firstName", source = "value.firstName") T to(S value); }'] |
                'new Dto("Lovelace", "Ada")' | 'Person[lastName=Lovelace, firstName=Ada]'
    }

    def 'a mapping of equal names is reversed with #name'() {
        expect:
        run([mapper(methods)] + types, argument) == outcome

        where:
        name | methods | types | argument | outcome
        'equal names' |
                '@MapAll(source = "person") Dto to(Person person); @Reverse Person map(Dto dto);' |
                [PERSON, 'public record Dto(String lastName, String firstName) {}'] |
                'new Dto("Lovelace", "Ada")' | 'Person[lastName=Lovelace, firstName=Ada]'
        'a rename beside it' |
                '@MapAll(source = "person") @Map(target = "surname", source = "person.lastName") Dto to(Person person); ' +
                        '@Reverse Person map(Dto dto);' |
                [PERSON, DTO] | 'new Dto("Lovelace", "Ada")' | 'Person[lastName=Lovelace, firstName=Ada]'
        'a constant' |
                '@MapAll(source = "person") @Map(target = "lastName", constant = "unknown") Dto to(Person person); ' +
                        '@Unmapped(target = Unmapped.Level.IGNORE) @Reverse Person map(Dto dto);' |
                ['public class Person { private String lastName; private String firstName; ' +
                        'public String getLastName() { return lastName; } public void setLastName(String v) { lastName = v; } ' +
                        'public String getFirstName() { return firstName; } public void setFirstName(String v) { firstName = v; } ' +
                        'public String toString() { return firstName + " " + lastName; } }',
                        'public record Dto(String lastName, String firstName) {}'] |
                'new Dto("Lovelace", "Ada")' | 'Ada null'
        'an ignored target' |
                '@MapAll(source = "person") @Ignore(target = "lastName") Dto to(Person person); ' +
                        '@Unmapped(target = Unmapped.Level.IGNORE, source = Unmapped.Level.ERROR) @Reverse Person map(Dto dto);' |
                ['public class Person { private String lastName; private String firstName; ' +
                        'public String getLastName() { return lastName; } public void setLastName(String v) { lastName = v; } ' +
                        'public String getFirstName() { return firstName; } public void setFirstName(String v) { firstName = v; } ' +
                        'public String toString() { return firstName + " " + lastName; } }',
                        'public class Dto { private String lastName; private final String firstName; ' +
                                'public Dto(String firstName) { this.firstName = firstName; } ' +
                                'public String getLastName() { return lastName; } public void setLastName(String v) { lastName = v; } ' +
                                'public String getFirstName() { return firstName; } }'] |
                'new Dto("Ada")' | 'Ada null'
        'a nested target' |
                '@MapAll(target = "name", source = "person") Dto to(Person person); @Reverse Person map(Dto dto);' |
                [PERSON, 'public record Name(String lastName, String firstName) {}', 'public record Dto(Name name) {}'] |
                'new Dto(new Name("Lovelace", "Ada"))' | 'Person[lastName=Lovelace, firstName=Ada]'
        'a nested source' |
                '@MapAll(source = "person.name") Dto to(Person person); @Reverse Person map(Dto dto);' |
                ['public record Person(Name name) {}', 'public record Name(String lastName, String firstName) {}',
                        'public record Dto(String lastName, String firstName) {}'] |
                'new Dto("Lovelace", "Ada")' | 'Person[name=Name[lastName=Lovelace, firstName=Ada]]'
    }

    def 'a property that the first method filled from a different name takes its value from that target'() {
        expect:
        run([mapper('@MapAll(source = "p") @Map(target = "name", source = "p.nickname") Dto to(Person p); ' +
                '@Unmapped(target = Unmapped.Level.IGNORE) @Reverse Person map(Dto dto);'),
             bean('Person', 'name', 'nickname'),
             'public record Dto(String name, String nickname) {}'], 'new Dto("Ada", "Countess")') == 'Ada null'
    }

    def 'enum entries are exchanged: #name'() {
        expect:
        run([mapper(methods), 'public enum Shade { GREY, RED, A, B }', 'public enum Colour { GRAY, RED, A }'], argument) == outcome

        where:
        name | methods | argument | outcome
        'an entry' |
                '@MapEnum(source = "GREY", target = "GRAY") @MapEnum(source = "B", target = "RED") Colour to(Shade shade); ' +
                        '@MapEnum(source = "RED", target = "RED") @Reverse Shade map(Colour colour);' |
                'Colour.GRAY' | 'GREY'
        'an own entry for two entries with one target' |
                '@MapEnum(source = "GREY", target = "GRAY") @MapEnum(source = "B", target = "GRAY") Colour to(Shade shade); ' +
                        '@MapEnum(source = "GRAY", target = "B") @Reverse Shade map(Colour colour);' |
                'Colour.GRAY' | 'B'
        'an own entry for an entry and an equal name' |
                '@MapEnum(source = "GREY", target = "GRAY") @MapEnum(source = "B", target = "A") Colour to(Shade shade); ' +
                        '@MapEnum(source = "A", target = "B") @Reverse Shade map(Colour colour);' |
                'Colour.A' | 'B'
    }

    def 'an own declaration wins over the derived one: #name'() {
        expect:
        run([mapper(methods)] + types, argument) == outcome

        where:
        name | methods | types | argument | outcome
        'a constant' |
                '@Map(target = "surname", source = "person.lastName") @Map(target = "firstName", source = "person.firstName") Dto to(Person person); ' +
                        '@Map(target = "firstName", constant = "Countess") @Reverse Person map(Dto dto);' |
                [PERSON, DTO] | 'new Dto("Lovelace", "Ada")' | 'Person[lastName=Lovelace, firstName=Countess]'
        'a source for a named method' |
                '@Map(target = "title", source = "p.name", using = "trim") Dto to(Person p); default String trim(String s) { return s.trim(); } ' +
                        '@Map(target = "name", source = "dto.title") @Reverse Person map(Dto dto);' |
                ['public record Person(String name) {}', 'public record Dto(String title) {}'] |
                'new Dto("Ada")' | 'Person[name=Ada]'
        'a source for one that feeds two targets' |
                '@Map(target = "title", source = "p.name") @Map(target = "label", source = "p.name") Dto to(Person p); ' +
                        '@Map(target = "name", source = "dto.label") @Reverse Person map(Dto dto);' |
                ['public record Person(String name) {}', 'public record Dto(String title, String label) {}'] |
                'new Dto("t", "l")' | 'Person[name=l]'
        'an ignored target' |
                '@Map(target = "surname", source = "person.lastName") @Map(target = "firstName", source = "person.firstName") Dto to(Person person); ' +
                        '@Ignore(target = "firstName") @Unmapped(target = Unmapped.Level.IGNORE, source = Unmapped.Level.IGNORE) @Reverse Person map(Dto dto);' |
                [bean('Person', 'lastName', 'firstName'), 'public record Dto(String surname, String firstName) {}'] |
                'new Dto("Lovelace", "Ada")' | 'null Lovelace'
        'a target that contains the derived one' |
                '@Map(target = "city", source = "p.address.city") Dto to(Person p); ' +
                        '@Map(target = "address", source = "fallback") @Reverse Person map(Dto dto, @Ambient Address fallback);' |
                ['public record Person(Address address) {}', 'public record Address(String city) {}', 'public record Dto(String city) {}'] |
                'new Dto("London"), new Address("Paris")' | 'Person[address=Address[city=Paris]]'
        'a target inside of the derived one' |
                '@Map(target = "x", source = "p.address") Dto to(Person p); ' +
                        '@Map(target = "address.city", source = "town") @Reverse Person map(Dto dto, @Ambient String town);' |
                ['public record Person(Address address) {}', 'public record Address(String city) {}', 'public record Dto(Address x) {}'] |
                'new Dto(new Address("London")), "Paris"' | 'Person[address=Address[city=Paris]]'
    }

    def 'the declarations of a third-party reader are reversed: #name'() {
        expect:
        run([mapper(methods)] + types, argument) == outcome

        where:
        name | methods | types | argument | outcome
        'a binding and a reverse declaration' |
                '@io.github.joke.percolate.thirdparty.Link(target = "surname", source = "person.lastName") ' +
                        '@Map(target = "firstName", source = "person.firstName") Dto to(Person person); ' +
                        '@io.github.joke.percolate.thirdparty.Mirror Person map(Dto dto);' |
                [PERSON, DTO] | 'new Dto("Lovelace", "Ada")' | 'Person[lastName=Lovelace, firstName=Ada]'
        'a replaced option' |
                '@io.github.joke.percolate.thirdparty.Link(target = "day", source = "person.born", format = "dd.MM.yyyy", ' +
                        'reverseFormat = "yyyy/MM/dd") Dto to(Person person); @Reverse Person map(Dto dto);' |
                ['public record Person(LocalDate born) {}', 'public record Dto(String day) {}'] |
                'new Dto("1815/12/10")' | 'Person[born=1815-12-10]'
    }

    def 'the level of the first method does not apply'() {
        def compilation = compile([], [
                mapper('@Unmapped(target = Unmapped.Level.IGNORE) @Map(target = "name", source = "person.name") Dto to(Person person); ' +
                        '@Reverse Person map(Dto dto);'),
                'public record Person(String name, int age) {}',
                'public record Dto(String name) {}'])

        expect:
        errors(compilation).size() == 1
        errors(compilation).first().contains("nothing sets 'age'")
    }

    // A class with a setter for each of its two properties, which shows them in the order of their names.
    private static String bean(String type, String first, String second) {
        def members = [first, second].collect { property ->
            def name = property.capitalize()
            "private String ${property}; public String get${name}() { return ${property}; } " +
                    "public void set${name}(String v) { ${property} = v; } "
        }.join('')
        "public class ${type} { ${members}public String toString() { return ${second} + \" \" + ${first}; } }".toString()
    }

    // A row that declares its own mapper type is taken as it is.
    private static String mapper(String methods) {
        methods.startsWith('@Mapper') ? methods : "@Mapper public interface TheMapper { ${methods} }".toString()
    }
}
