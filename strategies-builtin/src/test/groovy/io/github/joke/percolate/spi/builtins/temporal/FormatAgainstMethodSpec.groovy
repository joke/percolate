package io.github.joke.percolate.spi.builtins.temporal

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/** A parse with a declared {@code format} is a normal conversion, so its cost decides against a method of the mapper. */
@Tag('integration')
class FormatAgainstMethodSpec extends Specification {

    def 'a #target is parsed with the format and not through the unrelated method "#method"'() {
        when:
        def compilation = compile(target, method)

        then:
        0 * _

        expect:
        compilation.errors().empty
        def code = compilation.generatedSourceFile('examples.MImpl').get().getCharContent(true).toString()
                .replaceAll(/\n\s*/, '')
        code.contains(parse)
        !code.contains('this.x(')

        where:
        target      | method                                                           | parse
        'LocalDate' | 'default LocalDateTime x(String s) { return LocalDateTime.MIN; }' | 'LocalDate.parse(s.getDay(), '
        'Instant'   | 'default LocalDateTime x(String s) { return LocalDateTime.MIN; }' | 'Instant::from'
        'Date'      | 'default Instant x(String s) { return Instant.EPOCH; }'           | 'new SimpleDateFormat("yyyy-MM-dd").parse(s.getDay())'
    }

    def 'a method for the complete conversion wins, and the format has no effect'() {
        when:
        def compilation = compile('LocalDate', 'default LocalDate x(String s) { return LocalDate.MIN; }')

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(null)) } ==
                ["map(examples.Source): 'format' has no effect on 'day'. Remove it"]
    }

    private static Compilation compile(final String target, final String method) {
        PercolateCompiler.compile(PercolateCompiler.source(
                'examples.M',
                'package examples;',
                'import java.time.Instant;',
                'import java.time.LocalDate;',
                'import java.time.LocalDateTime;',
                'import java.util.Date;',
                'import org.jspecify.annotations.NullMarked;',
                '@NullMarked',
                '@io.github.joke.percolate.Mapper',
                'public interface M {',
                '@io.github.joke.percolate.Map(target = "day", source = "s.day", format = "yyyy-MM-dd")',
                'Target map(Source s);',
                method,
                '}',
                '@NullMarked class Source { public String getDay() { return ""; } }',
                "@NullMarked class Target { Target(${target} day) {} }"))
    }
}
