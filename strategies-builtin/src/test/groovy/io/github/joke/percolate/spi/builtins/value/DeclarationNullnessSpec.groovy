package io.github.joke.percolate.spi.builtins.value

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * The nullness of an element comes from the class that declares the type, here the target class. The mark of the mapper
 * does not decide about it. The option {@code percolate.nullness.default} is {@code nullable} in each case.
 */
@Tag('integration')
class DeclarationNullnessSpec extends Specification {

    private static final List<String> DEFENSIVE = ['-Apercolate.nullness.default=nullable']

    def 'a target class without a mark accepts null elements from a null-marked mapper'() {
        when:
        def compilation = compile('', '@NullMarked')

        then:
        0 * _

        expect:
        compilation.errors().empty
    }

    def 'a null-marked target class accepts no null elements from a mapper #mapper'() {
        when:
        def compilation = compile('@NullMarked', mark)

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(null)) }.any {
            it.contains('its result can be null and the target is not @Nullable')
        }

        where:
        mapper             | mark
        'without a mark'   | ''
        'that is unmarked' | '@NullUnmarked'
        'that is marked'   | '@NullMarked'
    }

    private static Compilation compile(final String targetMark, final String mapperMark) {
        PercolateCompiler.compileWith(
                DEFENSIVE,
                PercolateCompiler.source(
                        'examples.Target',
                        'package examples;',
                        'import java.util.List;',
                        'import org.jspecify.annotations.NullMarked;',
                        "${targetMark} public final class Target {",
                        '    public Target(List<java.util.Date> items) {}',
                        '}'),
                PercolateCompiler.source(
                        'examples.Source',
                        'package examples;',
                        'import java.util.List;',
                        'import org.jspecify.annotations.NullMarked;',
                        '@NullMarked public final class Source {',
                        '    public List<String> getItems() { return List.of(); }',
                        '}'),
                PercolateCompiler.source(
                        'examples.TestMapper',
                        'package examples;',
                        'import io.github.joke.percolate.Map;',
                        'import io.github.joke.percolate.Mapper;',
                        'import org.jspecify.annotations.NullMarked;',
                        'import org.jspecify.annotations.NullUnmarked;',
                        'import org.jspecify.annotations.Nullable;',
                        "@Mapper ${mapperMark} public interface TestMapper {",
                        '    @Map(target = "items", source = "source.items")',
                        '    Target map(Source source);',
                        '    default java.util.@Nullable Date parse(String text) { return null; }',
                        '}'))
    }
}
