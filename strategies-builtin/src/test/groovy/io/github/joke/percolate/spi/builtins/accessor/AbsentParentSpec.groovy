package io.github.joke.percolate.spi.builtins.accessor

import io.github.joke.percolate.test.MapperRunner
import spock.lang.Specification
import spock.lang.Tag

/** A segment is read only from a parent that is present: not from null, and not from an empty presence type. */
@Tag('integration')
class AbsentParentSpec extends Specification {

    private static final List<String> TYPES = [
            '''public class In { public String getName() { return "n"; } public int getCount() { return 7; }
                public Optional<String> getNote() { return Optional.of("x"); }
                public Optional<String> getNone() { return Optional.empty(); } }''',
            '''public class Node { final @Nullable Node next; public Node(@Nullable Node next) { this.next = next; }
                public @Nullable Node getNext() { return next; } public String getName() { return "node"; } }''',
            '''public class Out { final Object value; public Out(@Nullable Object value) { this.value = value; }
                public String toString() { return String.valueOf(value); } }''',
            '''public class Text { final @Nullable String value; public Text(@Nullable String value) { this.value = value; }
                public String toString() { return String.valueOf(value); } }''',
            '''public class Count { final @Nullable Integer value; public Count(@Nullable Integer value) { this.value = value; }
                public String toString() { return String.valueOf(value); } }''',
            '''public class Note { final @Nullable Optional<String> value;
                public Note(@Nullable Optional<String> value) { this.value = value; }
                public String toString() { return value == null ? "null" : value.toString(); } }''',
            '''public class Two { final @Nullable String name; final @Nullable String other;
                public Two(@Nullable String name, @Nullable String other) { this.name = name; this.other = other; }
                public String toString() { return name + " " + other; } }''',
    ]

    def 'the segment #segment of #parent gives #outcome for #argument'() {
        expect:
        run("@Map(target = \"value\", source = \"in.${segment}\") ${target} map(${parent} in);", argument) == outcome

        where:
        parent                   | segment | target  | argument                 | outcome
        '@Nullable In'           | 'name'  | 'Text'  | '(Object) null'          | 'null'
        '@Nullable In'           | 'name'  | 'Text'  | 'new In()'               | 'n'
        'Optional<In>'           | 'name'  | 'Text'  | 'Optional.empty()'       | 'null'
        'Optional<In>'           | 'name'  | 'Text'  | 'Optional.of(new In())'  | 'n'
        '@Nullable Optional<In>' | 'name'  | 'Text'  | '(Object) null'          | 'null'
        '@Nullable Optional<In>' | 'name'  | 'Text'  | 'Optional.empty()'       | 'null'
        '@Nullable Optional<In>' | 'name'  | 'Text'  | 'Optional.of(new In())'  | 'n'
        '@Nullable In'           | 'count' | 'Count' | '(Object) null'          | 'null'
        'Optional<In>'           | 'count' | 'Count' | 'Optional.empty()'       | 'null'
        '@Nullable Optional<In>' | 'count' | 'Count' | 'Optional.of(new In())'  | '7'
        '@Nullable In'           | 'note'  | 'Note'  | '(Object) null'          | 'null'
        '@Nullable In'           | 'note'  | 'Note'  | 'new In()'               | 'Optional[x]'
        '@Nullable In'           | 'none'  | 'Note'  | 'new In()'               | 'Optional.empty'
        'Optional<In>'           | 'note'  | 'Note'  | 'Optional.empty()'       | 'null'
        '@Nullable Optional<In>' | 'none'  | 'Note'  | 'Optional.of(new In())'  | 'Optional.empty'
    }

    def 'a recursive getter gives #outcome for #argument'() {
        expect:
        run('@Map(target = "value", source = "node.next.next.name") Text map(@Nullable Node node);', argument) == outcome

        where:
        argument                             | outcome
        '(Object) null'                      | 'null'
        'new Node(null)'                     | 'null'
        'new Node(new Node(null))'           | 'null'
        'new Node(new Node(new Node(null)))' | 'node'
    }

    def 'two targets that read one path give #outcome for #argument'() {
        expect:
        run('@Map(target = "name", source = "in.name") @Map(target = "other", source = "in.name") ' +
                'Two map(@Nullable Optional<In> in);', argument) == outcome

        where:
        argument                | outcome
        '(Object) null'         | 'null null'
        'Optional.of(new In())' | 'n n'
    }

    def 'a parameter with the name present gives #outcome for #argument'() {
        expect:
        run('@Map(target = "value", source = "present.name") Text map(@Nullable Optional<In> present);', argument) ==
                outcome

        where:
        argument                | outcome
        '(Object) null'         | 'null'
        'Optional.empty()'      | 'null'
        'Optional.of(new In())' | 'n'
    }

    private static String run(final String method, final String argument) {
        new MapperRunner().run(["@Mapper public interface TheMapper { ${method} }".toString()] + TYPES, 'map', argument)
    }
}
