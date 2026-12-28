package io.github.joke.percolate.spi.builtins.value

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * A value that can be absent and a target that does not accept this are a compile error with the solutions. The exact
 * texts, because an author reads nothing else.
 */
@Tag('integration')
class NullContradictionSpec extends Specification {

    private static final String CONV = 'default String conv(Date id) { return ""; }'
    private static final String MAYBE = 'default @Nullable String conv(Date id) { return null; }'
    private static final String SOURCE = 'interface S { @Nullable Date getId(); Date getSure();' +
            ' @Nullable Address getAddress(); Optional<Date> getOther(); @Nullable Integer getCount(); }'
    private static final String ADDRESS = 'interface Address { String getCity(); }'
    private static final String TEXT = 'class T { public T(String value) {} }'
    private static final String TWO_TEXTS = 'class T { public T(String value, Integer other) {} }'
    private static final String NUMBER = 'class T { public T(int value) {} }'
    private static final String VIEW = 'class View { public View(String name) {} }'
    private static final String SOLUTIONS = 'Make the target @Nullable, declare a defaultValue in @Map, or'
    private static final String FOR_ELEMENT = 'Make the target @Nullable, or'
    private static final String ID = '@Map(target = "value", source = "s.id") T t(S s);'

    def 'a source that can be null: #what'() {
        when:
        def messages = messages(*members)

        then:
        0 * _

        expect:
        messages == ["the source of ${target} can be null, but the target is not @Nullable. ${SOLUTIONS} add a" +
                             " method such as '${method}'"]

        where:
        what                    | target                          | method                                                                          | members
        'a slot'                | "the target 'value' in t(S)"    | 'java.lang.String convert(@Nullable java.util.Date source)'                     | [CONV, ID, TEXT]
        'no conversion'         | "the target 'value' in t(S)"    | 'java.lang.String convert(@Nullable java.util.Date source)'                     | [ID, TEXT]
        'a path'                | "the target 'value' in t(S)"    | 'java.lang.String convert(@Nullable java.lang.String source)'                   | ['@Map(target = "value", source = "s.address.city") T t(S s);', TEXT]
        'an unboxed value'      | "the target 'value' in t(S)"    | 'int convert(@Nullable java.lang.Integer source)'                               | ['@Map(target = "value", source = "s.count") T t(S s);', NUMBER]
        'a return value'        | 'the return value in t(String)' | 'java.lang.String convert(@Nullable java.lang.String source)'                   | [CONV, 'String t(@Nullable String s);']
        'a list'                | 'the return value in t(List)'   | 'java.util.List<java.lang.String> convert(@Nullable java.util.List<java.util.Date> source)' | [CONV, 'List<String> t(@Nullable List<Date> s);']
        'a default of a member' | "the target 'value' in t(S)"    | 'java.lang.String convert(@Nullable java.util.Date source)'                     | ['@Map(target = "other", source = "s.count", defaultValue = "1")', ID, TWO_TEXTS]
        'the only parameter'    | "the target 'value' in t(String)" | 'java.lang.String convert(@Nullable java.lang.String source)'                 | ['@Map(target = "value", source = "s") T t(@Nullable String s);', TEXT]
    }

    def 'a source that can be empty: #what'() {
        when:
        def messages = messages(*members)

        then:
        0 * _

        expect:
        messages == ["the source of ${target} can be empty, but the target is not @Nullable. ${solutions} add a" +
                             " method such as '${method}'"]

        where:
        what                   | target                                      | solutions   | method                                                                        | members
        'a slot'               | "the target 'value' in t(S)"                | SOLUTIONS   | 'java.lang.String convert(java.util.Optional<java.util.Date> source)'         | [CONV, '@Map(target = "value", source = "s.other") T t(S s);', TEXT]
        'a return value'       | 'the return value in t(Optional)'           | SOLUTIONS   | 'java.lang.String convert(java.util.Optional<java.lang.String> source)'       | ['String t(Optional<String> s);']
        'the only parameter'   | "the target 'value' in t(Optional)"         | SOLUTIONS   | 'java.lang.String convert(java.util.Optional<java.lang.String> source)'       | ['@Map(target = "value", source = "s") T t(Optional<String> s);', TEXT]
        'a list of one value'  | 'the return value in t(Optional)'           | SOLUTIONS   | 'java.util.List<java.lang.String> convert(java.util.Optional<java.lang.String> source)' | ['List<String> t(Optional<String> s);']
        'an element of a list' | 'an element of the return value in t(List)' | FOR_ELEMENT | 'java.lang.String convert(java.util.Optional<java.lang.String> source)'       | ['List<String> t(List<Optional<String>> s);']
    }

    def 'a conversion result that can be null: #what'() {
        when:
        def messages = messages(*members)

        then:
        0 * _

        expect:
        messages == ["'conv(…)' cannot produce ${target}, because its result can be null and the target is not" +
                             " @Nullable. ${solutions} use a method whose result is not @Nullable"]

        where:
        what                       | target                                                    | solutions   | members
        'a slot'                   | "the target 'value' in t(S)"                              | SOLUTIONS   | [MAYBE, '@Map(target = "value", source = "s.sure") T t(S s);', TEXT]
        'a return value'           | 'the return value in t(Date)'                             | SOLUTIONS   | [MAYBE, 'String t(Date s);']
        'an element of a list'     | 'an element of the return value in t(List)'               | FOR_ELEMENT | [MAYBE, 'List<String> t(List<Date> s);']
        'an element of an element' | 'an element of an element of the return value in t(List)' | FOR_ELEMENT | [MAYBE, 'List<List<String>> t(List<List<Date>> s);']
    }

    def 'a conversion before a method that does not accept null names the conversion and not the type between them'() {
        when:
        def messages = messages(
                'default @Nullable Long first(Date id) { return null; }',
                'default String second(Long value) { return ""; }',
                'String t(Date s);')

        then:
        0 * _

        expect:
        messages == ["'first(…)' is not used for the return value in t(Date), because its result can be null and the" +
                             ' next conversion does not accept null. Use a method whose result is not @Nullable']
    }

    def 'a member without a conversion is reported, and not a self-call of the method'() {
        when:
        def messages = messages('@Map(target = "name", source = "s.sure") View view(S s);', VIEW)

        then:
        0 * _

        expect:
        messages.size() == 1
        messages[0].contains("no conversion from java.util.Date to java.lang.String for the target 'name'")
    }

    def 'a self-call is reported if there is no other reason'() {
        when:
        def messages = messages('List<String> t(List<Date> s);')

        then:
        0 * _

        expect:
        messages.size() == 1
        messages[0].contains('no conversion from java.util.Date to java.lang.String for an element of the return value')
    }

    def 'an error of the declared source stays: #expected'() {
        when:
        def messages = messages(method)

        then:
        0 * _

        expect:
        messages.size() == 1
        messages[0].contains(expected)

        where:
        method                                                  | expected
        'String t(String a, String b);'                         | 'is not declared. Name one of its parameters (a, b)'
        'String t(@io.github.joke.percolate.Ambient String a);' | 'is not declared'
    }

    def 'a default that cannot be converted is the only error, and not that it has no effect'() {
        when:
        def messages = messages('@Map(target = "value", source = "s.count", defaultValue = "x") T t(S s);', NUMBER)

        then:
        0 * _

        expect:
        messages == ["cannot coerce 'x' to int (at the target 'value')"]
    }

    // The declared types of the mapper have short names, so the expected texts stay readable.
    private static List<String> messages(final String... members) {
        def lines = [
                'package examples;',
                'import java.util.*;',
                'import io.github.joke.percolate.Map;',
                'import org.jspecify.annotations.Nullable;',
                '@org.jspecify.annotations.NullMarked',
                '@io.github.joke.percolate.Mapper',
                'public interface M {',
                *members,
                SOURCE,
                ADDRESS,
                '}']
        Compilation compilation = PercolateCompiler.compile(PercolateCompiler.source('examples.M', lines as String[]))
        compilation.errors().collect { summary(it.getMessage(null)) }.findAll { !it.contains('MiscError') }.collect { shorten(it.replaceFirst(/^\w+\(.*?\): /, '')) }
    }

    private static String shorten(final String message) {
        message.replaceAll(/ t\((?:\w+\.)*(?:@[\w.]+ )?(\w+)(?:<.*?>+)?\)/, ' t($1)')
    }
}
