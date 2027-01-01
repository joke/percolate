package io.github.joke.percolate.matrix

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Compilations.compile
import static io.github.joke.percolate.matrix.Compilations.errors
import static io.github.joke.percolate.matrix.Compilations.generated

/**
 * When a method is a getter, and under which name an accessor lists it: {@code getX()}, or {@code isX()} with a boolean
 * result. No accessor lists a static method.
 */
@Tag('integration')
class GetterNameSpec extends Specification {

    private static final String LEVEL = '@Unmapped(source = Unmapped.Level.ERROR) '
    private static final String OUT = 'public record Out(@Nullable String name) {}'
    private static final String OPEN_PERSON = 'public abstract class Person { public abstract String isOpen(); ' +
            'public static Builder builder() { return new Builder(); } ' +
            'public static class Builder { public Builder isOpen(String value) { return this; } ' +
            'public Builder open(String value) { return this; } public Person build() { return null; } } }'

    def 'the list of properties names a getter by its property and each other method by its name: #person'() {
        def mapper = ('@Mapper public interface TheMapper { ' +
                '@Map(target = "name", source = "person.fax") Out map(Person person); }').toString()

        expect:
        errors(compile([], [mapper, OUT, person])) == [
                "map(m.Person): the source 'person.fax' does not exist. Person has the properties ${listed}.".toString()]

        where:
        person                                                                    | listed
        'public interface Person { boolean isActive(); }'                         | 'active'
        'public interface Person { String isOpen(); }'                            | 'isOpen'
        'public class Person { public static String getDefault() { return "d"; } ' +
                'public String getName() { return "n"; } }'                       | 'name'
    }

    def 'an unread method with is and a result that is no boolean is named'() {
        def mapper = ("@Mapper public interface TheMapper { ${LEVEL}" +
                '@Map(target = "name", source = "person.name") Out map(Person person); }').toString()
        def person = 'public interface Person { String isOpen(); String name(); }'

        expect:
        errors(compile([], [mapper, OUT, person])) == [
                'map(m.Person): nothing reads \'person.isOpen\' of Person. Map it with @Map(target = "...", ' +
                        'source = "person.isOpen"), or leave it out with @Ignore(source = "person.isOpen")']
    }

    def 'a read method with is and a result that is no boolean is called'() {
        def mapper = ("@Mapper public interface TheMapper { ${LEVEL}" +
                '@Map(target = "name", source = "person.isOpen") Out map(Person person); }').toString()

        when:
        def compilation = compile([], [mapper, OUT, 'public interface Person { String isOpen(); }'])

        then:
        0 * _

        expect:
        errors(compilation) == []
        generated(compilation).contains('person.isOpen()')
    }

    def 'a builder beside a method with is needs #missing also if #declared is set'() {
        def mapper = ('@Mapper public interface TheMapper { ' +
                "@Map(target = \"${declared}\", source = \"dto.value\") Person map(Dto dto); }").toString()

        expect:
        errors(compile([], [mapper, OPEN_PERSON, 'public record Dto(String value) {}'])) == [
                "map(m.Dto): nothing sets '${missing}' of Person. Add @Map(target = \"${missing}\", ...), or keep the " +
                        "default of the class with @Ignore(target = \"${missing}\")"]

        where:
        declared | missing
        'isOpen' | 'open'
        'open'   | 'isOpen'
    }

    def 'a mapping of equal names sets the property beside a method with is'() {
        def mapper = '@Mapper public interface TheMapper { @MapAll(source = "dto") Person map(Dto dto); }'

        when:
        def compilation = compile([], [mapper, OPEN_PERSON, 'public record Dto(String isOpen, String open) {}'])

        then:
        0 * _

        expect:
        errors(compilation) == []
        verifyAll(generated(compilation)) {
            it.contains('String isOpen = dto.isOpen();')
            it.contains('String open = dto.open();')
            it.contains('Person.builder().isOpen(isOpen).open(open).build()')
        }
    }

    def 'a method with is alone does not show that a method of a builder is no property'() {
        def mapper = '@Mapper public interface TheMapper { @MapAll(source = "dto") Person map(Dto dto); }'
        def person = 'public class Person { public String isOpen() { return "o"; } ' +
                'public static Builder builder() { return new Builder(); } ' +
                'public static class Builder { public Builder open(String value) { return this; } ' +
                'public Builder add(String value) { return this; } public Person build() { return null; } } }'

        when:
        def compilation = compile([], [mapper, person, 'public record Dto(String open, String add) {}'])

        then:
        0 * _

        expect:
        errors(compilation) == []
        generated(compilation).contains('Person.builder().open(open).add(add).build()')
    }

    def 'a field beside a static getter is not asked for'() {
        def mapper = ("@Mapper public interface TheMapper { ${LEVEL}" +
                '@Map(target = "name", source = "person.name") Out map(Person person); }').toString()
        def person = 'public class Person { private int count = 1; ' +
                'public static int getCount() { return 0; } public String getName() { return "n"; } }'

        expect:
        errors(compile([], [mapper, OUT, person])) == []
    }
}
