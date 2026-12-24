package io.github.joke.percolate.spi.builtins.container

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

/**
 * The rules for one value apply to each element: null stays null, or is an error. The nullness of a type argument must
 * be equal at each depth, so percolate copies a container whose elements are never null for one with nullable elements.
 */
@Tag('integration')
class ElementNullnessSpec extends Specification {

    private static final JavaFileObject TYPES = PercolateCompiler.source(
            'examples.Types',
            'package examples;',
            'import java.util.List;',
            'import org.jspecify.annotations.NullMarked;',
            'import org.jspecify.annotations.Nullable;',
            '@NullMarked',
            'public final class Types {',
            '    public static final class Person { public String getName() { return ""; } }',
            '    public static final class View { public View(String name) {} }',
            '    public interface Address {}',
            '    public interface A {}',
            '}')

    private static final JavaFileObject MARKED = PercolateCompiler.source(
            'examples.Marked',
            'package examples;',
            '@org.jspecify.annotations.NullMarked',
            'public final class Marked { public Marked(java.util.List<Integer> xs) {} }')

    private static final JavaFileObject UNMARKED = PercolateCompiler.source(
            'examples.Unmarked',
            'package examples;',
            'public final class Unmarked { public Unmarked(java.util.List<Integer> xs) {} }')

    private static final String CONV = 'default Integer conv(String s) { return 1; }'
    private static final String SAFE = 'default Integer conv(@Nullable String s) { return 1; }'
    private static final String VIEW = '@Map(target = "name", source = "p.name") View view(Person p);'
    private static final String NAMES = 'default List<String> names(Integer i) { return List.of(); }'
    private static final String NULLABLE_NAMES = 'default List<@Nullable String> names(Integer i) { return List.of(); }'
    private static final String SIZE = 'default Integer size(List<String> s) { return 1; }'
    private static final String OR_EMPTY = 'default List<String> orEmpty(@Nullable List<String> s) { return s == null ? List.of() : s; }'
    private static final String OPEN = 'default Stream<String> open(@Nullable List<String> s) { return s == null ? Stream.of() : s.stream(); }'
    private static final String EACH = 'string -> this.conv(string)'
    private static final String DEFAULT_NULLABLE = '-Apercolate.nullness.default=nullable'

    def 'a source #source fails for a target #target'() {
        when:
        def compilation = compile([], *members, "${target} map(${source} s);")

        then:
        0 * _

        expect:
        !compilation.errors().empty

        where:
        source                               | target                | members
        'List<@Nullable String>'             | 'List<String>'        | []
        'List<@Nullable String>'             | 'Set<String>'         | []
        'List<@Nullable String>'             | 'List<Integer>'       | [CONV]
        'List<@Nullable String>'             | 'Integer'             | [SIZE]
        'Integer'                            | 'List<String>'        | [NULLABLE_NAMES]
        'List<@Nullable List<A>>'            | 'List<A>'             | []
        'java.util.Map<String, @Nullable A>' | 'java.util.Map<String, A>' | []
        'List<List<@Nullable String>>'       | 'List<List<String>>'  | []
        '@Nullable String[]'                 | 'String[]'            | []
        'List<@Nullable String>'             | 'List<List<String>>'  | []
    }

    def 'a source #source for a target #target generates #code'() {
        when:
        def compilation = compile([], *members, "${target} map(${source} s);")

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains("return ${code};")

        where:
        source                               | target                         | members  | code
        'List<@Nullable String>'             | 'List<@Nullable Integer>'      | [CONV]   | 's.stream().map(string -> Optional.ofNullable(string).map(string_ -> this.conv(string_)).orElse(null)).collect(Collectors.toList())'
        'List<@Nullable String>'             | 'List<Integer>'                | [SAFE]   | 's.stream().map(string -> this.conv(string)).collect(Collectors.toList())'
        'List<@Nullable String>'             | 'List<@Nullable Integer>'      | [SAFE]   | 's.stream().map(string -> this.conv(string)).collect(Collectors.toList())'
        'List<@Nullable Person>'             | 'List<@Nullable View>'         | [VIEW]   | 's.stream().map(person -> Optional.ofNullable(person).map(person_ -> this.view(person_)).orElse(null)).collect(Collectors.toList())'
        'List<String>'                       | 'List<@Nullable String>'       | []       | 's.stream().collect(Collectors.toList())'
        'List<String>'                       | 'Set<@Nullable String>'        | []       | 's.stream().collect(Collectors.toSet())'
        'String[]'                           | '@Nullable String[]'           | []       | 'Arrays.stream(s).toArray(String[]::new)'
        'List<List<String>>'                 | 'List<List<@Nullable String>>' | []       | 's.stream().map(list -> list.stream().collect(Collectors.toList())).collect(Collectors.toList())'
        'Integer'                            | 'List<@Nullable String>'       | [NAMES]  | 'this.names(s).stream().collect(Collectors.toList())'
        'List<@Nullable String>'             | 'List<@Nullable String>'       | []       | 'new ArrayList<>(s)'
        'List<String>'                       | 'List<? extends @Nullable String>' | []   | 'new ArrayList<>(s)'
        'java.util.Map<String, @Nullable A>' | 'java.util.Map<String, A>'     | ['default java.util.Map<String, A> present(java.util.Map<String, @Nullable A> m) { return new java.util.HashMap<>(); }'] | 'this.present(s)'
        'List<List<@Nullable String>>'       | 'List<List<@Nullable Integer>>' | [CONV]  | 's.stream().map(list -> list.stream().map(string -> Optional.ofNullable(string).map(string_ -> this.conv(string_)).orElse(null)).collect(Collectors.toList())).collect(Collectors.toList())'
        'Optional<@Nullable String>'         | 'Optional<Integer>'            | [SAFE]   | 's.map(string -> this.conv(string))'
    }

    def 'a list without a mark flattens only if its elements are never null: #option'() {
        when:
        def compilation = PercolateCompiler.compileWith(options, TYPES, mapper('', 'List<A> map(List<List<A>> s);'))

        then:
        0 * _

        expect:
        compilation.errors().empty == compiles

        where:
        option              | options            | compiles
        'the option is off' | []                 | true
        'nullable'          | [DEFAULT_NULLABLE] | false
    }

    def 'one #source becomes a #target, and null gives null: #code'() {
        when:
        def compilation = PercolateCompiler.compileWith(
                options, TYPES, mapper(mark, "${target} map(${source} s);"))

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains("return ${code};")

        where:
        mark          | options            | source             | target                             | code
        ''            | [DEFAULT_NULLABLE] | 'String'           | 'List<String>'                     | 'Optional.ofNullable(s).map(string -> List.of(string)).orElse(null)'
        ''            | [DEFAULT_NULLABLE] | 'String'           | 'Set<String>'                      | 'Optional.ofNullable(s).map(string -> Set.of(string)).orElse(null)'
        '@NullMarked' | []                 | '@Nullable String' | '@Nullable List<@Nullable String>' | 'Optional.ofNullable(s).map(string -> List.of(string)).orElse(null)'
        '@NullMarked' | []                 | '@Nullable String' | 'List<@Nullable String>'           | 'Stream.of(s).collect(Collectors.toList())'
        '@NullMarked' | []                 | 'String'           | 'List<@Nullable String>'           | 'List.of(s)'
    }

    // The method opens the list, so the list itself needs no null check. Its elements are then converted as usual.
    def 'a method that accepts null opens a #source for a #target: #code'() {
        when:
        def compilation = compile([], CONV, opener, "${target} map(${source} s);")

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains("return ${code};")

        where:
        source                         | target                    | opener   | code
        '@Nullable List<String>'       | 'List<Integer>'           | OR_EMPTY | "this.orEmpty(s).stream().map($EACH).collect(Collectors.toList())"
        '@Nullable List<String>'       | '@Nullable List<Integer>' | OR_EMPTY | "this.orEmpty(s).stream().map($EACH).collect(Collectors.toList())"
        '@Nullable List<String>'       | 'List<Integer>'           | OPEN     | "this.open(s).map($EACH).collect(Collectors.toList())"
        'List<@Nullable List<String>>' | 'List<List<Integer>>'     | OR_EMPTY | "s.stream().map(list -> this.orEmpty(list).stream().map($EACH).collect(Collectors.toList())).collect(Collectors.toList())"
        'List<@Nullable List<String>>' | 'List<Integer>'           | OPEN     | "s.stream().flatMap(list -> this.open(list).map($EACH)).collect(Collectors.toList())"
    }

    def 'the class of the target decides about its elements: #target in a mapper with "#mark"'() {
        when:
        def compilation = PercolateCompiler.compileWith([DEFAULT_NULLABLE], TYPES, MARKED, UNMARKED, mapper(mark,
                '@Map(target = "xs", source = "s") ' + target + ' map(List<@Nullable Integer> s);'))

        then:
        0 * _

        expect:
        compilation.errors().empty == compiles

        where:
        target     | mark          | compiles
        'Marked'   | ''            | false
        'Unmarked' | '@NullMarked' | true
    }

    private static Compilation compile(final List<String> options, final String... members) {
        PercolateCompiler.compileWith(options, TYPES, mapper('@NullMarked', members))
    }

    private static JavaFileObject mapper(final String mark, final String... members) {
        PercolateCompiler.source(
                'examples.M',
                'package examples;',
                'import examples.Types.*;',
                'import io.github.joke.percolate.Map;',
                'import java.util.List;',
                'import java.util.Optional;',
                'import java.util.Set;',
                'import java.util.stream.Stream;',
                'import org.jspecify.annotations.NullMarked;',
                'import org.jspecify.annotations.Nullable;',
                mark,
                '@io.github.joke.percolate.Mapper',
                'public interface M {',
                *members,
                '}')
    }

    private static String generated(final Compilation compilation) {
        compilation.generatedSourceFile('examples.MImpl').get().getCharContent(true).toString()
                .replaceAll(/\n\s*/, '')
    }
}
