package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * A {@code @MapAll} and one {@code @Map} for each property, in the order of the properties, give the same class.
 */
@Tag('integration')
class MapAllCompilationSpec extends Specification {

    private static final String PERSON = 'public class Person { ' +
            'public String getName() { return "ann"; } public int getAge() { return 7; } ' +
            'public @Nullable String getNote() { return null; } ' +
            'public Optional<Address> getHome() { return Optional.empty(); } }'

    private static final String ADDRESS = 'public class Address { public String getCity() { return "rome"; } ' +
            'public String getZip() { return "1"; } }'

    private static final Map<String, String> FORMS = [
            'a record': 'public record Human(String name, Long age, @Nullable String note) {}',
            'a builder': 'public class Human { public static Builder builder() { return new Builder(); } ' +
                    'public static class Builder { public Builder name(String name) { return this; } ' +
                    'public Builder age(Long age) { return this; } public Builder note(@Nullable String note) { return this; } ' +
                    'public Human build() { return new Human(); } } }',
            'a constructor and setters': 'public class Human { public Human(String name) {} ' +
                    'public void setAge(Long age) {} public void setNote(@Nullable String note) {} }',
            'a bean': 'public class Human { public void setName(String name) {} public void setAge(Long age) {} ' +
                    'public void setNote(@Nullable String note) {} }',
            'a bean with two setters': 'public class Human { public void setName(String name) {} ' +
                    'public void setAge(String age) {} public void setAge(int age) {} ' +
                    'public void setNote(@Nullable String note) {} }',
    ]

    private static final String EACH = '@Map(target = "name", source = "person.name") ' +
            '@Map(target = "age", source = "person.age") @Map(target = "note", source = "person.note") '

    def 'the class for #form is the same'() {
        def types = [PERSON, ADDRESS, FORMS[form]]

        expect:
        generated('@MapAll(source = "person") Human map(Person person);', types) ==
                generated(EACH + 'Human map(Person person);', types)

        where:
        form << FORMS.keySet()
    }

    def 'the class for a patch over #form is the same'() {
        def patch = 'public class Patch { public String getName() { return "bob"; } }'
        def types = [PERSON, ADDRESS, patch, FORMS[form]]

        expect:
        generated('@MapAll(source = "patch", over = "person") Human map(Person person, Patch patch);', types) ==
                generated('@Map(target = "name", source = "patch.name") ' +
                        '@Map(target = "age", source = "person.age") @Map(target = "note", source = "person.note") ' +
                        'Human map(Person person, Patch patch);', types)

        where:
        form << FORMS.keySet()
    }

    def 'the class for a path with an Optional step is the same'() {
        def types = [PERSON, ADDRESS, 'public record Place(@Nullable String city, @Nullable String zip) {}']

        expect:
        generated('@MapAll(source = "person.home") Place map(Person person);', types) == generated(
                '@Map(target = "city", source = "person.home.city") @Map(target = "zip", source = "person.home.zip") ' +
                        'Place map(Person person);', types)
    }

    def 'the class for a nested target and a nested source is the same'() {
        def types = [PERSON, ADDRESS, 'public record Place(@Nullable String city, @Nullable String zip) {}',
                     'public record Human(String name, Place address) {}']

        expect:
        generated('@MapAll(source = "person") @MapAll(target = "address", source = "person.home") ' +
                'Human map(Person person);', types) == generated(
                '@Map(target = "address.city", source = "person.home.city") ' +
                        '@Map(target = "address.zip", source = "person.home.zip") ' +
                        '@Map(target = "name", source = "person.name") Human map(Person person);', types)
    }

    def 'an extra method of a builder gets no value'() {
        def person = 'public class Person { public String getName() { return "ann"; } ' +
                'public String getTag() { return "t"; } }'
        def human = 'public class Human { String name; java.util.List<String> tags; ' +
                'public static Builder builder() { return new Builder(); } ' +
                'public static class Builder { public Builder name(String name) { return this; } ' +
                'public Builder tags(java.util.List<String> tags) { return this; } ' +
                'public Builder tag(String tag) { return this; } public Human build() { return new Human(); } } }'
        def ignored = '@Ignore(target = "tags") '

        expect:
        !generated('@MapAll ' + ignored + 'Human map(Person person);', [person, human]).contains('.tag(')
    }

    def 'two accessors of one name are one source'() {
        def person = 'public class Person { public String getName() { return "a"; } public String name() { return "b"; } }'
        def types = [person, 'public record Human(String name) {}']

        expect:
        generated('@MapAll Human map(Person person);', types) ==
                generated('@Map(target = "name", source = "person.name") Human map(Person person);', types)
    }

    def 'a nested object with a method of the mapper calls this method'() {
        def types = [ADDRESS, 'public class Person { public Address getAddress() { return new Address(); } }',
                     'public record Place(String city) {}', 'public record Human(Place address) {}']
        def method = 'default Place place(Address address) { return new Place(address.getCity()); } '

        expect:
        generated('@MapAll Human map(Person person); ' + method, types).contains('place(person.getAddress())')
    }

    private static JavaFileObject source(final String body) {
        def name = (body =~ /(?:class|interface|record)\s+(\w+)/)[0][1]
        PercolateCompiler.source("m.${name}", 'package m;', 'import io.github.joke.percolate.*;',
                'import io.github.joke.percolate.Map;', 'import java.util.*;', 'import org.jspecify.annotations.*;', body)
    }

    private static String generated(final String method, final List<String> types) {
        def sources = (types + "@Mapper public interface M { ${method} }".toString()).collect { source(it) }
        sources << PercolateCompiler.source('m.package-info', '@org.jspecify.annotations.NullMarked', 'package m;')
        def compilation = PercolateCompiler.compileWith(['--release', '17'], sources as JavaFileObject[])
        assert compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) } == []
        compilation.generatedSourceFile('m.MImpl').get().getCharContent(true).toString()
    }
}
