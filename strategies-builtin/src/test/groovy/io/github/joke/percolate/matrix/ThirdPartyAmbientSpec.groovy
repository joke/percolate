package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * A reader of a third party declares ambient values with an annotation of its own: at the mapper method, and at each
 * method that percolate calls.
 */
@Tag('integration')
class ThirdPartyAmbientSpec extends Specification {

    private static final String FROM = '@io.github.joke.percolate.thirdparty.FromContext("tenant")'

    private static final List<String> TYPES = [
            'public class Context { public String getId() { return "c"; } }',
            'public class Named { private final String name; public Named(String name) { this.name = name; }' +
                    ' public String toString() { return name; } }',
            'public class Item { public String getName() { return "i"; } }',
            'public class Box { private final Named item; public Box(Named item) { this.item = item; }' +
                    ' public String toString() { return item.toString(); } }',
    ]

    def 'the value arrives at a method of the mapper'() {
        def conversion = "default Named named(Item i, ${FROM} Context other) " +
                '{ return new Named(i.getName() + other.getId()); }'

        expect:
        new MapperRunner().run(
                ["@Mapper public interface TheMapper { @Map(target = \"item\", source = \"item\") " +
                         "Box map(${FROM} Context ctx, Item item); ${conversion} }", *TYPES],
                'map', 'new Context(), new Item()') == 'ic'
    }

    def 'the value arrives at a method of a used type'() {
        def helper = "public class Helper { public Named named(Item i, ${FROM} Context other) " +
                '{ return new Named(i.getName() + other.getId()); } }'

        expect:
        new MapperRunner().run(
                ["@Mapper(uses = Helper.class) public interface TheMapper { @Map(target = \"item\", source = \"item\") " +
                         "Box map(${FROM} Context ctx, Item item); }", helper, *TYPES],
                'map', 'new Context(), new Item()') == 'ic'
    }

    def 'two inherited declarations with a different ambient parameter are an error'() {
        def compilation = PercolateCompiler.compile(
                PercolateCompiler.source('m.First', 'package m;', 'public interface First {',
                        "    String map(String name, ${FROM} String tenant);", '}'),
                PercolateCompiler.source('m.Second', 'package m;', 'public interface Second {',
                        '    String map(String name, String tenant);', '}'),
                PercolateCompiler.source('m.M', 'package m;', '@io.github.joke.percolate.Mapper',
                        'public interface M extends First, Second {}'))

        expect:
        compilation.errors()*.getMessage(Locale.ROOT).any { it.contains('with different mapping declarations') }
    }
}
