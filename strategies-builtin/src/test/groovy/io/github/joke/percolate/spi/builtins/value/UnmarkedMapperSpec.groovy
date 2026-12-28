package io.github.joke.percolate.spi.builtins.value

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * A mapper without null marking declares nothing about a type. The option {@code percolate.nullness.default} decides
 * what this means: non-null by default, or nullable for defensive code.
 */
@Tag('integration')
class UnmarkedMapperSpec extends Specification {

    private static final List<String> DEFENSIVE = ['-Apercolate.nullness.default=nullable']

    private static final JavaFileObject TYPES = PercolateCompiler.source(
            'examples.Types',
            'package examples;',
            'import java.util.List;',
            'import org.jspecify.annotations.NullMarked;',
            'import org.jspecify.annotations.Nullable;',
            'public final class Types {',
            '    public static final class A {}',
            '    public static final class B {}',
            '    public static final class Named { public String getName() { return ""; } }',
            '    public static final class MaybeNamed { @Nullable public String getName() { return null; } }',
            '    public static final class Counted { public Integer getName() { return 1; } }',
            '    public static final class Target { public Target(String name) {} }',
            '    public static final class IntTarget { public IntTarget(int name) {} }',
            '    @NullMarked public static final class MarkedTarget { public MarkedTarget(String name) {} }',
            '    public static final class Source {',
            '        public String getName() { return ""; }',
            '        public List<A> getItems() { return null; }',
            '        public List<List<A>> getGroups() { return null; }',
            '    }',
            '    public static final class View {',
            '        public View(String name, List<B> items, List<List<B>> groups) {}',
            '    }',
            '}')

    private static final String NAME = '@Map(target = "name", source = "source.name")'

    private static final String CONV = 'default Types.B conv(Types.A a) { return new Types.B(); }'

    def 'a mapper without annotations handles no null by default'() {
        when:
        Compilation compilation = compile([], NAME, 'Types.Target map(Types.Named source);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        mapMethod(compilation) == '''\
            public Types.Target map(Types.Named source) {
              return new Types.Target(source.getName());
            }'''.stripIndent()
    }

    def 'a mapper without annotations is defensive with the default nullable'() {
        when:
        Compilation compilation = compile(DEFENSIVE, NAME, 'Types.Target map(Types.Named source);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        mapMethod(compilation) == '''\
            public Types.Target map(Types.Named source) {
              return Optional.ofNullable(source).map(named -> new Types.Target(named.getName())).orElse(null);
            }'''.stripIndent()
    }

    def 'an absent value for an unmarked target is an error by default: #source'() {
        when:
        Compilation compilation = compile([], *members)

        then:
        0 * _

        expect:
        errorFor(compilation, error)

        where:
        source                  | members                                                 | error
        'a nullable source'     | [NAME, 'Types.Target map(Types.MaybeNamed source);']    | 'can be null, but'
        'an empty Optional'     | ['String map(Optional<String> source);']                | 'can be empty, but'
        'a list of Optionals'   | ['List<String> map(List<Optional<String>> source);']    | 'can be empty, but'
        'a nullable conversion' |
                ['default Types.@Nullable B conv(Types.A a) { return null; }', 'List<Types.B> map(List<Types.A> source);'] |
                'its result can be null and the target is not @Nullable'
    }

    def 'with the default nullable, null gets to an unmarked target for #source'() {
        when:
        Compilation compilation = compile(DEFENSIVE, *members)

        then:
        0 * _

        expect:
        compilation.errors().empty
        mapMethod(compilation) == expected.stripIndent()

        where:
        source                   | members                                                   | expected
        'a nullable source'      | [NAME, 'Types.Target map(Types.MaybeNamed source);']      | '''\
            public Types.Target map(Types.MaybeNamed source) {
              return Optional.ofNullable(source).map(maybeNamed -> new Types.Target(maybeNamed.getName()))
                  .orElse(null);
            }'''
        'an empty Optional'      | ['String map(Optional<String> source);']                  | '''\
            public String map(Optional<String> source) {
              return Optional.ofNullable(source).map(optional -> optional.orElse(null)).orElse(null);
            }'''
        'a list of Optionals'    | ['List<String> map(List<Optional<String>> source);']      | '''\
            public List<String> map(List<Optional<String>> source) {
              return Optional.ofNullable(source).map(list -> list.stream()
                  .map(optional -> Optional.ofNullable(optional).map(optional_ -> optional_.orElse(null))
                  .orElse(null)).<List<String>>collect(ArrayList::new, List::add, List::addAll)).orElse(null);
            }'''
        'a nullable conversion'  |
                ['default Types.@Nullable B conv(Types.A a) { return null; }', 'List<Types.B> map(List<Types.A> source);'] | '''\
            public List<Types.B> map(List<Types.A> source) {
              return Optional.ofNullable(source).map(list -> list.stream().map(a -> this.conv(a))
                  .<List<Types.B>>collect(ArrayList::new, List::add, List::addAll)).orElse(null);
            }'''
    }

    def 'a conversion of a list is #code with the options #options'() {
        when:
        Compilation compilation = compile(options, CONV, 'List<Types.B> map(List<Types.A> source);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        mapMethod(compilation) == expected.stripIndent()

        where:
        code        | options   | expected
        'direct'    | []        | '''\
            public List<Types.B> map(List<Types.A> source) {
              return source.stream().map(a -> this.conv(a))
                  .<List<Types.B>>collect(ArrayList::new, List::add, List::addAll);
            }'''
        'defensive' | DEFENSIVE | '''\
            public List<Types.B> map(List<Types.A> source) {
              return Optional.ofNullable(source).map(list -> list.stream().map(a -> this.conv(a))
                  .<List<Types.B>>collect(ArrayList::new, List::add, List::addAll)).orElse(null);
            }'''
    }

    def '#source feeds #target by default'() {
        when:
        Compilation compilation = compile([], NAME, "${target} map(${source} source);")

        then:
        0 * _

        expect:
        compilation.errors().empty
        mapMethod(compilation) == "public ${target} map(${source} source) {\n  return new ${target}(${value});\n}"

        where:
        source          | target               | value
        'Types.Named'   | 'Types.MarkedTarget' | 'source.getName()'
        'Types.Counted' | 'Types.IntTarget'    | 'source.getName().intValue()'
    }

    def 'with the default nullable, #source does not feed #target'() {
        when:
        Compilation compilation = compile(DEFENSIVE, NAME, "${target} map(${source} source);")

        then:
        0 * _

        expect:
        errorFor(compilation, 'can be null, but')

        where:
        source          | target
        'Types.Named'   | 'Types.MarkedTarget'
        'Types.Counted' | 'Types.IntTarget'
    }

    def 'a target that cannot hold null is an error'() {
        when:
        Compilation compilation = compile([], 'int map(@Nullable Integer source);')

        then:
        0 * _

        expect:
        errorFor(compilation, 'can be null, but')
    }

    def 'a @NullUnmarked class in a @NullMarked package uses the default, with the options #options'() {
        def pkg = PercolateCompiler.source(
                'examples.marked.package-info', '@org.jspecify.annotations.NullMarked', 'package examples.marked;')
        def mapper = PercolateCompiler.source(
                'examples.marked.M',
                'package examples.marked;',
                '@io.github.joke.percolate.Mapper',
                '@org.jspecify.annotations.NullUnmarked',
                'public interface M {',
                '    String map(java.util.Optional<String> source);',
                '}')

        when:
        Compilation compilation = PercolateCompiler.compileWith(options, pkg, mapper)

        then:
        0 * _

        expect:
        compilation.errors().empty == compiles

        where:
        options   | compiles
        []        | false
        DEFENSIVE | true
    }

    def 'a mapper without annotations generates direct code'() {
        when:
        Compilation compilation = compile(
                [],
                CONV,
                '@Map(target = "name", source = "source.name")',
                '@Map(target = "items", source = "source.items")',
                '@Map(target = "groups", source = "source.groups")',
                'Types.View map(Types.Source source);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        mapMethod(compilation) == '''\
            public Types.View map(Types.Source source) {
              String name = source.getName();
              List<Types.B> items = source.getItems().stream().map(a -> this.conv(a))
                  .<List<Types.B>>collect(ArrayList::new, List::add, List::addAll);
              List<List<Types.B>> groups = source.getGroups().stream().map(list -> list.stream()
                  .map(a_ -> this.conv(a_)).<List<Types.B>>collect(ArrayList::new, List::add, List::addAll))
                  .<List<List<Types.B>>>collect(ArrayList::new, List::add, List::addAll);
              return new Types.View(name, items, groups);
            }'''.stripIndent()
    }

    private static Compilation compile(final List<String> options, final String... members) {
        PercolateCompiler.compileWith(options, TYPES, PercolateCompiler.source(
                'examples.M',
                'package examples;',
                'import io.github.joke.percolate.Map;',
                'import java.util.List;',
                'import java.util.Optional;',
                'import org.jspecify.annotations.Nullable;',
                '@io.github.joke.percolate.Mapper',
                'public interface M {',
                *members,
                '}'))
    }

    private static boolean errorFor(final Compilation compilation, final String text) {
        compilation.errors().collect { summary(it.getMessage(null)) }.any { it.contains(text) }
    }

    // The generated map method without its annotation and without the indentation of the class.
    private static String mapMethod(final Compilation compilation) {
        def lines = compilation.generatedSourceFile('examples.MImpl').get().getCharContent(true).toString()
                .readLines()
        def start = lines.findIndexOf { it.startsWith('  public ') && it.contains(' map(') }
        def end = lines.findIndexOf(start) { it == '  }' }
        lines[start..end]*.substring(2).join('\n')
    }
}
