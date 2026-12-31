package io.github.joke.percolate.spi.builtins.methodcall

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

import static io.github.joke.percolate.test.ErrorText.summary

/** If more than one method accepts the source, the method with the more specific parameter wins, as in Java. */
@Tag('integration')
class SpecificMethodSpec extends Specification {

    def 'the generated code calls #call for a #source, in each order of the declarations'() {
        when:
        def compilations = [[general, specific], [specific, general]]
                .collect { compile(*it, "Integer map(${source} s);") }

        then:
        0 * _

        expect:
        compilations.every { it.errors().empty && generated(it).contains("return this.${call}(s);") }

        where:
        general                                                 | specific                                          | source         | call
        'default Integer a(Object o) { return 1; }'             | 'default Integer b(CharSequence o) { return 1; }' | 'String'       | 'b'
        'default Integer a(CharSequence o) { return 1; }'       | 'default Integer b(String o) { return 1; }'       | 'String'       | 'b'
        'default Integer a(Number o) { return 1; }'             | 'default Integer b(Integer o) { return 1; }'      | 'Long'         | 'a'
        'default Integer a(Collection<String> o) { return 1; }' | 'default Integer b(List<String> o) { return 1; }' | 'List<String>' | 'b'
        'default Integer a(Collection<String> o) { return 1; }' | 'default Integer b(List<String> o) { return 1; }' | 'Set<String>'  | 'a'
        'default Integer a(long o) { return 1; }'               | 'default Integer b(int o) { return 1; }'          | 'int'          | 'b'
    }

    def 'two unrelated parameters are an ambiguity'() {
        when:
        def compilation = compile(
                'default Integer a(CharSequence s) { return 1; }',
                'default Integer b(Comparable<String> s) { return 1; }',
                'Integer map(String s);')

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(null)) }.any { it.startsWith('ambiguous conversion to java.lang.Integer') }
    }

    def 'a method of a used type wins if its parameter is more specific than the one of the mapper'() {
        def used = PercolateCompiler.source(
                'examples.Used',
                'package examples;',
                '@org.jspecify.annotations.NullMarked',
                'public final class Used {',
                '    public Integer b(CharSequence s) { return 1; }',
                '}')

        when:
        def compilation = PercolateCompiler.compile(
                used, mapper('uses = Used.class', 'default Integer a(Object o) { return 1; }', 'Integer map(String s);'))

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('return this.used.b(s);')
    }

    def 'a parameter List<String> is more specific than a raw List, which is no subtype of it'() {
        def used = PercolateCompiler.source(
                'examples.Used',
                'package examples;',
                '@org.jspecify.annotations.NullMarked',
                'public final class Used {',
                '    public Integer b(java.util.List s) { return 1; }',
                '}')

        when:
        def compilation = PercolateCompiler.compile(used,
                mapper('uses = Used.class', 'default Integer a(List<String> s) { return 1; }', 'Integer map(List<String> s);'))

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('return this.a(s);')
    }

    def 'a mapper without a method of its own that can be called is generated'() {
        when:
        def compilation = compile('String map(int s);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('return String.valueOf(s);')
    }

    def 'a method #member maps a #source to a #target with #code'() {
        when:
        def compilation = compile(member, "${target} map(${source} s);")

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains("return ${code};")

        where:
        member                                                                       | source               | target                | code
        'default Integer f(Object o) { return 1; }'                                  | 'List<String>'       | 'List<Integer>'       | 's.stream().map(string -> this.f(string)).<List<Integer>>collect(ArrayList::new, List::add, List::addAll)'
        'default Integer f(Object o) { return 1; }'                                  | 'List<String>'       | 'Integer'             | 'this.f(s)'
        'default Number f(Integer i) { return 1; }'                                  | 'Integer'            | 'Number'              | 'this.f(s)'
        'default Number f(Integer i) { return 1; }'                                  | 'List<Integer>'      | 'List<Number>'        | 's.stream().map(integer -> this.f(integer)).<List<Number>>collect(ArrayList::new, List::add, List::addAll)'
        'default Integer f(Object[] o) { return 1; }'                                | 'String[]'           | 'Integer'             | 'this.f(s)'
        'default ArrayList<Integer> f(List<String> l) { return new ArrayList<>(); }' | 'List<List<String>>' | 'List<List<Integer>>' | 's.stream().map(list -> (List<Integer>) this.f(list)).<List<List<Integer>>>collect(ArrayList::new, List::add, List::addAll)'
    }

    private static Compilation compile(final String... members) {
        PercolateCompiler.compile(mapper('', members))
    }

    private static JavaFileObject mapper(final String attributes, final String... members) {
        PercolateCompiler.source(
                'examples.M',
                'package examples;',
                'import java.util.*;',
                '@org.jspecify.annotations.NullMarked',
                "@io.github.joke.percolate.Mapper(${attributes})",
                'public interface M {',
                *members,
                '}')
    }

    private static String generated(final Compilation compilation) {
        compilation.generatedSourceFile('examples.MImpl').get().getCharContent(true).toString()
                .replaceAll(/\n\s*/, '')
    }
}
