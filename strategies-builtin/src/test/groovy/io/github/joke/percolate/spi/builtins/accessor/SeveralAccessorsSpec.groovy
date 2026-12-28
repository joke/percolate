package io.github.joke.percolate.spi.builtins.accessor

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * Two accessors of one segment can have different types or a different nullness. Each of them is a possible source, and
 * the cost of the complete plan decides.
 */
@Tag('integration')
class SeveralAccessorsSpec extends Specification {

    def 'a target #target from the members "#members" reads #code'() {
        when:
        def compilation = compile(members, target, 's.x', member)

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains(code)

        where:
        members                                                                      | target      | member                                           | code
        'public String getX() { return ""; } public int x;'                          | 'int'       | ''                                               | 'new Target(s.x)'
        'public String getX() { return ""; } public int x;'                          | 'String'    | ''                                               | 'new Target(s.getX())'
        'public String getX() { return ""; } public int x;'                          | 'Long'      | 'default Long conv(String s) { return 1L; }'     | 'new Target(this.conv(s.getX()))'
        'public String getX() { return ""; } public Integer x = 1;'                  | 'Long'      | 'default Long conv(Integer i) { return 1L; }'    | 'new Target(this.conv(s.x))'
        'public @Nullable String getX() { return null; } public String x = "";'      | 'String'    | ''                                               | 'new Target(s.x)'
        'public @Nullable String getX() { return null; } public String x = "";'      | '@Nullable String' | ''                                        | 'new Target(s.getX())'
        'public String getX() { return ""; } public String x = "";'                  | 'String'    | ''                                               | 'new Target(s.getX())'
        'public Set<String> getX() { return Set.of(); } public String x = "";'       | 'String'    | ''                                               | 'new Target(s.x)'
    }

    def 'the path continues from each accessor of a step in the middle'() {
        when:
        def compilation = compile(
                'public String getA() { return ""; } public Inner a = new Inner();', 'String', 's.a.b.c', '')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('new Target(s.a.getB().c)')
    }

    def 'no accessor with a conversion gives one error for the target'() {
        when:
        def compilation = compile('public String getX() { return ""; } public int x;', 'java.util.Date', 's.x', '')

        then:
        0 * _

        expect:
        def messages = compilation.errors().collect { summary(it.getMessage(null)) }.findAll { !it.contains('MiscError') }
        messages.size() == 1
        messages[0].contains("the target 'x'") || messages[0].contains('java.util.Date')
    }

    private static Compilation compile(
            final String members, final String target, final String path, final String member) {
        PercolateCompiler.compile(PercolateCompiler.source(
                'examples.M',
                'package examples;',
                'import java.util.Set;',
                'import org.jspecify.annotations.NullMarked;',
                'import org.jspecify.annotations.Nullable;',
                '@NullMarked',
                '@io.github.joke.percolate.Mapper',
                'public interface M {',
                "@io.github.joke.percolate.Map(target = \"x\", source = \"${path}\")",
                'Target map(Source s);',
                member,
                '}',
                "@NullMarked class Source { ${members} }",
                '@NullMarked class Inner { public Leaf getB() { return new Leaf(); } public int b; }',
                '@NullMarked class Leaf { public int getC() { return 1; } public String c = ""; }',
                "@NullMarked class Target { Target(${target} x) {} }"))
    }

    private static String generated(final Compilation compilation) {
        compilation.generatedSourceFile('examples.MImpl').get().getCharContent(true).toString()
                .replaceAll(/\n\s*/, '')
    }
}
