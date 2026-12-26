package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * An array that is an element is one value. The generated code compiles with every warning of javac as an error, also
 * if the array has a generic element type.
 */
@Tag('integration')
class ArrayElementMatrixSpec extends Specification {

    private static final List<String> STRICT = ['-Xlint:all,-processing', '-Werror']

    def 'a mapper method with varargs is overridden with varargs'() {
        def runner = new MapperRunner({ sources -> PercolateCompiler.compileWith(STRICT, *sources) })

        expect:
        runner.run(
                ['@Mapper public interface TheMapper { List<String> map(String... a);' +
                         ' default List<String> both() { return map("a", "b"); } }'],
                'both', '') == '[a, b]'
    }

    def '#source to #target of #argument gives #expected'() {
        def runner = new MapperRunner({ sources -> PercolateCompiler.compileWith(STRICT, *sources) })

        expect:
        runner.run(["@Mapper public interface TheMapper { ${target} map(${source} a); }"], 'map', argument) == expected

        where:
        source               | target                   | argument                           | expected
        'List<String>'       | 'List<String[]>'         | 'List.of("a", "b")'                | '[[a], [b]]'
        'String'             | 'List<String[]>'         | '"a"'                              | '[[a]]'
        'String'             | 'Set<String[]>'          | '"a"'                              | '[[a]]'
        'String'             | 'Stream<String[]>'       | '"a"'                              | '[[a]]'
        'String'             | 'Optional<String[]>'     | '"a"'                              | 'Optional[[a]]'
        'List<Set<String>>'  | 'Set<String>[]'          | 'List.of(Set.of("a"))'             | '[[a]]'
        'Set<String[]>'      | 'Set<String[]>[]'        | 'Set.<String[]>of(new String[] {"a"})' | '[[[a]]]'
        'List<String>'       | 'List<Optional<String>[]>' | 'List.of("a")'                   | '[[Optional[a]]]'
        'List<List<String>>' | 'List<List<String>[]>'   | 'List.of(List.of("a"))'            | '[[[a]]]'
        'List<String>'       | 'Optional<String>[]'     | 'List.of("a")'                     | '[Optional[a]]'
        'List<String>'       | 'List<String>[][]'       | 'List.of("a")'                     | '[[[a]]]'
    }
}
