package io.github.joke.percolate.spi.builtins.accessor

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

/** A path through a nullable step reads the next member only from a value that is present, and gives null otherwise. */
@Tag('integration')
class NullablePathSpec extends Specification {

    private static final JavaFileObject TYPES = PercolateCompiler.source(
            'examples.Types',
            'package examples;',
            'import java.util.List;',
            'import java.util.Optional;',
            'import org.jspecify.annotations.NullMarked;',
            'import org.jspecify.annotations.Nullable;',
            '@NullMarked',
            'public final class Types {',
            '    public interface Source { @Nullable Address getAddress(); Address getHome(); }',
            '    public static final class Address {',
            '        public final String zip = "";',
            '        public String getCity() { return ""; }',
            '        public String street() { return ""; }',
            '        public int getNumber() { return 0; }',
            '        public boolean isActive() { return true; }',
            '        public @Nullable Country getCountry() { return null; }',
            '        public List<? extends Number> getCodes() { return List.of(); }',
            '        public Optional<String> getNote() { return Optional.empty(); }',
            '    }',
            '    public interface Country { String getName(); }',
            '    public static final class Text { public Text(@Nullable String value) {} }',
            '    public static final class Count { public Count(@Nullable Integer value) {} }',
            '    public static final class Flag { public Flag(@Nullable Boolean value) {} }',
            '    public static final class Codes { public Codes(@Nullable List<? extends Number> value) {} }',
            '    public static final class Sure { public Sure(String value) {} }',
            '}')

    def 'a nullable step before #member is read null-safe'() {
        when:
        Compilation compilation = compile(
                "@Map(target = \"value\", source = \"source.address.${segment}\")",
                "${target} map(Source source);")

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains(
                "new Types.${target}(Optional.ofNullable(source.getAddress()).map(address -> ${read}).orElse(null))")

        where:
        member                | segment  | target  | read
        'a getter'            | 'city'   | 'Text'  | 'address.getCity()'
        'an accessor method'  | 'street' | 'Text'  | 'address.street()'
        'a field'             | 'zip'    | 'Text'  | 'address.zip'
        'a primitive'         | 'number' | 'Count' | 'address.getNumber()'
        'a boolean'           | 'active' | 'Flag'  | 'address.isActive()'
    }

    def 'a list after a nullable step is read null-safe, and copied only if it is present'() {
        when:
        Compilation compilation = compile(
                '@Map(target = "value", source = "source.address.codes")',
                'Codes map(Source source);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('new Types.Codes(Optional.ofNullable(Optional.ofNullable(source.getAddress())' +
                '.map(address -> address.getCodes()).orElse(null)).map(list -> new ArrayList<>(list)).orElse(null))')
    }

    def 'two nullable steps are read one in the other'() {
        when:
        Compilation compilation = compile(
                '@Map(target = "value", source = "source.address.country.name")',
                'Text map(Source source);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('Optional.ofNullable(Optional.ofNullable(source.getAddress())' +
                '.map(address -> address.getCountry()).orElse(null)).map(country -> country.getName()).orElse(null)')
    }

    def 'the lambda parameter does not hide a parameter of the method'() {
        when:
        Compilation compilation = compile(
                '@Map(target = "value", source = "address.city")',
                'Text map(@Nullable Address address);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains(
                'Optional.ofNullable(address).map(address_ -> address_.getCity()).orElse(null)')
    }

    def 'a path without a nullable step is a plain chain'() {
        when:
        Compilation compilation = compile(
                '@Map(target = "value", source = "source.home.city")',
                'Sure map(Source source);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('new Types.Sure(source.getHome().getCity())')
    }

    def 'a default applies to a path with a nullable step'() {
        when:
        Compilation compilation = compile(
                '@Map(target = "value", source = "source.address.city", defaultValue = "?")',
                'Sure map(Source source);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('Objects.requireNonNullElse(Optional.ofNullable(source.getAddress())' +
                '.map(address -> address.getCity()).orElse(null), "?")')
    }

    private static Compilation compile(final String... members) {
        def lines = [
                'package examples;',
                'import examples.Types.*;',
                'import io.github.joke.percolate.Map;',
                'import org.jspecify.annotations.Nullable;',
                '@org.jspecify.annotations.NullMarked',
                '@io.github.joke.percolate.Mapper',
                'public interface M {',
                *members,
                '}']
        PercolateCompiler.compile(TYPES, PercolateCompiler.source('examples.M', lines as String[]))
    }

    private static String generated(final Compilation compilation) {
        compilation.generatedSourceFile('examples.MImpl').get().getCharContent(true).toString().replaceAll(/\n\s*/, '')
    }
}
