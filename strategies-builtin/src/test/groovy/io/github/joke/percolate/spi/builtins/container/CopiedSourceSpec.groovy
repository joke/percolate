package io.github.joke.percolate.spi.builtins.container

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

/** A source container never becomes a target: percolate copies it, and passes on each other value. */
@Tag('integration')
class CopiedSourceSpec extends Specification {

    private static final JavaFileObject TYPES = PercolateCompiler.source(
            'examples.Types',
            'package examples;',
            'import java.util.List;',
            'import java.util.Map;',
            'import java.util.Set;',
            'import org.jspecify.annotations.NullMarked;',
            'import org.jspecify.annotations.Nullable;',
            '@NullMarked',
            'public final class Types {',
            '    public static final class Person {',
            '        public List<String> getNames() { return List.of(); }',
            '    }',
            '    public static final class Constructed { public Constructed(List<String> names) {} }',
            '    public static final class Bean { public void setNames(List<String> names) {} }',
            '    public static final class Built {',
            '        public static Builder builder() { return new Builder(); }',
            '        public static final class Builder {',
            '            public Builder names(List<String> names) { return this; }',
            '            public Built build() { return new Built(); }',
            '        }',
            '    }',
            '    public static final class Group { public Group(@Nullable Map<String, Integer> sizes) {} }',
            '    public static final class GroupForm {',
            '        public @Nullable Map<String, Integer> getSizes() { return null; }',
            '    }',
            '}')

    private static final String NAMES = '@Map(target = "names", source = "p.names")'

    def 'a source of the type #type is copied: #code'() {
        when:
        def compilation = compile("${type} map(${type} s);")

        then:
        0 * _

        expect:
        compilation.errors().empty
        compilation.warnings().empty
        generated(compilation).contains("return ${code};")

        where:
        type                             | code
        'List<String>'                   | 'new ArrayList<>(s)'
        'Set<String>'                    | 'new LinkedHashSet<>(s)'
        'Collection<String>'             | 'new ArrayList<>(s)'
        'java.util.Map<String, Integer>' | 'new LinkedHashMap<>(s)'
        'String[]'                       | 's.clone()'
        'int[]'                          | 's.clone()'
        'List<? extends Number>'         | 'new ArrayList<>(s)'
        'List<List<String>>'             | 'new ArrayList<>(s)'
        '@Nullable List<String>'         | 'Optional.ofNullable(s).map(list -> new ArrayList<>(list)).orElse(null)'
    }

    def 'a list in a bean is copied for a #kind'() {
        when:
        def compilation = compile(NAMES, "${target} map(Person p);")

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('new ArrayList<>(p.getNames())')

        where:
        kind          | target
        'constructor' | 'Constructed'
        'builder'     | 'Built'
        'setter'      | 'Bean'
    }

    def 'a value that cannot change is passed on: #type'() {
        when:
        def compilation = compile("${type} map(${type} s);")

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('return s;')

        where:
        type << ['Optional<String>', 'Stream<String>', 'Optional<List<String>>']
    }

    def 'the argument of a method is the source itself'() {
        when:
        def compilation = compile('default Integer size(List<String> s) { return s.size(); }', 'Integer map(List<String> s);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('return this.size(s);')
    }

    def 'the result of a method is used directly'() {
        when:
        def compilation = compile(
                'default List<String> names(Person p) { return p.getNames(); }',
                'List<String> map(Person p);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('return this.names(p);')
    }

    def 'a method for equal types does not replace the copy'() {
        when:
        def compilation = compile(
                'default List<String> keep(List<String> s) { return s; }', NAMES, 'Constructed map(Person p);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('new Types.Constructed(new ArrayList<>(p.getNames()))')
    }

    def 'a copy in a nested position compiles: #source to #target'() {
        when:
        def compilation = compile(*members, "${target} map(${source} s);")

        then:
        0 * _

        expect:
        compilation.errors().empty

        where:
        source                           | target                      | members
        'List<GroupForm>'                | 'List<Group>'               | ['@Map(target = "sizes", source = "f.sizes")', 'Group group(GroupForm f);']
        'List<List<@Nullable Set<String>>>' | 'Set<List<@Nullable Set<String>>>' | []
        'List<Person>'                   | 'List<Constructed>'         | [NAMES, 'Constructed one(Person p);']
        'List<Optional<@Nullable Set<String>>>' | 'List<@Nullable Set<String>>' | []
        'List<Optional<List<String>>>'   | 'Set<@Nullable List<String>>' | []
    }

    def 'an element mapping into an array compiles without a warning: #source to #target'() {
        when:
        def compilation = compile('default Integer conv(String s) { return 1; }', "${target} map(${source} s);")

        then:
        0 * _

        expect:
        compilation.errors().empty
        compilation.warnings().empty
        generated(compilation).contains("return ${code};")

        where:
        source         | target      | code
        'List<String>' | 'String[]'  | 's.stream().toArray(String[]::new)'
        'String[]'     | 'Integer[]' | 'Arrays.stream(s).map(string -> this.conv(string)).toArray(Integer[]::new)'
    }

    def 'an element mapping into an array of a generic type compiles'() {
        when:
        def compilation = compile('List<String>[] map(List<List<String>> s);')

        then:
        0 * _

        expect:
        compilation.errors().empty
        compilation.warnings().empty
        generated(compilation).contains(
                'return (List<String>[]) s.stream().map(list -> (List<String>) new ArrayList<>(list)).toArray(List<?>[]::new);')
    }

    private static Compilation compile(final String... members) {
        PercolateCompiler.compileWith(['-Xlint:unchecked,rawtypes'], TYPES, PercolateCompiler.source(
                'examples.M',
                'package examples;',
                'import examples.Types.*;',
                'import io.github.joke.percolate.Map;',
                'import java.util.Collection;',
                'import java.util.List;',
                'import java.util.Optional;',
                'import java.util.Set;',
                'import java.util.stream.Stream;',
                'import org.jspecify.annotations.Nullable;',
                '@org.jspecify.annotations.NullMarked',
                '@io.github.joke.percolate.Mapper',
                'public interface M {',
                *members,
                '}'))
    }

    private static String generated(final Compilation compilation) {
        compilation.generatedSourceFile('examples.MImpl').get().getCharContent(true).toString()
                .replaceAll(/\n\s*/, '')
    }
}
