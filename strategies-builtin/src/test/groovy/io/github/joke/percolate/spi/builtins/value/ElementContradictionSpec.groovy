package io.github.joke.percolate.spi.builtins.value

import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * The exact error texts for a type argument with the wrong nullness: they name the target and its solution, and propose
 * a {@code defaultValue} only for a target that can have one.
 */
@Tag('integration')
class ElementContradictionSpec extends Specification {

    private static final String CONV = 'default Integer conv(String s) { return 1; }'
    private static final String SOLUTION = 'Declare the same nullness, or add a method that converts it'
    private static final String CONVERT =
            "add a method such as 'java.lang.Integer convert(@Nullable java.lang.String source)'"

    def 'the error of #what'() {
        when:
        def messages = messages(*members)

        then:
        0 * _

        expect:
        messages == [expected]

        where:
        what                     | members                                                                                          | expected
        'an element'             | [CONV, 'List<Integer> t(List<@Nullable String> s);']                                             | "the source of an element of the return value in t(List) can be null, but the target is not @Nullable. Make the target @Nullable, or $CONVERT"
        'an equal element'       | ['List<String> t(List<@Nullable String> s);']                                                    | "the source of the return value in t(List) has the type java.util.List<@Nullable java.lang.String>, but the target has the type java.util.List<java.lang.String>. $SOLUTION"
        'a Map'                  | ['@Map(target = "addresses", source = "s") T t(java.util.Map<String, @Nullable Integer> s);', 'class T { public T(java.util.Map<String, Integer> addresses) {} }'] | "the source of the target 'addresses' in t(Map) has the type java.util.Map<java.lang.String, @Nullable java.lang.Integer>, but the target has the type java.util.Map<java.lang.String, java.lang.Integer>. $SOLUTION"
        'a nested list'          | [CONV, 'List<List<Integer>> t(List<List<@Nullable String>> s);']                                 | "the source of an element of an element of the return value in t(List) can be null, but the target is not @Nullable. Make the target @Nullable, or $CONVERT"
        'the argument of a method' | ['default Integer size(List<String> s) { return 1; }', 'Integer t(List<@Nullable String> s);']  | "no conversion from java.util.List<@Nullable java.lang.String> to java.lang.Integer: a sequence never becomes one value. Add a method such as 'java.lang.Integer convert(java.util.List<@Nullable java.lang.String> source)'"
        'an ambient value that can be null' | ['default Integer conv(String s, @Ambient Long k) { return 1; }', 'Integer t(String s, @Ambient @Nullable Long k);'] | "the parameter 'k' of the method needs the ambient value 'k' of type @Nullable java.lang.Long, not assignable to declared type java.lang.Long, because the value can be null"
        'an element of an ambient list' | ['default Integer conv(String s, @Ambient List<String> k) { return 1; }', 'Integer t(String s, @Ambient List<@Nullable String> k);'] | "the parameter 'k' of the method needs the ambient value 'k' of type java.util.List<@Nullable java.lang.String>, not assignable to declared type java.util.List<java.lang.String>"
    }

    // No chain goes through a container, so the list of the method is not copied into the list of the target.
    def 'a method whose result has the wrong nullness is named'() {
        when:
        def messages = messages(
                'default List<@Nullable String> names(java.util.Date d) { return List.of(); }', 'List<String> t(java.util.Date s);')

        then:
        0 * _

        expect:
        messages.any { it.startsWith("'names(…)' cannot produce the return value in t(Date), because its result has the type" +
                " java.util.List<@Nullable java.lang.String> and java.util.List<java.lang.String> is necessary. $SOLUTION") }
    }

    private static List<String> messages(final String... members) {
        PercolateCompiler.compile(PercolateCompiler.source(
                'examples.M',
                'package examples;',
                'import io.github.joke.percolate.Ambient;',
                'import io.github.joke.percolate.Map;',
                'import java.util.List;',
                'import org.jspecify.annotations.Nullable;',
                '@org.jspecify.annotations.NullMarked',
                '@io.github.joke.percolate.Mapper',
                'public interface M {',
                *members,
                '}')).errors().collect { summary(it.getMessage(null)) }
                .findAll { !it.contains('MiscError') }
                .collect { shorten(it.replaceFirst(/^\w+\(.*?\): /, '')) }
    }

    private static String shorten(final String message) {
        message.replaceAll(/ t\((?:\w+\.)*(\w+).*?\)(?= |,)/, ' t($1)')
    }
}
