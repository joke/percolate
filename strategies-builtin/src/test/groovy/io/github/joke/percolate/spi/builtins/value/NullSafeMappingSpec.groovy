package io.github.joke.percolate.spi.builtins.value

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag
import spock.lang.Timeout

import javax.tools.JavaFileObject

/**
 * A {@code null} passes through a conversion to a {@code @Nullable} target: the conversion is skipped, and the target
 * gets {@code null}.
 */
@Tag('integration')
class NullSafeMappingSpec extends Specification {

    private static final JavaFileObject TYPES = PercolateCompiler.source(
            'examples.Types',
            'package examples;',
            'import java.time.LocalDate;',
            'import java.util.List;',
            'import java.util.Optional;',
            'import java.util.UUID;',
            'import org.jspecify.annotations.NullMarked;',
            'import org.jspecify.annotations.Nullable;',
            '@NullMarked',
            'public final class Types {',
            '    public interface Source { @Nullable UUID getId(); }',
            '    public interface ListSource { @Nullable List<UUID> getIds(); }',
            '    public interface DateSource { @Nullable LocalDate getDate(); }',
            '    public static final class User { public UUID getId() { return new UUID(0, 0); } }',
            '    public static final class View { public View(String id) {} }',
            '    public interface OptionalSource { Optional<UUID> getId(); }',
            '    public interface Node { @Nullable Node getNext(); }',
            '    public static final class NodeView { public NodeView(@Nullable NodeView next) {} }',
            '    public static final class Text { public Text(String text) {} }',
            '    public static final class Target { public Target(@Nullable String value) {} }',
            '    public static final class ListTarget { public ListTarget(@Nullable List<String> value) {} }',
            '    public static final class OptionalTarget { public OptionalTarget(Optional<String> value) {} }',
            '}')

    private static final String CONV = 'default String conv(UUID id) { return id.toString(); }'

    def 'a conversion method is skipped for a null source'() {
        when:
        Compilation compilation = compile(
                CONV,
                '@Map(target = "value", source = "source.id")',
                'Target map(Source source);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains(
                'new Types.Target(Optional.ofNullable(source.getId()).map(uUID -> this.conv(uUID)).orElse(null))')
        !generated(compilation).contains('requireNonNull')
    }

    def 'a nullable list stays null'() {
        when:
        Compilation compilation = compile(
                CONV,
                '@Map(target = "value", source = "source.ids")',
                'ListTarget map(ListSource source);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('Optional.ofNullable(source.getIds()).map(')
        generated(compilation).contains('.orElse(null)')
        !generated(compilation).contains('requireNonNull')
    }

    def 'a null source gives an empty Optional target'() {
        when:
        Compilation compilation = compile(
                CONV,
                '@Map(target = "value", source = "source.id")',
                'OptionalTarget map(Source source);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains(
                'Optional.ofNullable(Optional.ofNullable(source.getId()).map(uUID -> this.conv(uUID)).orElse(null))')
        !generated(compilation).contains('requireNonNull')
    }

    def 'the format of the binding applies to the value that is not null'() {
        when:
        Compilation compilation = compile(
                '@Map(target = "value", source = "source.date", format = "dd.MM.yyyy")',
                'Target map(DateSource source);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('Optional.ofNullable(source.getDate()).map(localDate -> localDate.format(')
        !generated(compilation).contains('requireNonNull')
    }

    def 'a nullable method assembles the declared children only for a source that is not null'() {
        when:
        Compilation compilation = compile(
                CONV,
                '@Map(target = "id", source = "u.id")',
                '@Nullable View view(@Nullable User u);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('return Optional.ofNullable(u).map(')
        generated(compilation).contains('new Types.View(this.conv(')
        generated(compilation).contains('.getId())')
        !generated(compilation).contains('requireNonNull')
    }

    def 'a nullable bean method with #what returns null for null'() {
        when:
        Compilation compilation = compile(*members)

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains(body)

        where:
        what              | members                                                      | body
        'only a constant' | ['@Map(target = "text", constant = "x")',
                             '@Nullable Text text(@Nullable User u);']                    | 'return Optional.ofNullable(u).map('
        'a named source'  | ['@Map(target = "", source = "u")',
                             '@Nullable String text(@Nullable UUID u);',
                             CONV]                                                       | 'return Optional.ofNullable(u).map(uUID -> this.conv(uUID)).orElse(null);'
    }

    def 'two mapped parameters give an object, because the return value has no one source'() {
        when:
        Compilation compilation = compile(
                '@Map(target = "value", source = "a.id")',
                '@Nullable Target map(@Nullable Source a, @Nullable User b);',
                'default @Nullable String conv(@Nullable UUID id) { return null; }',
                'default @Nullable UUID id(@Nullable Source source) { return null; }')

        then:
        0 * _

        expect:
        !generatedOrErrors(compilation).contains('return Optional.ofNullable(')
    }

    def 'an Optional source with a conversion to #target'() {
        when:
        Compilation compilation = compile(CONV, method)

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains(body)

        where:
        target                | method                                        | body
        'a nullable target'   | '@Nullable String s(Optional<UUID> u);'       | 'return u.map(uUID -> this.conv(uUID)).orElse(null);'
        'an unchanged value'  | '@Nullable UUID s(Optional<UUID> u);'         | 'return u.orElse(null);'
        'an Optional'         | 'Optional<String> s(Optional<UUID> u);'       | 'return u.map(uUID -> this.conv(uUID));'
        'a nullable Optional' | '@Nullable String s(@Nullable Optional<UUID> u);' | 'return Optional.ofNullable(u).map(optional -> optional.map(uUID -> this.conv(uUID)).orElse(null)).orElse(null);'
    }

    def 'a conversion with a nullable result stays in the mapping'() {
        when:
        Compilation compilation = compile(
                'default @Nullable String conv(UUID id) { return null; }',
                '@Map(target = "value", source = "source.id")',
                'Target map(Source source);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains(
                'new Types.Target(Optional.ofNullable(source.getId()).map(uUID -> this.conv(uUID)).orElse(null))')
    }

    def 'an @Ambient parameter does not count and stays visible in the mapping'() {
        when:
        Compilation compilation = compile(
                'default String conv(UUID id, @Ambient java.util.Locale locale) { return id.toString(); }',
                '@Nullable String text(@Nullable UUID id, @Ambient java.util.Locale locale);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains(
                'return Optional.ofNullable(id).map(uUID -> this.conv(uUID, locale)).orElse(null);')
    }

    def 'a method that accepts null is called directly'() {
        when:
        Compilation compilation = compile(
                CONV,
                'default @Nullable String convNullable(@Nullable UUID id) { return null; }',
                '@Map(target = "value", source = "source.id")',
                'Target map(Source source);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('new Types.Target(this.convNullable(source.getId()))')
    }

    def 'a nullable enum method returns null and switches otherwise, in the #style style'() {
        def lines = [
                'package examples;',
                'import org.jspecify.annotations.Nullable;',
                '@org.jspecify.annotations.NullMarked',
                '@io.github.joke.percolate.Mapper',
                'public interface M {',
                '    enum From { A, B }',
                '    enum To { A, B }',
                '    @Nullable To map(@Nullable From e);',
                '}']

        when:
        Compilation compilation = PercolateCompiler.compileWith(
                ["-Apercolate.switch.style=${style}".toString()],
                PercolateCompiler.source('examples.M', lines as String[]))

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('return Optional.ofNullable(e).map(from -> {')
        generated(compilation).contains(body)
        generated(compilation).contains('}).orElse(null);')

        where:
        style     | body
        'classic' | 'switch (from) {'
        'arrow'   | 'return switch (from) {'
    }

    def 'a getter is called one time'() {
        when:
        Compilation compilation = compile(
                CONV,
                '@Map(target = "value", source = "source.id")',
                'Target map(Source source);')

        then:
        0 * _

        expect:
        generated(compilation).count('source.getId()') == 1
    }

    @Timeout(60)
    def 'the expansion ends when no conversion exists for #what'() {
        when:
        Compilation compilation = compile(*members)

        then:
        0 * _

        expect:
        !compilation.errors().empty

        where:
        what                   | members
        'a binding'            | ['@Map(target = "value", source = "source.id")', 'Target map(Source source);']
        'a return value'       | ['@Nullable Target map(@Nullable UUID id);']
        'a list'               | ['@Nullable List<Target> map(@Nullable List<UUID> ids);']
        'an Optional'          | ['@Nullable Target map(@Nullable Optional<Optional<UUID>> id);']
        'a bean without value' | ['@Map(target = "value", source = "u.id")', '@Nullable Target map(@Nullable User u);']
    }

    def 'a recursive structure calls the method for the nested part and not for the whole source'() {
        when:
        Compilation compilation = compile(
                '@Map(target = "next", source = "n.next")',
                '@Nullable NodeView view(@Nullable Node n);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('Optional.ofNullable(n).map(node -> new Types.NodeView(this.view(node.getNext())))')
    }

    private static Compilation compile(final String... members) {
        def lines = [
                'package examples;',
                'import examples.Types.*;',
                'import io.github.joke.percolate.Ambient;',
                'import io.github.joke.percolate.Map;',
                'import java.util.List;',
                'import java.util.Optional;',
                'import java.util.UUID;',
                'import org.jspecify.annotations.Nullable;',
                '@org.jspecify.annotations.NullMarked',
                '@io.github.joke.percolate.Mapper',
                'public interface M {',
                *members,
                '}']
        PercolateCompiler.compile(TYPES, PercolateCompiler.source('examples.M', lines as String[]))
    }

    private static String generatedOrErrors(final Compilation compilation) {
        compilation.errors() ? compilation.errors().join(' ') : generated(compilation)
    }

    private static String generated(final Compilation compilation) {
        compilation.generatedSourceFile('examples.MImpl').get().getCharContent(true).toString().replaceAll(/\n\s*/, '')
    }
}
