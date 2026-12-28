package io.github.joke.percolate.spi.builtins.value

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * A {@code @Nullable} result of a conversion method is handled like a {@code @Nullable} source: a non-null slot needs a
 * default, and an element of a non-null list is an error.
 */
@Tag('integration')
class NullableResultSpec extends Specification {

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
            '    public interface Source { A getValue(); }',
            '    public interface ListSource { List<A> getValue(); }',
            '    public interface OptionalSource { Optional<A> getValue(); }',
            '    public interface TextSource { Optional<String> getValue(); }',
            '    public static final class Target { public Target(B value) {} }',
            '    public static final class NullableTarget { public NullableTarget(@Nullable B value) {} }',
            '    public static final class PrimitiveTarget { public PrimitiveTarget(int value) {} }',
            '    public static final class TextTarget { public TextTarget(String value) {} }',
            '    public static final class ListTarget { public ListTarget(List<B> value) {} }',
            '    public static final class NullableListTarget {',
            '        public NullableListTarget(List<@Nullable B> value) {}',
            '    }',
            '    public static final class OptionalTarget { public OptionalTarget(Optional<B> value) {} }',
            '}')

    def 'a @Nullable result that feeds #slot is an error that names the method and the slot'() {
        when:
        Compilation compilation = compile(mapper(
                "default @Nullable ${result} conv(A a) { return null; }",
                '@Map(target = "value", source = "source.value")',
                "${target} map(Source source);"))

        then:
        0 * _

        expect:
        messages(compilation) == [refused("the target 'value' in map(examples.Types.Source)")]

        where:
        slot               | result    | target
        'a non-null slot'  | 'B'       | 'Target'
        'a primitive slot' | 'Integer' | 'PrimitiveTarget'
    }

    def 'a @Nullable result that is the non-null return value of the mapper is an error'() {
        when:
        Compilation compilation = compile(mapper(
                'default @Nullable B conv(A a) { return null; }',
                'B map(A a);'))

        then:
        0 * _

        expect:
        messages(compilation) == [refused('the return value in map(examples.Types.A)')]
    }

    def 'a @Nullable result feeds a @Nullable slot'() {
        when:
        Compilation compilation = compile(mapper(
                'default @Nullable B conv(A a) { return null; }',
                '@Map(target = "value", source = "source.value")',
                'NullableTarget map(Source source);'))

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('new Types.NullableTarget(this.conv(source.getValue()))')
    }

    def 'a @Nullable result of a used mapper is an error'() {
        def helper = PercolateCompiler.source(
                'examples.Helper',
                'package examples;',
                'import org.jspecify.annotations.Nullable;',
                '@org.jspecify.annotations.NullMarked',
                'public final class Helper {',
                '    public Types.@Nullable B conv(Types.A a) { return null; }',
                '}')
        def used = PercolateCompiler.source(
                'examples.M',
                'package examples;',
                'import examples.Types.*;',
                'import io.github.joke.percolate.Map;',
                '@org.jspecify.annotations.NullMarked',
                '@io.github.joke.percolate.Mapper(uses = Helper.class)',
                'public interface M {',
                '    @Map(target = "value", source = "source.value")',
                '    Target map(Source source);',
                '}')

        when:
        Compilation compilation = PercolateCompiler.compile(TYPES, helper, used)

        then:
        0 * _

        expect:
        messages(compilation) == [refused("the target 'value' in map(examples.Types.Source)")]
    }

    def 'a default applies to a @Nullable conversion result'() {
        when:
        Compilation compilation = compile(mapper(
                'default @Nullable String conv(A a) { return null; }',
                '@Map(target = "value", source = "source.value", defaultValue = "N/A")',
                'TextTarget map(Source source);'))

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('Objects.requireNonNullElse(this.conv(source.getValue()), "N/A")')
    }

    def 'a non-null method wins over a @Nullable method when it is declared #order'() {
        when:
        Compilation compilation = compile(mapper(
                first,
                second,
                '@Map(target = "value", source = "source.value")',
                'Target map(Source source);'))

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('new Types.Target(this.sure(source.getValue()))')

        where:
        order    | first                                            | second
        'first'  | 'default B sure(A a) { return new B(); }'        | 'default @Nullable B maybe(A a) { return null; }'
        'second' | 'default @Nullable B maybe(A a) { return null; }' | 'default B sure(A a) { return new B(); }'
    }

    def 'a null result for a list of non-null elements is an error'() {
        when:
        Compilation compilation = compile(mapper(
                'default @Nullable B conv(A a) { return null; }',
                '@Map(target = "value", source = "source.value")',
                'ListTarget map(ListSource source);'))

        then:
        0 * _

        expect:
        messages(compilation) == [refused("an element of the target 'value' in map(examples.Types.ListSource)", '')]
    }

    def 'a null result for a mapper method from list to list is an error of the conversion'() {
        when:
        Compilation compilation = compile(mapper(
                'default @Nullable B conv(A a) { return null; }',
                'java.util.List<B> map(java.util.List<A> source);'))

        then:
        0 * _

        expect:
        messages(compilation) == [refused('an element of the return value in map(java.util.List<examples.Types.A>)', '')]
    }

    def 'a list that permits null elements keeps a null result'() {
        when:
        Compilation compilation = compile(mapper(
                'default @Nullable B conv(A a) { return null; }',
                '@Map(target = "value", source = "source.value")',
                'NullableListTarget map(ListSource source);'))

        then:
        0 * _

        expect:
        compilation.errors().empty
        !generated(compilation).contains('ofNullable')
    }

    def 'an Optional element becomes empty for a null result'() {
        when:
        Compilation compilation = compile(mapper(
                'default @Nullable B conv(A a) { return null; }',
                '@Map(target = "value", source = "source.value")',
                'OptionalTarget map(OptionalSource source);'))

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('.map(')
    }

    def 'a list in code without null marking is mapped without a filter, if unspecified means nullable'() {
        def unmarked = PercolateCompiler.source(
                'examples.Plain',
                'package examples;',
                'import java.util.List;',
                'public final class Plain {',
                '    public interface Source { List<Types.A> getValue(); }',
                '    public static final class Target { public Target(List<Types.B> value) {} }',
                '}')
        def plain = PercolateCompiler.source(
                'examples.M',
                'package examples;',
                'import io.github.joke.percolate.Map;',
                '@io.github.joke.percolate.Mapper',
                'public interface M {',
                '    default Types.@org.jspecify.annotations.Nullable B conv(Types.A a) { return null; }',
                '    @Map(target = "value", source = "source.value")',
                '    Plain.Target map(Plain.Source source);',
                '}')

        when:
        Compilation compilation = PercolateCompiler.compileWith(
                ['-Apercolate.nullness.default=nullable'], TYPES, unmarked, plain)

        then:
        0 * _

        expect:
        compilation.errors().empty
        !generated(compilation).contains('filter')
    }

    def 'an Optional source with a default renders only orElse'() {
        when:
        Compilation compilation = compile(mapper(
                '@Map(target = "value", source = "source.value", defaultValue = "x")',
                'TextTarget map(TextSource source);'))

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('.orElse("x")')
        !generated(compilation).contains('requireNonNull')
    }

    private static JavaFileObject mapper(final String... members) {
        def lines = [
                'package examples;',
                'import examples.Types.*;',
                'import io.github.joke.percolate.Map;',
                'import org.jspecify.annotations.Nullable;',
                '@org.jspecify.annotations.NullMarked',
                '@io.github.joke.percolate.Mapper',
                'public interface M {',
                *members,
                '}']
        PercolateCompiler.source('examples.M', lines as String[])
    }

    private static String refused(final String target, final String byDefault = ' declare a defaultValue in @Map,') {
        "'conv(…)' cannot produce ${target}, because its result can be null and the target is not @Nullable. Make the" +
                " target @Nullable,${byDefault} or use a method whose result is not @Nullable"
    }

    // Without the error of auto-common for a mapper that waits for a later round.
    private static List<String> messages(final Compilation compilation) {
        compilation.errors().collect { summary(it.getMessage(null)) }.findAll { !it.contains('MiscError') }
    }

    private static Compilation compile(final JavaFileObject mapper) {
        PercolateCompiler.compile(TYPES, mapper)
    }

    private static String generated(final Compilation compilation) {
        compilation.generatedSourceFile('examples.MImpl').get().getCharContent(true).toString().replaceAll(/\n\s*/, '')
    }
}
