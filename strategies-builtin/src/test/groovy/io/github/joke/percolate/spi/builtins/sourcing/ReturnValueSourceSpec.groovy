package io.github.joke.percolate.spi.builtins.sourcing

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * A name connects a source to the return value, and a type only selects the conversion: a method with one mapped
 * parameter uses it, and each other method names its source. An ambient parameter is a source only by its name.
 */
@Tag('integration')
class ReturnValueSourceSpec extends Specification {

    private static final String CONVERSION = 'default String conv(UUID id) { return id.toString(); }'

    private static final JavaFileObject TYPES = PercolateCompiler.source(
            'examples.Types',
            'package examples;',
            'import org.jspecify.annotations.NullMarked;',
            '@NullMarked',
            'public final class Types {',
            '    public static final class Text {}',
            '    public interface User { String getName(); }',
            '    public static final class View { public View(String name) {} }',
            '}')

    // ---- the implicit source ---------------------------------------------------------------------------------

    def '#method uses its one mapped parameter'() {
        when:
        Compilation compilation = compile(method, CONVERSION)

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains(expected)

        where:
        method                                                                | expected
        'List<String> list(List<UUID> ids);'                                  | 'ids.stream()'
        'String text(String something);'                                      | 'return something;'
        'String text(UUID id, @Ambient String prefix);'                       | 'return this.conv(id);'
        'List<String> list(List<UUID> ids, @Ambient List<String> other);'     | 'ids.stream()'
        'List<String> list(List<UUID> ids, @Ambient String prefix);'          | 'ids.stream()'
    }

    def '#method never uses the ambient parameter'() {
        when:
        Compilation compilation = compile(method)

        then:
        0 * _

        expect:
        !compilation.errors().empty

        where:
        method << [
                'String text(java.util.Date id, @Ambient String prefix);',
                'String text(@Ambient String prefix);',
                'List<String> list(List<java.util.Date> ids, @Ambient List<String> other);',
                'List<String> list(List<java.util.Date> ids, @Ambient String prefix);',
        ]
    }

    def 'an identity method is not a detour for a property'() {
        when:
        Compilation compilation = compile(
                'String text(String something);',
                '@Map(target = "name", source = "user.name")',
                'View view(User user);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('new Types.View(user.getName())')
    }

    def 'each compilation generates the same code'() {
        when:
        def first = compile('Set<String> all(List<UUID> ids, @Ambient List<String> other);', CONVERSION)
        def second = compile('Set<String> all(List<UUID> ids, @Ambient List<String> other);', CONVERSION)

        then:
        0 * _

        expect:
        generated(first) == generated(second)
    }

    // ---- the named source ------------------------------------------------------------------------------------

    def '#directive on #method selects the source'() {
        when:
        Compilation compilation = compile(directive, method, CONVERSION)

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains(expected)

        where:
        directive                  | method                                         | expected
        '@Map(source = "id")'      | 'String text(UUID id, String other);'          | 'return this.conv(id);'
        '@Map(source = "other")'   | 'String text(UUID id, String other);'          | 'return other;'
        '@Map(source = "prefix")'  | 'String text(UUID id, @Ambient String prefix);' | 'return prefix;'
        '@Map(source = "u.name")'  | 'String name(User u, Locale locale);'          | 'return u.getName();'
        '@Map(source = "b")'       | 'List<String> list(List<String> a, List<UUID> b);' | 'b.stream()'
        '@Map(constant = "x")'     | 'String text(String something);'               | 'return "x";'
        '@Map(constant = "x")'     | 'String text(UUID id, String other);'          | 'return "x";'
    }

    def 'an empty target and no target generate the same code'() {
        when:
        def without = compile('@Map(source = "id")', 'String text(UUID id, String other);', CONVERSION)
        def empty = compile('@Map(target = "", source = "id")', 'String text(UUID id, String other);', CONVERSION)

        then:
        0 * _

        expect:
        without.errors().empty
        generated(without) == generated(empty)
    }

    def 'the return value is bound one time'() {
        when:
        Compilation compilation = compile(
                '@Map(source = "a")',
                '@Map(source = "b")',
                'String text(String a, String b);')

        then:
        0 * _

        expect:
        messages(compilation) == ['text(java.lang.String,java.lang.String): duplicate target: the return value has more than one source or constant']
    }

    // ---- the errors ------------------------------------------------------------------------------------------

    def '#method has no source for its return value'() {
        when:
        Compilation compilation = compile(method)

        then:
        0 * _

        expect:
        messages(compilation) == [
                "the source of the return value of ${signature} is not declared. Name one of its parameters (${names})," +
                        " for example with @Map(source = \"${example}\")"]

        where:
        method                                               | signature                             | names       | example
        'String text(UUID id, Locale other);'                | 'text(java.util.UUID,java.util.Locale)' | 'id, other' | 'id'
        'String text(UUID id, String other);'                | 'text(java.util.UUID,java.lang.String)' | 'id, other' | 'id'
        'String text(@Ambient String prefix);'               | 'text(java.lang.String)'              | 'prefix'    | 'prefix'
        'List<String> list(List<String> a, List<String> b);' |
                'list(java.util.List<java.lang.String>,java.util.List<java.lang.String>)' | 'a, b' | 'a'
    }

    def 'a missing scalar conversion is named without the ambient parameter'() {
        when:
        Compilation compilation = compile('String text(java.util.Date id, @Ambient Locale locale);')

        then:
        0 * _

        expect:
        messages(compilation).any {
            it.contains(': no conversion from java.util.Date to java.lang.String')
        }
        !messages(compilation).any { it.substring(it.indexOf('): ')).contains('Locale') }
    }

    def 'a missing element conversion is named as a solution'() {
        when:
        Compilation compilation = compile('List<Text> list(List<UUID> ids);')

        then:
        0 * _

        expect:
        messages(compilation).any {
            it.contains(': no conversion from java.util.UUID to examples.Types.Text for an element of the return value')
        }
    }

    def 'a missing conversion of a named source names its type'() {
        when:
        Compilation compilation = compile('@Map(source = "text")', 'View view(UUID id, @Ambient Text text);')

        then:
        0 * _

        expect:
        !compilation.errors().empty
        !messages(compilation).any { it.substring(it.indexOf('): ')).contains('UUID') }
    }

    // ---- helpers ---------------------------------------------------------------------------------------------

    private Compilation compile(final String... members) {
        PercolateCompiler.compile(TYPES, PercolateCompiler.source(
                'examples.M',
                'package examples;',
                'import examples.Types.*;',
                'import io.github.joke.percolate.Ambient;',
                'import io.github.joke.percolate.Map;',
                'import io.github.joke.percolate.Mapper;',
                'import java.util.List;',
                'import java.util.Locale;',
                'import java.util.Set;',
                'import java.util.UUID;',
                'import org.jspecify.annotations.NullMarked;',
                '@NullMarked',
                '@Mapper',
                'public interface M {',
                *members,
                '}'))
    }

    // Without the note of the annotation processing framework that it could not process the mapper.
    private List<String> messages(final Compilation compilation) {
        compilation.errors().collect { summary(it.getMessage(null)) }.findAll { !it.contains('MiscError') }
    }

    private String generated(final Compilation compilation) {
        compilation.generatedSourceFile('examples.MImpl').get().getCharContent(true).toString()
                .replaceAll(/\n\s*/, '')
    }
}
