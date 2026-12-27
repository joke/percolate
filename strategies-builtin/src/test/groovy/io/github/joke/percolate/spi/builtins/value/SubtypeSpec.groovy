package io.github.joke.percolate.spi.builtins.value

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * A value of a subtype feeds its supertype without a conversion. Type arguments are invariant, as in Java, so a
 * {@code List<Integer>} for a {@code List<Number>} is mapped element by element.
 */
@Tag('integration')
class SubtypeSpec extends Specification {

    def 'a source #source for a target #target generates #code'() {
        when:
        def compilation = compile("${target} map(${source} s);")

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains("return ${code};")

        where:
        source                        | target                   | code
        'Integer'                     | 'Number'                 | 's'
        'String'                      | 'CharSequence'           | 's'
        'String'                      | 'Object'                 | 's'
        'Thread.State'                | 'Object'                 | 's'
        '@Nullable String'            | '@Nullable Object'       | 's'
        'String'                      | 'Comparable<String>'     | 's'
        'ArrayList<String>'           | 'List<String>'           | 'new ArrayList<>(s)'
        'ArrayList<@Nullable String>' | 'List<@Nullable String>' | 'new ArrayList<>(s)'
        'List<String>'                | 'Collection<String>'     | 'new ArrayList<>(s)'
        'LinkedHashSet<String>'       | 'Set<String>'            | 'new LinkedHashSet<>(s)'
        'Swapped<Integer, String>'    | 'Map<String, Integer>'   | 'new LinkedHashMap<>(s)'
        'List<Integer>'               | 'List<? extends Number>' | 'new ArrayList<>(s)'
        'List<Integer>'               | 'List<Number>'           | 's.stream().map(integer -> (Number) integer).<List<Number>>collect(ArrayList::new, List::add, List::addAll)'
        'List<@Nullable Integer>'     | 'List<@Nullable Number>' | 's.stream().map(integer -> (Number) integer).<List<Number>>collect(ArrayList::new, List::add, List::addAll)'
        'List<String>'                | 'List<Object>'           | 's.stream().map(string -> (Object) string).<List<Object>>collect(ArrayList::new, List::add, List::addAll)'
        'List<String>'                | 'Object[]'               | 's.stream().map(string -> (Object) string).toArray(Object[]::new)'
        'Names'                       | 'Set<String>'            | 's.stream().<Set<String>>collect(LinkedHashSet::new, Set::add, Set::addAll)'
        'Integer[]'                   | 'Number[]'               | 'Arrays.stream(s).map(integer -> (Number) integer).toArray(Number[]::new)'
        'Integer[]'                   | 'List<Number>'           | 'Arrays.stream(s).map(integer -> (Number) integer).<List<Number>>collect(ArrayList::new, List::add, List::addAll)'
        'int'                         | 'Number'                 | 's'
        'List<String>'                | 'Object'                 | 'new ArrayList<>(s)'
        'List<String>'                | 'Iterable<String>'       | 'new ArrayList<>(s)'
        'Stream<Integer>'             | 'Stream<Number>'         | 's.map(integer -> (Number) integer)'
        'Integer'                     | 'Optional<Number>'       | 'Optional.ofNullable(s)'
        'Integer'                     | 'List<Number>'           | 'new ArrayList<>(Collections.singletonList(s))'
    }

    def 'the elements of a class that implements a container are converted: #source for #target'() {
        when:
        def compilation = compile('default Integer conv(String s) { return 1; }', "${target} map(${source} s);")

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains("return s.stream().map(string -> this.conv(string)).${collector};")

        where:
        source              | target          | collector
        'List<String>'      | 'List<Integer>' | '<List<Integer>>collect(ArrayList::new, List::add, List::addAll)'
        'ArrayList<String>' | 'List<Integer>' | '<List<Integer>>collect(ArrayList::new, List::add, List::addAll)'
        'Names'             | 'Set<Integer>'  | '<Set<Integer>>collect(LinkedHashSet::new, Set::add, Set::addAll)'
    }

    def 'the lambda of a nested mapping has the type of the target: #source for #target'() {
        when:
        def compilation = compile("${target} map(${source} s);")

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains("return ${code};")

        where:
        source                          | target                       | code
        'List<List<Integer>>'           | 'List<List<Number>>'         | 's.stream().map(list -> list.stream().map(integer -> (Number) integer).<List<Number>>collect(ArrayList::new, List::add, List::addAll)).<List<List<Number>>>collect(ArrayList::new, List::add, List::addAll)'
        'List<Set<Integer>>'            | 'List<Set<Number>>'          | 's.stream().map(set -> set.stream().map(integer -> (Number) integer).<Set<Number>>collect(LinkedHashSet::new, Set::add, Set::addAll)).<List<Set<Number>>>collect(ArrayList::new, List::add, List::addAll)'
        'List<Optional<Integer>>'       | 'List<Optional<Number>>'     | 's.stream().map(optional -> optional.map(integer -> (Number) integer)).<List<Optional<Number>>>collect(ArrayList::new, List::add, List::addAll)'
        'Optional<Optional<Integer>>'   | 'Optional<Optional<Number>>' | 's.map(optional -> optional.map(integer -> (Number) integer))'
        'Optional<List<Integer>>'       | 'Optional<List<Number>>'     | 's.map(list -> list.stream().map(integer -> (Number) integer).<List<Number>>collect(ArrayList::new, List::add, List::addAll))'
        'List<List<ArrayList<String>>>' | 'List<List<List<String>>>'   | 's.stream().map(list -> list.stream().map(arrayList -> (List<String>) new ArrayList<>(arrayList)).<List<List<String>>>collect(ArrayList::new, List::add, List::addAll)).<List<List<List<String>>>>collect(ArrayList::new, List::add, List::addAll)'
        'List<Integer[]>'               | 'List<Number[]>'             | 's.stream().map(element -> Arrays.stream(element).map(integer -> (Number) integer).toArray(Number[]::new)).<List<Number[]>>collect(ArrayList::new, List::add, List::addAll)'
    }

    def 'a source #source for a target #target is an error'() {
        when:
        def compilation = compile("${target} map(${source} s);")

        then:
        0 * _

        expect:
        !compilation.errors().empty

        where:
        source                        | target
        'ArrayList<@Nullable String>' | 'List<String>'
        'MaybeNames'                  | 'List<String>'
        'MaybeNames'                  | 'Set<String>'
        '@Nullable String'            | 'Object'
        'List<@Nullable Integer>'     | 'List<Number>'
        'Number'                      | 'Integer'
        'List'                        | 'List<String>'
    }

    def 'Java assigns a primitive result, but a primitive source needs a conversion: #source for #target'() {
        when:
        def compilation = compile(member, "${target} map(${source} s);")

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains("return ${code};")

        where:
        member                                        | source   | target    | code
        'default int count(Long s) { return 1; }'     | 'Long'   | 'Integer' | 'this.count(s)'
        'default Integer count(Long s) { return 1; }' | 'Long'   | 'int'     | 'this.count(s)'
        'default int count(String s) { return 1; }'   | 'String' | 'long'    | 'this.count(s)'
        ''                                            | 'int'    | 'Integer' | 'Integer.valueOf(s)'
        ''                                            | 'int'    | 'long'    | '(long) s'
    }

    def 'a primitive ambient value feeds a parameter of its wrapper'() {
        when:
        def compilation = compile(
                'default Integer conv(String s, @io.github.joke.percolate.Ambient Integer k) { return k; }',
                'Integer map(String s, @io.github.joke.percolate.Ambient int k);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('return this.conv(s, k);')
    }

    def 'a raw list as the result of a method feeds a list'() {
        when:
        def compilation = compile('default List raw(String s) { return List.of(); }', 'List<Integer> map(String s);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('return this.raw(s);')
    }

    private static Compilation compile(final String... members) {
        PercolateCompiler.compile(PercolateCompiler.source(
                'examples.M',
                'package examples;',
                'import java.util.*;',
                'import java.util.stream.Stream;',
                'import org.jspecify.annotations.NullMarked;',
                'import org.jspecify.annotations.Nullable;',
                '@NullMarked',
                '@io.github.joke.percolate.Mapper',
                'public interface M {',
                *members,
                '}',
                'abstract class Names implements List<String> {}',
                'abstract class MaybeNames implements List<@Nullable String> {}',
                'abstract class Swapped<A, B> implements Map<B, A> {}'))
    }

    private static String generated(final Compilation compilation) {
        compilation.generatedSourceFile('examples.MImpl').get().getCharContent(true).toString()
                .replaceAll(/\n\s*/, '')
    }
}
