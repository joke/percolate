package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.MapperRunner.REFUSED

/**
 * Declarations that compete with a simpler route. Each declaration must have an effect or be an error.
 */
@Tag('integration')
class DeclarationMatrixSpec extends Specification {

    private static final List<String> TYPES = [
            'public class Point { final int x; final int y; public Point(int x, int y) { this.x = x; this.y = y; } ' +
                    'public int getX() { return x; } public int getY() { return y; } public String toString() { return x + "," + y; } }',
            'public class Line { final Point start; public Line(Point start) { this.start = start; } ' +
                    'public Point getStart() { return start; } public int getX() { return 9; } public String toString() { return "" + start; } }',
            'public class Item { final String name; public Item(String name) { this.name = name; } ' +
                    'public String getName() { return name; } public String toString() { return name; } }',
            'public class Basket { public List<Item> getItems() { return List.of(new Item("apple")); } ' +
                    'public List<String> getLabels() { return List.of("fruit"); } }',
            'public class Names { final List<String> names; public Names(List<String> names) { this.names = names; } ' +
                    'public String toString() { return "" + names; } }',
            'public enum Kind { ONE }',
            'public enum Other { ONE }',
            'public class Moment { public java.time.OffsetDateTime getAt() { return java.time.OffsetDateTime.parse("1970-01-01T00:00Z"); } }',
            'public class Day { final java.time.LocalDate day; public Day(java.time.LocalDate day) { this.day = day; } ' +
                    'public String toString() { return "" + day; } }',
            'public class Address { public String getZip() { return "12"; } }',
            'public class Person { public java.util.Optional<Address> getAddress() { return java.util.Optional.of(new Address()); } ' +
                    'public java.util.Optional<Address> getNone() { return java.util.Optional.empty(); } }',
            'public class Label { String zip = "-"; public void setZip(@org.jspecify.annotations.Nullable String zip) { this.zip = "" + zip; } ' +
                    'public String toString() { return zip; } }',
            'public class Parcel { final String id; String note = "-"; public Parcel(String id) { this.id = id; } ' +
                    'public void setNote(String note) { this.note = note; } public String toString() { return id + "," + note; } }',
    ]

    def 'the declarations of #method with #argument give #expected'() {
        expect:
        new MapperRunner().run([mapper(method)] + TYPES, 'map', argument) == expected

        where:
        method                                                                                              | argument                  | expected
        '@Map(target = "x", source = "a.y") @Map(target = "y", source = "a.x") Point map(Point a);'          | 'new Point(1, 2)'         | '2,1'
        '@Map(target = "x", source = "a.x") @Map(target = "y", constant = "9") Point map(Point a);'          | 'new Point(1, 2)'         | '1,9'
        '@Map(target = "start", source = "a.start") @Map(target = "start.x", source = "a.x") Line map(Line a);' | 'new Line(new Point(1, 2))' | REFUSED
        '@Map(target = "names", source = "a.items.name") Names map(Basket a);'                              | 'new Basket()'            | REFUSED
        '@Map(target = "name", constant = "7") List<Item> map(List<Item> a);'                               | 'List.of(new Item("x"))'  | REFUSED
        '@Map(target = "name", constant = "7") List<Item> map(List<Point> a);'                              | 'List.of(new Point(1, 2))' | REFUSED
        '@MapEnum(source = "NOPE", target = "ONE") Other map(Kind a);'                                      | 'Kind.ONE'                | REFUSED
        '@MapEnum(source = "ONE", target = "NOPE") Other map(Kind a);'                                      | 'Kind.ONE'                | REFUSED
        '@MapEnum(source = "ONE", target = "ONE") @Map(target = "name", source = "a.name") Item map(Item a);' | 'new Item("x")' | REFUSED
        '@Map(target = "start", source = "a.start") Line map(Line a);'                                       | 'new Line(new Point(1, 2))' | '1,2'
        '@Map(target = "names", source = "a.labels") Names map(Basket a);'                                   | 'new Basket()'            | '[fruit]'
        '@Map(target = "name", constant = "7") Item map(Point a);'                                          | 'new Point(1, 2)'         | '7'
        '@MapEnum(source = "ONE", target = "ONE") Other map(Kind a);'                                       | 'Kind.ONE'                | 'ONE'

        '@Map(target = "day", source = "a.at", format = "dd.MM.yy") Day map(Moment a);'                      | 'new Moment()'            || REFUSED
        '@Map(target = "zip", source = "a.address.zip") Label map(Person a);'                                | 'new Person()'            | '12'
        '@Map(target = "zip", source = "a.none.zip") Label map(Person a);'                                   | 'new Person()'            | 'null'
        '@Map(target = "names", source = "a.items.name") Names map(Basket a);'                               | 'new Basket()'            || REFUSED
        '@Map(target = "name", source = "a.name") List<Item> map(Item a);'                                   | 'new Item("x")'           || REFUSED
        '@Map(target = "id", source = "a.name") @Ignore(target = "colour") Parcel map(Item a);'                        | 'new Item("x")'           || REFUSED
        '@Map(target = "id", source = "a.name") @Ignore(target = "id") Parcel map(Item a);'                            | 'new Item("x")'           || REFUSED
        '@Map(target = "id", source = "a.name") @Map(target = "note", constant = "n") @Ignore(target = "note") Parcel map(Item a);' | 'new Item("x")' || REFUSED
        '@Map(target = "id", source = "a.name") @Ignore(target = "note") Parcel map(Item a);'                          | 'new Item("x")'           | 'x,-'
    }

    def 'a nested mapper whose class name is taken is refused'() {
        expect:
        new MapperRunner().run(
                ['public interface Outer { @Mapper interface Inner { String map(Integer i);' +
                         ' default String text(Integer i) { return "" + i; } } }',
                 'public class Outer_InnerImpl { }'],
                'map', '1') == REFUSED
    }

    private static String mapper(String method) {
        "@Mapper public interface TheMapper { ${method} }"
    }
}
