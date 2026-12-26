package io.github.joke.percolate.spi.builtins.sourcing

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

/**
 * A target gets its value only from the source that its own binding declares. A source of another binding, or another
 * parameter, that already has the target type is never used instead, whatever the order of the targets.
 */
@Tag('integration')
class DeclaredSourceSpec extends Specification {

    private static final JavaFileObject TYPES = PercolateCompiler.source(
            'examples.Types',
            'package examples;',
            'import java.util.List;',
            'import java.util.Optional;',
            'import org.jspecify.annotations.NullMarked;',
            'import org.jspecify.annotations.Nullable;',
            '@NullMarked',
            'public final class Types {',
            '    public static final class A {}',
            '    public static final class Inner { public Inner(String text) {} }',
            '    public interface Source {',
            '        String getName();',
            '        @Nullable String getNullableName();',
            '        Optional<String> getNickname();',
            '        A getValue();',
            '        Long getCount();',
            '        int getSize();',
            '        List<String> getNames();',
            '        List<A> getValues();',
            '        Inner getInner();',
            '    }',
            '    public interface Node {',
            '        List<Node> getChildren();',
            '        Node getNext();',
            '        Optional<Node> getOther();',
            '    }',
            '}')

    def 'a target converts its own #own next to a sibling #sibling when declared as (#first, #second)'() {
        when:
        Compilation compilation = compile(
                target("${types[first]} ${first}, ${types[second]} ${second}"),
                "@Map(target = \"sibling\", source = \"source.${sibling}\")",
                "@Map(target = \"own\", source = \"source.${own}\"${extra})",
                'Target map(Source source);',
                'default String conv(A a) { return ""; }')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains(expected)

        where:
        [[own, sibling, ownType, siblingType, extra, expected], [first, second]] << [
                [
                        ['value', 'name', 'String', 'String', '', 'this.conv(source.getValue())'],
                        ['size', 'count', 'Long', 'Long', '', 'Long.valueOf((long) source.getSize())'],
                        ['values', 'names', 'List<String>', 'List<String>', '', 'source.getValues().stream()'],
                        ['nickname', 'nullableName', 'String', '@Nullable String', ', defaultValue = "x"',
                         'source.getNickname().orElse("x")'],
                ],
                [['own', 'sibling'], ['sibling', 'own']],
        ].combinations()
        types = [own: ownType, sibling: siblingType]
    }

    def 'the children of a node use their own sources when declared as (#parameters)'() {
        when:
        Compilation compilation = compile(
                target(parameters),
                '@Map(target = "children", source = "node.children")',
                '@Map(target = "next", source = "node.next")',
                '@Map(target = "other", source = "node.other")',
                'Target map(Node node);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        verifyAll(generated(compilation)) {
            contains('node.getChildren().stream()')
            contains('this.map(node.getNext())')
            it =~ /node\.getOther\(\)\.map\((\w+) -> this\.map\(\1\)\)\.orElse\(null\)/
        }

        where:
        parameters << [
                'List<Target> children, Target next, @Nullable Target other',
                'Target next, @Nullable Target other, List<Target> children',
        ]
    }

    def 'a nested target is assembled next to a sibling of its type when declared as (#parameters)'() {
        when:
        Compilation compilation = compile(
                target(parameters),
                '@Map(target = "sibling", source = "source.inner")',
                '@Map(target = "own.text", source = "source.name")',
                'Target map(Source source);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('new Types.Inner(source.getName())')

        where:
        parameters << ['Inner own, Inner sibling', 'Inner sibling, Inner own']
    }

    def 'a constant is used next to a sibling of its type when declared as (#parameters)'() {
        when:
        Compilation compilation = compile(
                target(parameters),
                '@Map(target = "sibling", source = "source.name")',
                '@Map(target = "own", constant = "fixed")',
                'Target map(Source source);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('"fixed"')

        where:
        parameters << ['String own, String sibling', 'String sibling, String own']
    }

    def 'another parameter of the target type is not used'() {
        when:
        Compilation compilation = compile(
                target('String own'),
                '@Map(target = "own", source = "source.value")',
                'Target map(String other, Source source);',
                'default String conv(A a) { return ""; }')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('new Target(this.conv(source.getValue()))')
    }

    def 'a declared source without a conversion is an error when declared as (#parameters)'() {
        when:
        Compilation compilation = compile(
                target(parameters),
                '@Map(target = "sibling", source = "source.name")',
                '@Map(target = "own", source = "source.value")',
                'Target map(Source source);')

        then:
        0 * _

        expect:
        compilation.errors().any { it.getMessage(null).contains("no conversion from examples.Types.A to java.lang.String for the target 'own'") }

        where:
        parameters << ['String own, String sibling', 'String sibling, String own']
    }

    private JavaFileObject target(final String parameters) {
        PercolateCompiler.source(
                'examples.Target',
                'package examples;',
                'import examples.Types.*;',
                'import java.util.List;',
                'import org.jspecify.annotations.NullMarked;',
                'import org.jspecify.annotations.Nullable;',
                '@NullMarked',
                'public final class Target {',
                "    public Target(${parameters}) {}",
                '}')
    }

    private Compilation compile(final JavaFileObject target, final String... members) {
        PercolateCompiler.compile(TYPES, target, PercolateCompiler.source(
                'examples.M',
                'package examples;',
                'import examples.Types.*;',
                'import io.github.joke.percolate.Map;',
                'import io.github.joke.percolate.Mapper;',
                'import org.jspecify.annotations.NullMarked;',
                '@NullMarked',
                '@Mapper',
                'public interface M {',
                *members,
                '}'))
    }

    private String generated(final Compilation compilation) {
        compilation.generatedSourceFile('examples.MImpl').get().getCharContent(true).toString()
                .replaceAll(/\n\s*/, '')
    }
}
