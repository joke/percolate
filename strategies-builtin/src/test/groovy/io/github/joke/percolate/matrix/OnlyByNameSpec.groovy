package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * A method with {@code @OnlyByName} is never selected because of its types, and {@code using} calls it.
 */
@Tag('integration')
class OnlyByNameSpec extends Specification {

    private static final String HIDDEN = '@io.github.joke.percolate.OnlyByName'

    private static final List<String> TYPES = [
            'public class Src { public String getName() { return "a"; } }',
            'public class Dst { private final String name; private final String other;' +
                    ' public Dst(String name, String other) { this.name = name; this.other = other; }' +
                    ' public String toString() { return name + other; } }',
    ]

    private static final String MAPPINGS = '@Map(target = "name", source = "src.name") ' +
            '@Map(target = "other", source = "src.name", using = "shout") Dst map(Src src);'

    def 'a method with a body is called only by its name'() {
        def shout = "${HIDDEN} default String shout(String s) { return s + \"!\"; }"

        expect:
        new MapperRunner().run(
                ["@Mapper public interface TheMapper { ${MAPPINGS} ${shout} }", *TYPES], 'map', 'new Src()') == 'aa!'
    }

    def 'a method of a used type is called only by its name'() {
        def helper = "public class Helper { ${HIDDEN} public String shout(String s) { return s + \"!\"; } }"

        expect:
        new MapperRunner().run(
                ["@Mapper(uses = Helper.class) public interface TheMapper { ${MAPPINGS} }", helper, *TYPES],
                'map', 'new Src()') == 'aa!'
    }

    def 'an abstract method is generated, and called only by its name'() {
        def members = '@Map(target = "name", source = "src.name") @Map(target = "other", source = "src.name") ' +
                'Dst map(Src src); ' +
                "${HIDDEN} @Map(target = \"name\", source = \"src.name\") @Map(target = \"other\", constant = \"x\") " +
                'Dst special(Src src); ' +
                'java.util.List<Dst> all(java.util.List<Src> sources);'

        expect:
        new MapperRunner().run(
                ["@Mapper public interface TheMapper { ${members} }", *TYPES],
                'all', 'java.util.List.of(new Src())') == '[aa]'
    }

    def 'a hidden method excludes no conversion'() {
        expect:
        errors("long map(int a); ${HIDDEN} default @Nullable Long find(Object key) { return null; }").empty
    }

    def 'an annotation of a third party hides a method in the same way'() {
        expect:
        errors('long map(int a); @io.github.joke.percolate.thirdparty.Unlisted ' +
                'default @Nullable Long find(Object key) { return null; }').empty
    }

    def 'a method for the pair that excluded a conversion is named with the annotation'() {
        def found = errors('long map(int a); default @Nullable Long find(Object key) { return null; }')

        expect:
        found.any { it.contains('can be null') && it.contains("put @OnlyByName on 'find(") }
    }

    def 'a method that excluded no conversion does not name the annotation'() {
        def found = errors('Money map(Other o); default @Nullable Money find(Other o) { return null; }')

        expect:
        !found.empty
        found.every { !it.contains('@OnlyByName') }
    }

    def 'a hidden method is no part of an ambiguity'() {
        expect:
        errors('Money map(Other o); default Money one(Other o) { return new Money(); } ' +
                "${HIDDEN} default Money two(Other o) { return new Money(); }").empty
    }

    def 'a reverse takes the declarations of a hidden method'() {
        expect:
        errors("${HIDDEN} @io.github.joke.percolate.Map(target = \"name\", source = \"t.title\") Named map(Titled t); " +
                '@io.github.joke.percolate.Reverse Titled back(Named n);').empty
    }

    def 'two inherited declarations with and without the annotation are an error'() {
        def compilation = PercolateCompiler.compile(
                PercolateCompiler.source('m.First', 'package m;', 'public interface First {',
                        "    ${HIDDEN} String map(String name);", '}'),
                PercolateCompiler.source('m.Second', 'package m;', 'public interface Second {',
                        '    String map(String name);', '}'),
                PercolateCompiler.source('m.M', 'package m;', '@io.github.joke.percolate.Mapper',
                        'public interface M extends First, Second {}'))

        expect:
        compilation.errors()*.getMessage(Locale.ROOT).any { it.contains('with different mapping declarations') }
    }

    def 'a using calls a hidden method'() {
        expect:
        errors("${HIDDEN} default String shout(String s) { return s + \"!\"; } " +
                '@io.github.joke.percolate.Map(target = "name", source = "n.name", using = "shout") Named map(Named n);')
                .join('\n') == ''
    }

    private static List<String> errors(final String members) {
        PercolateCompiler.compile(
                PercolateCompiler.source('m.package-info', '@org.jspecify.annotations.NullMarked', 'package m;'),
                PercolateCompiler.source('m.Other', 'package m;', 'public class Other {}'),
                PercolateCompiler.source('m.Money', 'package m;', 'public class Money {}'),
                PercolateCompiler.source('m.Named', 'package m;',
                        'public class Named { private final String name;',
                        ' public Named(String name) { this.name = name; }',
                        ' public String getName() { return name; } }'),
                PercolateCompiler.source('m.Titled', 'package m;',
                        'public class Titled { private final String title;',
                        ' public Titled(String title) { this.title = title; }',
                        ' public String getTitle() { return title; } }'),
                PercolateCompiler.source('m.M', 'package m;', 'import org.jspecify.annotations.Nullable;',
                        '@io.github.joke.percolate.Mapper', "public interface M { ${members} }"))
                .errors()*.getMessage(Locale.ROOT)
    }
}
