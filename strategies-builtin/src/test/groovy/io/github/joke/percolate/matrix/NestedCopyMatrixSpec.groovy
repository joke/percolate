package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import spock.lang.Specification
import spock.lang.Tag

/**
 * A copy of a container inside of a container, where only the nullness of an inner type differs: it keeps the declared
 * type, also where Java has no target type for it.
 */
@Tag('integration')
class NestedCopyMatrixSpec extends Specification {

    def '#source to #target of #argument gives #expected'() {
        def mapper = "@Mapper public interface TheMapper { ${target} map(${source} a); }"

        expect:
        new MapperRunner().run([mapper], 'map', argument) == expected

        where:
        source                              | target                                                     | argument                           | expected
        'List<List<Integer>>'               | 'List<@Nullable List<Integer>>'                            | 'List.of(List.of(1))'              | '[[1]]'
        '@Nullable List<List<Integer>>'     | '@Nullable List<@Nullable List<@Nullable Integer>>'        | 'List.of(List.of(1))'              | '[[1]]'
        'List<List<List<Integer>>>'         | 'List<List<@Nullable List<Integer>>>'                      | 'List.of(List.of(List.of(1)))'     | '[[[1]]]'
        'Set<Set<Integer>>'                 | 'Set<@Nullable Set<@Nullable Integer>>'                    | 'Set.of(Set.of(1))'                | '[[1]]'
        '@Nullable List<List<@Nullable Integer>>' | '@Nullable List<@Nullable List<@Nullable Integer>>'  | 'List.of(List.of(1))'              | '[[1]]'
        'List<Set<@Nullable Integer>>'      | 'List<@Nullable Set<@Nullable Integer>>'                   | 'List.of(Set.of(1))'               | '[[1]]'
        '@Nullable List<List<Integer>>'     | 'Optional<List<@Nullable List<Integer>>>'                  | 'List.of(List.of(1))'              | 'Optional[[[1]]]'
        'Optional<List<Integer>>'           | 'Optional<List<@Nullable Integer>>'                        | 'Optional.of(List.of(1))'          | 'Optional[[1]]'
        'List<Optional<List<Integer>>>'     | 'List<Optional<List<@Nullable Integer>>>'                  | 'List.of(Optional.of(List.of(1)))' | '[Optional[[1]]]'
        'List<@Nullable List<Integer>>'     | 'List<Optional<List<Integer>>>'                            | 'Arrays.asList(List.of(1), null)'  | '[Optional[[1]], Optional.empty]'
    }

    // The copy goes into an Optional first, and the default follows in the next expression.
    def 'a copy with a default value keeps its type with locals.var=#var'() {
        def mapper = '@Mapper public interface TheMapper {' +
                ' @Map(source = "a", defaultValue = "d") List<String> map(@Nullable List<String> a); }'
        def compiler = { sources ->
            io.github.joke.percolate.test.PercolateCompiler.compileWith(
                    ["-Apercolate.locals.var=$var" as String], sources as javax.tools.JavaFileObject[])
        }

        expect:
        new MapperRunner(compiler).run([mapper], 'map', 'new Object[] {null}[0] == null ? null : List.of()') == '[d]'

        where:
        var << [false, true]
    }

    def 'a copy in a local variable with var keeps its type: #target'() {
        def mapper = "@Mapper public interface TheMapper { ${target} map(${source} a); }"
        def compiler = { sources ->
            io.github.joke.percolate.test.PercolateCompiler.compileWith(
                    ['-Apercolate.locals.var=true'], sources as javax.tools.JavaFileObject[])
        }

        expect:
        new MapperRunner(compiler).run([mapper], 'map', argument) == expected

        where:
        source                    | target                                  | argument                       | expected
        'List<List<Integer>>'     | 'List<@Nullable List<Integer>>'         | 'List.of(List.of(1))'          | '[[1]]'
        'List<List<List<Integer>>>' | 'List<List<@Nullable List<Integer>>>' | 'List.of(List.of(List.of(1)))' | '[[[1]]]'
    }
}
