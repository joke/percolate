package io.github.joke.percolate.using

import io.github.joke.percolate.test.MapperRunner
import spock.lang.Specification
import spock.lang.Tag

/** The type of a value at run time selects no overload of {@code using}. Only declared branches use it. */
@Tag('integration')
class NamedArgumentsBranchSpec extends Specification {

    private static final List<String> TYPES = [
            'public class Pet {}',
            'public class Duck extends Pet {}',
            'public class Settings { public String toString() { return "s"; } }',
            'public class View { public String toString() { return "pet"; } }',
            'public class DuckView extends View { public String toString() { return "duck"; } }',
            'public class Holder { String out = "-"; public void setV(View v) { out = v.toString(); } ' +
                    'public String toString() { return out; } }',
    ]

    static String run(final String methods, final String type, final String arguments) {
        new MapperRunner().run(
                ["@Mapper public ${type} TheMapper { ${methods} }".toString()] + TYPES, 'convert', arguments)
    }

    def 'a named method with branches applies them: #cause'() {
        def toView = '@MapSubtype(source = Duck.class, target = DuckView.class) ' +
                '@Map(source = "pet", using = "other") public abstract View toView(Pet pet); public DuckView duck(Duck duck) { return new DuckView(); }'

        expect:
        run("@Map(target = \"v\", ${source}using = \"toView\") public abstract Holder convert(Pet pet); " +
                toView + ' public View other(Pet pet) { return new View(); } ' +
                '', 'abstract class', arguments) == expected

        where:
        cause                   | source            | arguments    | expected
        'by name, a duck'       | ''                | 'new Duck()' | 'duck'
        'with a source, a duck' | 'source = "pet", ' | 'new Duck()' | 'duck'
    }

    def 'a named method with branches and two parameters applies them: #cause'() {
        def methods = '@Map(using = "toView") public abstract View convert(Pet pet, Settings settings); ' +
                '@MapSubtype(source = Duck.class, target = DuckView.class) @Map(source = "pet", using = "other") ' +
                'public abstract View toView(Pet pet, Settings settings); ' +
                'public DuckView duck(Duck duck) { return new DuckView(); } ' +
                'public View other(Pet pet) { return new View(); }'

        expect:
        run(methods, 'abstract class', arguments) == expected

        where:
        cause       | arguments                   | expected
        'a duck'    | 'new Duck(), new Settings()' | 'duck'
        'other pet' | 'new Pet(), new Settings()'  | 'pet'
    }

    def 'the value selects no overload'() {
        expect:
        run('@Map(using = "label") public abstract String convert(Pet pet, Settings settings); ' +
                'public String label(Pet pet, Settings settings) { return "pet"; } ' +
                'public String label(Duck pet, Settings settings) { return "duck"; }',
                'abstract class', 'new Duck(), new Settings()') == 'pet'
    }
}
