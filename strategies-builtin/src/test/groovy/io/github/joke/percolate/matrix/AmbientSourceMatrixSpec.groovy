package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import spock.lang.Specification
import spock.lang.Tag

/**
 * A source path names a parameter. The key of {@code @Ambient} only connects it with the conversion methods.
 */
@Tag('integration')
class AmbientSourceMatrixSpec extends Specification {

    private static final List<String> TYPES = [
            'public class Context { public String getId() { return "c"; } }',
            'public class Named { private final String name; public Named(String name) { this.name = name; }' +
                    ' public String toString() { return name; } }',
            'public class Item { public String getName() { return "i"; } }',
            'public class Both { private final String text; public Both(String id, Named item) { text = id + item; }' +
                    ' public String toString() { return text; } }',
    ]

    def 'a source reads the parameter of an #ambient'() {
        def method = "@Map(target = \"id\", source = \"ctx.id\") @Map(target = \"item\", source = \"item\")" +
                " Both map(${ambient} Context ctx, Item item);"
        def conversion = "default Named named(Item i, ${ambient} Context ctx) { return new Named(i.getName() + ctx.getId()); }"

        expect:
        new MapperRunner().run(
                ["@Mapper public interface TheMapper { ${method} ${conversion} }", *TYPES],
                'map', 'new Context(), new Item()') == 'cic'

        where:
        ambient << ['@Ambient("tenant")', '@Ambient']
    }

    def 'the key is not the name of a source'() {
        def method = '@Map(target = "name", source = "tenant.id") Named map(@Ambient("tenant") Context ctx);'

        expect:
        new MapperRunner().run(["@Mapper public interface TheMapper { ${method} }", *TYPES], 'map', 'new Context()') ==
                MapperRunner.REFUSED
    }
}
