package io.github.joke.percolate.spi.builtins.value

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * A declared default is a part of each route of its binding, in code with and without null marking. Conversions can
 * run before and after it.
 */
@Tag('integration')
class DeclaredDefaultSpec extends Specification {

    private static final String TO_TEXT = 'default String conv(UUID id) { return ""; }'
    private static final String TO_NULLABLE = 'default @Nullable String conv(UUID id) { return null; }'
    private static final String TO_Q = 'default Q conv(String text) { return new Q(); }'
    private static final String TO_NUMBER = 'default Integer conv(String text) { return 1; }'
    private static final String PARSED =
            'LocalDate.parse(Objects.requireNonNullElse(s, "2026-01-01"), dateTimeFormatter)'
    private static final String PRINTED = 'Objects.requireNonNullElse(s.format(dateTimeFormatter), "none")'
    private static final String DATE = ', format = "yyyy-MM-dd"'

    private static final String ONE = '@Map(source = "s", defaultValue = "x")'
    private static final String FORMAT = '@Map(source = "s", defaultValue = "x", format = "y")'
    private static final String MEMBER = '@Map(target = "a", source = "s", defaultValue = "x", format = "y")'
    private static final String VIEW_METHOD = 'View t(String s);'
    private static final String VIEW = 'class View { public View(String a) {} }'

    def '#method with the default #value generates #expected in #marking code'() {
        when:
        Compilation compilation = compile(marking, "@Map(source = \"s\", defaultValue = \"${value}\"${extra})",
                method, conversion)

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains("return ${expected};")

        where:
        [[method, value, extra, conversion, expected], marking] << [
                [
                        ['String t(@Nullable String s);', 'x', '', '', 'Objects.requireNonNullElse(s, "x")'],
                        ['String t(String s);', 'x', '', '', 'Objects.requireNonNullElse(s, "x")'],
                        ['@Nullable String t(@Nullable String s);', 'x', '', '',
                         'Objects.requireNonNullElse(s, "x")'],
                        ['String t(Optional<String> s);', 'x', '', '', 's.orElse("x")'],
                        ['String t(UUID s);', 'x', '', TO_TEXT, 'Objects.requireNonNullElse(this.conv(s), "x")'],
                        ['String t(UUID s);', 'x', '', TO_NULLABLE,
                         'Objects.requireNonNullElse(this.conv(s), "x")'],
                        ['String t(Optional<UUID> s);', 'x', '', TO_TEXT,
                         's.map(uUID -> this.conv(uUID)).orElse("x")'],
                        ['Q t(@Nullable String s);', 'x', '', TO_Q,
                         'this.conv(Objects.requireNonNullElse(s, "x"))'],
                        ['Q t(Optional<String> s);', 'x', '', TO_Q, 'this.conv(s.orElse("x"))'],
                        ['int t(@Nullable Integer s);', '5', '', '',
                         'Objects.requireNonNullElse(s, Integer.valueOf(5)).intValue()'],
                        ['int t(Integer s);', '5', '', '',
                         'Objects.requireNonNullElse(s, Integer.valueOf(5)).intValue()'],
                        ['long t(Optional<Integer> s);', '5', '', '',
                         '(long) s.orElse(Integer.valueOf(5)).intValue()'],
                        ['Long t(@Nullable Integer s);', '5', '', '',
                         'Long.valueOf((long) Objects.requireNonNullElse(s, Integer.valueOf(5)).intValue())'],
                        ['Integer t(@Nullable String s);', '5', '', TO_NUMBER,
                         'this.conv(Objects.requireNonNullElse(s, "5"))'],
                ],
                ['marked', 'unmarked'],
        ].combinations()
    }

    // The default is a literal for the source, and the target type has a literal of its own too. Both routes have the
    // same steps, so the default has to run first.
    def 'the default of a member behind an accessor runs before the method that converts it to #type'() {
        when:
        Compilation compilation = compile('marked',
                '@Map(target = "a", source = "s.v", defaultValue = "5")',
                'View t(Source s);',
                "default ${type} num(String text) { return ${result}; }",
                'interface Source { @Nullable String getV(); }',
                'class Money {}',
                "class View { public View(${type} a) {} }")

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('return new M.View(this.num(Objects.requireNonNullElse(s.getV(), "5")));')

        where:
        type      | result
        'Integer' | '1'
        'Money'   | 'new Money()'
    }

    def 'a #direction with a format takes the default of the text in #marking code'() {
        when:
        Compilation compilation = compile(marking,
                "@Map(source = \"s\", defaultValue = \"${value}\"${DATE})", method, '')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains("return ${expected};")

        where:
        direction | method                             | value        | marking    | expected
        'parse'   | 'LocalDate t(@Nullable String s);' | '2026-01-01' | 'marked'   | PARSED
        'parse'   | 'LocalDate t(String s);'           | '2026-01-01' | 'unmarked' | PARSED
        'print'   | 'String t(LocalDate s);'           | 'none'       | 'marked'   | PRINTED
        'print'   | 'String t(LocalDate s);'           | 'none'       | 'unmarked' | PRINTED
    }

    def 'the default of a member is applied next to a sibling, declared as #parameters'() {
        when:
        Compilation compilation = compile('marked',
                '@Map(target = "a", source = "s.name", defaultValue = "x")',
                '@Map(target = "b", source = "s.id", defaultValue = "y")',
                'View t(Source s);',
                TO_NULLABLE,
                'interface Source { @Nullable String getName(); UUID getId(); }',
                "class View { public View(${parameters}) {} }")

        then:
        0 * _

        expect:
        compilation.errors().empty
        verifyAll(generated(compilation)) {
            contains('Objects.requireNonNullElse(s.getName(), "x")')
            contains('Objects.requireNonNullElse(this.conv(s.getId()), "y")')
        }

        where:
        parameters << ['String a, String b', 'String b, String a']
    }

    // ---- errors never show the internal argument --------------------------------------------------------------

    def '#problem is reported without the name of the argument'() {
        when:
        Compilation compilation = compile('marked', *members)
        def messages = compilation.errors()*.getMessage(null)

        then:
        0 * _

        expect:
        messages.any { it.contains(expected) }
        !messages.any { it.contains('argument') || it.contains('<') }

        where:
        problem                         | members                             | expected
        'a default that is no literal'  | [ONE, 'Integer t(Integer s);']      | "cannot coerce \'x\' to Integer"
        'a missing conversion'          | [ONE, 'String t(UUID s);']          | 'no conversion from java.util.UUID to java.lang.String'
        'two directives for one member' | [MEMBER, MEMBER, VIEW_METHOD, VIEW] | "duplicate target 'a'"
        'two directives for one result' | [ONE, ONE, 'String t(String s);']   | 'duplicate target: the return value'
        'a format without an effect'    | [FORMAT, 'String t(String s);']     | "'format' has no effect on the return value"
        'a format of a member'          | [MEMBER, VIEW_METHOD, VIEW]         | "'format' has no effect on 'a'"
        'an unknown source'             | [ONE, 'String t(String u);']        | "unknown scope input 's'"
    }

    def 'an option without an effect is reported one time'() {
        when:
        Compilation compilation = compile('marked', FORMAT, 'String t(String s);')

        then:
        0 * _

        expect:
        compilation.errors().size() == 1
    }

    private static Compilation compile(final String marking, final String... members) {
        def lines = [
                'package examples;',
                'import java.time.LocalDate;',
                'import java.util.Optional;',
                'import java.util.UUID;',
                'import io.github.joke.percolate.Map;',
                'import org.jspecify.annotations.Nullable;',
                marking == 'marked' ? '@org.jspecify.annotations.NullMarked' : '',
                '@io.github.joke.percolate.Mapper',
                'public interface M {',
                *members,
                'class Q {}',
                '}']
        PercolateCompiler.compile(PercolateCompiler.source('examples.M', lines as String[]))
    }

    private static String generated(final Compilation compilation) {
        compilation.generatedSourceFile('examples.MImpl').get().getCharContent(true).toString().replaceAll(/\n\s*/, '')
    }
}
