package io.github.joke.percolate.names

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

import static com.google.testing.compile.Compilation.Status.SUCCESS
import static io.github.joke.percolate.test.ErrorText.summary

/** The parameter names of compiled classes: when they are unknown, and what an error says then. */
@Tag('integration')
class ParameterNamesSpec extends Specification {

    private static final String PACKAGE = 'package m;'
    private static final String BEAN = 'public class In { public String getFirst() { return "f"; } ' +
            'public String getSecond() { return "s"; } }'
    private static final String TARGET = 'public class Out { final String v; ' +
            'public Out(String first, String second) { v = first + second; } public String toString() { return v; } }'
    private static final String UNNAMED = 'the class file of m.Out does not contain the parameter names of the ' +
            'constructor Out(java.lang.String,java.lang.String). Compile m.Out with -parameters'
    private static final String PERSON = 'public class Person { public String getName() { return "n"; } ' +
            'public String getTitle() { return "t"; } }'
    private static final String NAMED = 'public class Named { final String v; ' +
            'public Named(String name, String title) { v = name + title; } }'
    private static final String BASE = 'public interface Base { ' +
            '@io.github.joke.percolate.Map(target = "name", source = "person.name") ' +
            '@io.github.joke.percolate.Map(target = "title", source = "person.title") Named map(Person person); }'

    static JavaFileObject source(final String name, final String text) {
        PercolateCompiler.source("m.${name}", PACKAGE, text)
    }

    static Compilation against(
            final List<String> options, final Map<String, String> library, final Map<String, String> sources) {
        PercolateCompiler.compileAgainst(
                options,
                library.collect { name, text -> source(name, text) },
                sources.collect { name, text -> source(name, text) })
    }

    static List<String> errors(final Compilation compilation) {
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) }
    }

    static String mapper(final String body, final String head = '') {
        "@io.github.joke.percolate.Mapper${head} public interface M ${body}"
    }

    def 'a constructor without names gives one error: #declaration'() {
        def compilation = against(
                [], [In: BEAN, Out: TARGET], [M: mapper("{ ${declaration} Out map(In in); }")])

        expect:
        errors(compilation).size() == 1
        errors(compilation).first().contains(UNNAMED)
        !errors(compilation).first().contains('arg0')

        where:
        declaration << [
                '@io.github.joke.percolate.Map(target = "first", source = "in.first")',
                '@io.github.joke.percolate.Map(target = "first", source = "in.first") ' +
                        '@io.github.joke.percolate.Map(target = "second", source = "in.second")',
                '@io.github.joke.percolate.Ignore(target = "first")',
                '@io.github.joke.percolate.MapAll',
        ]
    }

    def 'a written position works for a constructor without names'() {
        def declarations = '@io.github.joke.percolate.Map(target = "arg0", source = "in.first") ' +
                '@io.github.joke.percolate.Map(target = "arg1", source = "in.second")'

        expect:
        against([], [In: BEAN, Out: TARGET], [M: mapper("{ ${declarations} Out map(In in); }")]).status() == SUCCESS
    }

    def 'a compiled constructor with debug information and a compiled record have names: #cause'() {
        def declarations = '@io.github.joke.percolate.Map(target = "first", source = "in.first") ' +
                '@io.github.joke.percolate.Map(target = "second", source = "in.second")'

        expect:
        against(options, [In: BEAN, Out: target], [M: mapper("{ ${declarations} Out map(In in); }")]).status() == SUCCESS

        where:
        cause         | options | target
        'debug'       | ['-g']  | TARGET
        'a record'    | []      | 'public record Out(String first, String second) {}'
    }

    def 'an inherited abstract method without names gives one error'() {
        def compilation = against(
                ['-g'], [Person: PERSON, Named: NAMED, Base: BASE], [M: mapper('extends Base {}')])

        expect:
        errors(compilation).size() == 1
        errors(compilation).first().contains('the class file of m.Base does not contain the parameter names of the ' +
                'method map(m.Person). Compile m.Base with -parameters')
    }

    def 'two compiled ambient parameters are not connected by their position'() {
        def library = [
                Out  : 'public class Out { public Out(String arg0) {} }',
                In   : 'public class In { public java.util.UUID getV() { return null; } }',
                Texts: 'public class Texts { public String text(java.util.UUID id, ' +
                        '@io.github.joke.percolate.Ambient String user, ' +
                        '@io.github.joke.percolate.Ambient String tenant) { return user; } }',
                Base : 'public interface Base { @io.github.joke.percolate.Map(target = "arg0", source = "arg0.v") ' +
                        'Out map(In in, @io.github.joke.percolate.Ambient String tenant, ' +
                        '@io.github.joke.percolate.Ambient String user); }',
        ]
        def compilation = against([], library, [M: mapper('extends Base {}', '(uses = Texts.class)')])

        expect:
        !errors(compilation).empty
        errors(compilation).any {
            it.contains('the class file of m.Texts does not contain the parameter names of the method text(') &&
                    it.contains('Compile m.Texts with -parameters, or write the key in @Ambient')
        }
    }

    def 'an ambient value of a mapper method without names has no key'() {
        def library = [
                Base: 'public interface Base { java.util.List<String> map(java.util.List<java.util.UUID> ids, ' +
                        '@io.github.joke.percolate.Ambient String tenant); }',
        ]
        def text = 'default String text(java.util.UUID id, @io.github.joke.percolate.Ambient("arg1") String t) ' +
                '{ return t; }'
        def compilation = against([], library, [M: mapper("extends Base { ${text} }")])

        expect:
        errors(compilation).any {
            it.contains('the class file of m.Base does not contain the parameter names of the method map(')
        }
    }

    def 'a written key is known'() {
        def library = [
                Texts: 'public class Texts { public String text(java.util.UUID id, ' +
                        '@io.github.joke.percolate.Ambient("locale") String l) { return l; } }',
                Base : 'public interface Base { java.util.List<String> map(java.util.List<java.util.UUID> ids, ' +
                        '@io.github.joke.percolate.Ambient("locale") String l); }',
        ]

        expect:
        errors(against([], library, [M: mapper('extends Base {}', '(uses = Texts.class)')])) == []
    }

    def 'an unknown name that nothing needs is no error'() {
        def library = [Texts: 'public class Texts { public String text(java.util.UUID id) { return "t"; } }']

        expect:
        errors(against([], library, [M: mapper('{ java.util.List<String> map(java.util.List<java.util.UUID> ids); }', '(uses = Texts.class)')])) == []
    }
}
