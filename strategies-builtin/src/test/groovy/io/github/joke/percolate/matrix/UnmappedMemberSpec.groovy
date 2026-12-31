package io.github.joke.percolate.matrix

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Compilations.compile
import static io.github.joke.percolate.matrix.Compilations.errors

/**
 * When two segments of source paths are one property: they read the same member, or their names are equal. The
 * accessor of the manual, {@code FetchAccessor}, reads the segment {@code name} with {@code fetchName()}.
 */
@Tag('integration')
class UnmappedMemberSpec extends Specification {

    private static final String LEVEL = '@Unmapped(source = Unmapped.Level.ERROR) '
    private static final String PERSON = 'public interface Person { String fetchName(); }'
    private static final String OUT = 'public record Out(@Nullable String name) {}'

    def 'the method of an accessor of a third party is read by its segment: #declaration'() {
        def mapper = "@Mapper public interface TheMapper { ${LEVEL}${declaration} Out map(Person person); }".toString()

        expect:
        errors(compile([], [mapper, OUT, PERSON])) == []

        where:
        declaration << ['@Map(target = "name", source = "person.name")', '@MapAll(source = "person")']
    }

    def 'the method of an accessor of a third party is left out by its segment'() {
        def mapper = ("@Mapper public interface TheMapper { ${LEVEL}@Ignore(source = \"person.name\") " +
                '@Map(target = "name", source = "person.key") Out map(Person person); }').toString()

        expect:
        errors(compile([], [mapper, OUT, 'public interface Person { String fetchName(); String getKey(); }'])) == []
    }

    def 'a value of an accessor of a third party that a different declaration replaces is not reported'() {
        def mapper = ("@Mapper public interface TheMapper { ${LEVEL}" +
                '@MapAll(source = "patch", over = "current") Out map(Person current, Patch patch); }').toString()
        def types = ['public record Out(@Nullable String name, @Nullable String id) {}',
                     'public interface Person { String fetchName(); String fetchId(); }',
                     'public record Patch(String name) {}']

        expect:
        errors(compile([], [mapper] + types)) == []
    }

    def 'a path to a method that is no getter does not read the property of a getter: #person'() {
        def mapper = ("@Mapper public interface TheMapper { ${LEVEL}" +
                '@Map(target = "name", source = "person.isOpen") Out map(Person person); }').toString()

        expect:
        errors(compile([], [mapper, OUT, person])) == [
                'map(m.Person): nothing reads \'person.open\' of Person. Map it with @Map(target = "...", ' +
                        'source = "person.open"), or leave it out with @Ignore(source = "person.open")']

        where:
        person << [
                'public interface Person { String isOpen(); String open(); }',
                'public class Person { public String open; public String isOpen() { return "i"; } }',
        ]
    }

    def 'a segment reads each method with its name, so a getter and a method of one name are one property'() {
        def mapper = ("@Mapper public interface TheMapper { ${LEVEL}" +
                '@Map(target = "name", source = "person.getName") Out map(Person person); }').toString()

        expect:
        errors(compile([], [mapper, OUT, 'public interface Person { String getName(); String name(); }'])) == []
    }
}
