package io.github.joke.percolate.spi.builtins.methodcall

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * Generated methods can call themselves or each other only when the input gets smaller: a call on a part that an
 * accessor reads is valid recursion, a call on the whole parameter never ends and is never generated.
 */
@Tag('integration')
class SelfCallSpec extends Specification {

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
            '    public static final class B {}',
            '    public interface Node {',
            '        Node getNext();',
            '        List<Node> getChildren();',
            '        Optional<Node> getOther();',
            '    }',
            '    public static final class NextView { public NextView(NextView next) {} }',
            '    public static final class ChildrenView { public ChildrenView(List<ChildrenView> children) {} }',
            '    public static final class OtherView { public OtherView(@Nullable OtherView other) {} }',
            '}')

    def 'a list without a conversion of its elements is an error that names the missing conversion'() {
        when:
        Compilation compilation = compile('List<B> map(List<A> source);')

        then:
        0 * _

        expect:
        messages(compilation).any { it.contains('examples.Types.B') }
        !messages(compilation).any { it.contains('self-call') }
    }

    def 'a conversion of the unwrapped element is used instead of a self-call'() {
        when:
        Compilation compilation = compile(
                'List<@Nullable B> map(List<Optional<A>> source);',
                'default B conv(A a) { return new B(); }')

        then:
        0 * _

        expect:
        compilation.errors().empty
        verifyAll(generated(compilation)) {
            contains('this.conv(')
            !contains('this.map(')
        }
    }

    def 'recursion over #source is valid'() {
        when:
        Compilation compilation = compile(
                "@Map(target = \"${source}\", source = \"node.${source}\")",
                "${view} map(Node node);")

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains(call)

        where:
        source     | view           | call
        'next'     | 'NextView'     | 'this.map(node.getNext())'
        'children' | 'ChildrenView' | 'node.getChildren().stream()'
        'other'    | 'OtherView'    | 'node.getOther().map(node_ -> this.map(node_)).orElse(null)'
    }

    def 'recursion passes an ambient value on'() {
        when:
        Compilation compilation = compile(
                '@Map(target = "next", source = "node.next")',
                'NextView map(Node node, @Ambient String context);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('this.map(next, context)')
    }

    def 'two methods that build a member from the whole input of each other are one error that names both'() {
        when:
        Compilation compilation = compile(
                '@Map(target = "other", source = "source") Left left(A source);',
                '@Map(target = "other", source = "source") Right right(A source);',
                'class Left { public Left(Right other) {} }',
                'class Right { public Right(Left other) {} }')

        then:
        0 * _

        expect:
        messages(compilation).count { it.contains('call each other') } == 1
        messages(compilation).any {
            it.startsWith('left(examples.Types.A), right(examples.Types.A) call each other')
        }
    }

    // One method maps each element, and the other one would need a list around its whole source.
    def 'two methods that could only rebuild the input of each other are refused'() {
        when:
        Compilation compilation = compile('List<B> all(List<A> source);', 'List<B> one(A source);')

        then:
        0 * _

        expect:
        messages(compilation).any { it.contains(': no conversion from examples.Types.A to java.util.List') }
        messages(compilation).every { !it.contains('call each other') }
    }

    def 'two methods that call each other over the children of a node are valid'() {
        when:
        Compilation compilation = compile(
                'List<ChildrenView> all(List<Node> nodes);',
                '@Map(target = "children", source = "node.children")',
                'ChildrenView map(Node node);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('this.map(')
    }

    private Compilation compile(final String... members) {
        PercolateCompiler.compile(TYPES, PercolateCompiler.source(
                'examples.M',
                'package examples;',
                'import examples.Types.*;',
                'import io.github.joke.percolate.Ambient;',
                'import io.github.joke.percolate.Map;',
                'import io.github.joke.percolate.Mapper;',
                'import java.util.List;',
                'import java.util.Optional;',
                'import org.jspecify.annotations.NullMarked;',
                'import org.jspecify.annotations.Nullable;',
                '@NullMarked',
                '@Mapper',
                'public interface M {',
                *members,
                '}'))
    }

    private List<String> messages(final Compilation compilation) {
        compilation.errors().collect { summary(it.getMessage(null)) }
    }

    private String generated(final Compilation compilation) {
        compilation.generatedSourceFile('examples.MImpl').get().getCharContent(true).toString()
                .replaceAll(/\n\s*/, '')
    }
}
