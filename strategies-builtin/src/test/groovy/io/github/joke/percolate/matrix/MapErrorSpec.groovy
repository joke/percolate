package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * A key or a value that cannot be converted gives exactly one error, which says if it is a key or a value.
 */
@Tag('integration')
class MapErrorSpec extends Specification {

    def 'a missing conversion in #methods names #place'() {
        def errors = errorsOf(methods)

        expect:
        errors.size() == 1
        errors.first().contains("no conversion from m.A to m.C for ${place}")

        where:
        methods                                                             | place
        '@io.github.joke.percolate.Map(target = "prices", source = "s.prices") T map(S s);'           | "a value of the target 'prices'"
        'Map<String, C> map(Map<String, A> a);'                             | 'a value of the return value'
        'Map<C, String> map(Map<A, String> a);'                             | 'a key of the return value'
        'List<Map<String, C>> map(List<Map<String, A>> a);'                 | 'a value of an element of the return value'
        'Map<String, List<C>> map(Map<String, List<A>> a);'                 | 'an element of a value of the return value'
        'Map<String, Map<C, String>> map(Map<String, Map<A, String>> a);'   | 'a key of a value of the return value'
        '@io.github.joke.percolate.Map(target = "groups", source = "v.groups") U map(V v);'           | "a value of an element of the target 'groups'"
    }

    def 'a generated method between two maps gives only the error for the missing conversion'() {
        def errors = errorsOf('Map<String, C> map(Map<String, A> a); Map<String, C> other(Map<String, A> a);')

        expect:
        errors.every { it.contains('no conversion from m.A to m.C for a value') }
        !errors.empty
    }

    def 'a difference of only the nullness of a value is one error with both types'() {
        def errors = errorsOf('Map<String, String> map(Map<String, @Nullable String> a);')

        expect:
        errors.size() == 1
        errors.first().contains('java.util.Map<java.lang.String, @Nullable java.lang.String>')
        errors.first().contains('java.util.Map<java.lang.String, java.lang.String>')
    }

    def 'a checked exception of the only conversion of a value is the error for an element'() {
        def errors = errorsOf(
                'Map<String, C> map(Map<String, A> a); default C one(A a) throws java.io.IOException { return new C(); }')
        def elements = errorsOf(
                'List<C> map(List<A> a); default C one(A a) throws java.io.IOException { return new C(); }')

        expect:
        errors.size() == 1
        elements.size() == 1
        errors.first().contains('java.io.IOException')
    }

    private static List<String> errorsOf(final String methods) {
        PercolateCompiler.compile(
                PercolateCompiler.source('m.package-info', '@org.jspecify.annotations.NullMarked', 'package m;'),
                PercolateCompiler.source('m.A', 'package m;', 'public class A {}'),
                PercolateCompiler.source('m.C', 'package m;', 'public class C {}'),
                holder('S', 'java.util.Map<String, A> prices'),
                holder('T', 'java.util.Map<String, C> prices'),
                holder('V', 'java.util.List<java.util.Map<String, A>> groups'),
                holder('U', 'java.util.List<java.util.Map<String, C>> groups'),
                PercolateCompiler.source(
                        'm.M',
                        'package m;',
                        'import java.util.*;',
                        'import org.jspecify.annotations.Nullable;',
                        '@io.github.joke.percolate.Mapper',
                        "public interface M { ${methods} }"))
                .errors().collect { summary(it.getMessage(Locale.ROOT)) }
    }

    private static holder(final String name, final String property) {
        def type = property.substring(0, property.lastIndexOf(' '))
        def field = property.substring(property.lastIndexOf(' ') + 1)
        PercolateCompiler.source(
                "m.${name}",
                'package m;',
                "public class ${name} {",
                "    private final ${type} ${field};",
                "    public ${name}(${type} ${field}) { this.${field} = ${field}; }",
                "    public ${type} get${field.capitalize()}() { return ${field}; }",
                '}')
    }
}
