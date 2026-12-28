package io.github.joke.percolate.spi.builtins

import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * A pattern, a zone or an option value that has no meaning is an error of the compilation, not of the run.
 */
@Tag('integration')
class DeclaredValueSpec extends Specification {

    def '#source to #target with #binding is refused'() {
        when:
        def compilation = compile([], source, target, binding)

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) }.any { it.contains(reason) }

        where:
        source          | target          | binding                          | reason
        'String'        | 'LocalDate'     | 'format = "yyyy-qq-RRR{"'        | 'format "yyyy-qq-RRR{" is not a pattern'
        'LocalDate'     | 'String'        | 'format = "yyyy-qq-RRR{"'        | 'format "yyyy-qq-RRR{" is not a pattern'
        'String'        | 'java.util.Date' | 'format = "bbbb"'               | 'format "bbbb" is not a pattern'
        'java.util.Date' | 'String'       | 'format = "bbbb"'                | 'format "bbbb" is not a pattern'
        'String'        | 'Instant'       | 'format = "yyyy-qq-RRR{"'        | 'format "yyyy-qq-RRR{" is not a pattern'
        'Instant'       | 'String'        | 'format = "{"'                   | 'format "{" is not a pattern'
        'Instant'       | 'LocalDateTime' | 'zone = "Europ/Berlin"'          | 'zone "Europ/Berlin" is not a zone'
        'LocalDateTime' | 'Instant'       | 'zone = "Europ/Berlin"'          | 'zone "Europ/Berlin" is not a zone'
        'Instant'       | 'String'        | 'format = "HH", zone = "Nowhere"' | 'zone "Nowhere" is not a zone'
        'String'        | 'Instant'       | 'format = "HH", zone = "Nowhere"' | 'zone "Nowhere" is not a zone'
    }

    def 'the option #option is refused'() {
        when:
        def compilation = compile(["-A${option}".toString()], 'String', 'String', null)

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) } == [error]

        where:
        option                                  | error
        'percolate.switch.style=clasic'         |
                "the option percolate.switch.style has the value 'clasic'. It takes AUTO, CLASSIC or ARROW"
        'percolate.time.zone=Europ/Berlin'      |
                "the option percolate.time.zone has the value 'Europ/Berlin'. It takes a zone such as Europe/Berlin or +01:00"
        'percolate.nullness.default=perhaps'    |
                "the option percolate.nullness.default has the value 'perhaps'. It takes nonnull or nullable"
        'percolate.nullness.unreadable=warning' |
                "the option percolate.nullness.unreadable has the value 'warning'. It takes error or ignore"
        'percolate.helpers.visibility=wombat'   |
                "the option percolate.helpers.visibility has the value 'wombat'. It takes private, package, protected or public"
        'percolate.helpers.static=yes'          |
                "the option percolate.helpers.static has the value 'yes'. It takes true or false"
        'percolate.methods.final=ture'          |
                "the option percolate.methods.final has the value 'ture'. It takes true or false"
        'percolate.docTags'                     |
                'the option percolate.docTags has no value. It takes true or false'
    }

    def 'the values #options are accepted'() {
        when:
        def compilation = compile(options.collect { "-A${it}".toString() },
                'Instant', 'String', 'format = "HH:mm", zone = "+01:00"')

        then:
        0 * _

        expect:
        compilation.errors().empty

        where:
        options << [
                ['percolate.switch.style=arrow', 'percolate.time.zone=Europe/Berlin', 'percolate.nullness.default=NULLABLE'],
                ['percolate.switch.style=', 'percolate.time.zone=', 'percolate.nullness.default=',
                 'percolate.nullness.unreadable=IGNORE', 'percolate.helpers.visibility=Package'],
                ['percolate.helpers.static=FALSE', 'percolate.methods.final=True'],
        ]
    }

    // money.scale is the option of a strategy of this test; no one declares other.scale.
    def 'an option that a strategy declares is known to the compiler, and its values are checked'() {
        when:
        def known = compile(['-Xlint:processing', '-Amoney.scale=2', '-Aother.scale=2'], 'String', 'String', null)
        def wrong = compile(['-Amoney.scale=3'], 'String', 'String', null)

        then:
        0 * _

        expect:
        known.errors().empty
        known.warnings()*.getMessage(Locale.ROOT).findAll { it.contains('.scale') }.every { !it.contains('money.scale') }
        known.warnings()*.getMessage(Locale.ROOT).any { it.contains('other.scale') }
        wrong.errors().collect { summary(it.getMessage(Locale.ROOT)) } == ["the option money.scale has the value '3'. It takes 2 or 4"]
    }

    // A declaration stands at a property, so the value that it is about is the property of a bean.
    private static compile(List<String> options, String source, String target, String binding) {
        def declaration = binding ? ", ${binding}" : ''
        PercolateCompiler.compileWith(options,
                PercolateCompiler.source(
                        'examples.M',
                        'package examples;',
                        'import io.github.joke.percolate.Map;',
                        'import java.time.*;',
                        '@org.jspecify.annotations.NullMarked',
                        '@io.github.joke.percolate.Mapper',
                        "public interface M { @Map(target = \"value\", source = \"in.value\"${declaration}) Out map(In in); }"),
                PercolateCompiler.source(
                        'examples.In',
                        'package examples;',
                        'import java.time.*;',
                        "public class In { public ${source} getValue() { return null; } }"),
                PercolateCompiler.source(
                        'examples.Out',
                        'package examples;',
                        'import java.time.*;',
                        "public class Out { public Out(${target} value) {} }"))
    }
}
