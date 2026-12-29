package io.github.joke.percolate.spi.builtins.accessor

import io.github.joke.percolate.test.MapperRunner
import spock.lang.Specification
import spock.lang.Tag

/**
 * A path through the type of a third-party accessor works at each depth, also after a nullable step, although the
 * accessor has no code for an absent object.
 */
@Tag('integration')
class ThirdPartyAccessorSpec extends Specification {

    private static final List<String> TYPES = [
            '''public class Keyed { private final @Nullable Keyed next; private final String name;
                public Keyed(@Nullable Keyed next, String name) { this.next = next; this.name = name; }
                public @Nullable Keyed get(String key) { return next; } public String getName() { return name; } }''',
            '''public class Text { final @Nullable String value; public Text(@Nullable String value) { this.value = value; }
                public String toString() { return String.valueOf(value); } }''',
    ]

    def 'the path x.x.name of a nullable object gives #outcome for #argument'() {
        def mapper = '@Mapper public interface TheMapper { ' +
                '@Map(target = "value", source = "keyed.x.x.name") Text map(@Nullable Keyed keyed); }'

        expect:
        new MapperRunner().run([mapper, *TYPES], 'map', argument) == outcome

        where:
        argument                                                  | outcome
        '(Object) null'                                           | 'null'
        'new Keyed(null, "a")'                                    | 'null'
        'new Keyed(new Keyed(null, "b"), "a")'                    | 'null'
        'new Keyed(new Keyed(new Keyed(null, "c"), "b"), "a")'    | 'c'
    }
}
