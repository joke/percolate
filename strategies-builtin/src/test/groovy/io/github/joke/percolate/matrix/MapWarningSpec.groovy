package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * A class of the JDK that refuses a declared key or value is created nevertheless, with a warning.
 */
@Tag('integration')
class MapWarningSpec extends Specification {

    private static final String SORTED = 'needs keys that are Comparable'

    def 'a #target from a #source has the warnings #expected'() {
        def compilation = compile("${target} map(${source} a);")
        def warnings = compilation.warnings()*.getMessage(Locale.ROOT)

        expect:
        compilation.errors().empty
        compilation.generatedSourceFile('m.MImpl').present
        warnings.collect { kindOf(it) } == expected
        warnings.every { it.contains('in map(') }

        where:
        source                               | target                                                      | expected
        'Map<@Nullable String, String>'      | 'TreeMap<@Nullable String, String>'                         | ['TreeMap key']
        'Map<Plain, String>'                 | 'TreeMap<Plain, String>'                                    | ['TreeMap order']
        'Map<Long, String>'                  | 'SortedMap<Plain, String>'                                  | ['TreeMap order']
        'Map<String, @Nullable Long>'        | 'SortedMap<String, @Nullable String>'                       | []
        'Map<@Nullable String, String>'      | 'ConcurrentSkipListMap<@Nullable String, String>'           | ['ConcurrentSkipListMap key']
        'Map<String, @Nullable String>'      | 'ConcurrentNavigableMap<String, @Nullable String>'          | ['ConcurrentSkipListMap value']
        'Map<Long, String>'                  | 'ConcurrentSkipListMap<Plain, String>'                      | ['ConcurrentSkipListMap order']
        'Map<@Nullable String, String>'      | 'ConcurrentHashMap<@Nullable String, String>'               | ['ConcurrentHashMap key']
        'Map<String, @Nullable Long>'        | 'ConcurrentMap<String, @Nullable String>'                   | ['ConcurrentHashMap value']
        'Map<@Nullable String, String>'      | 'Hashtable<@Nullable String, String>'                       | ['Hashtable key']
        'Map<String, @Nullable Long>'        | 'Hashtable<String, @Nullable String>'                       | ['Hashtable value']
        'Map<@Nullable String, Long>'        | 'EnumMap<@Nullable Color, String>'                          | ['EnumMap key']
        'Map<@Nullable String, @Nullable Long>' | 'HashMap<@Nullable String, @Nullable String>'            | []
        'Map<String, @Nullable Long>'        | 'Refusing<@Nullable String>'                                | []
        'Map<String, Long>'                  | 'Annotated<? extends Long>'                                 | []
    }

    def 'a method of the author that gives the map has no warning'() {
        def compilation = compile(
                'ConcurrentMap<String, @Nullable String> map(Map<String, @Nullable Long> a);' +
                        ' default ConcurrentMap<String, @Nullable String> all(Map<String, @Nullable Long> a)' +
                        ' { return new ConcurrentHashMap<>(); }')

        expect:
        compilation.errors().empty
        compilation.warnings().empty
    }

    private static String kindOf(final String text) {
        def map = text.find(/an? (\w+) (?:does not|needs)/) { it[1] }
        if (text.contains(SORTED)) {
            return "${map} order".toString()
        }
        "${map} ${text.contains('a null key') ? 'key' : 'value'}".toString()
    }

    private static compile(final String methods) {
        PercolateCompiler.compile(
                PercolateCompiler.source('m.package-info', '@org.jspecify.annotations.NullMarked', 'package m;'),
                PercolateCompiler.source('m.Color', 'package m;', 'public enum Color { RED }'),
                PercolateCompiler.source(
                        'm.Plain',
                        'package m;',
                        'public class Plain {',
                        '    public static Plain of(Long id) { return new Plain(); }',
                        '}'),
                PercolateCompiler.source(
                        'm.Annotated',
                        'package m;',
                        'public class Annotated<T extends @org.jspecify.annotations.Nullable Number>',
                        '        extends java.util.HashMap<String, T> {}'),
                PercolateCompiler.source(
                        'm.Refusing',
                        'package m;',
                        'public class Refusing<T> extends java.util.concurrent.ConcurrentHashMap<String, T> {}'),
                PercolateCompiler.source(
                        'm.M',
                        'package m;',
                        'import java.util.*;',
                        'import java.util.concurrent.*;',
                        'import org.jspecify.annotations.Nullable;',
                        '@io.github.joke.percolate.Mapper',
                        "public interface M { ${methods} default Plain plain(Long id) { return Plain.of(id); } }"))
    }
}
