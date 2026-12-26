package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.MapperRunner.INVALID_CODE
import static io.github.joke.percolate.test.MapperRunner.REFUSED

/**
 * Declarations that compete with a simpler route. Each declaration must have an effect or be an error. {@code today} is
 * filled only where percolate behaves differently.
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

    def 'the declarations of #method with #argument give #expected#difference'() {
        expect:
        new MapperRunner().run([mapper(method)] + TYPES, 'map', argument) == (today ?: expected)

        where:
        method                                                                                              | argument                  || expected  | today
        '@Map(target = "x", source = "a.y") @Map(target = "y", source = "a.x") Point map(Point a);'          | 'new Point(1, 2)'         || '2,1'     | null
        '@Map(target = "x", source = "a.x") @Map(target = "y", constant = "9") Point map(Point a);'          | 'new Point(1, 2)'         || '1,9'     | null
        '@Map(target = "start", source = "a.start") @Map(target = "start.x", source = "a.x") Line map(Line a);' | 'new Line(new Point(1, 2))' || REFUSED | null
        '@Map(target = "names", source = "a.items.name") Names map(Basket a);'                              | 'new Basket()'            || REFUSED   | null
        '@Map(target = "name", constant = "7") List<Item> map(List<Item> a);'                               | 'List.of(new Item("x"))'  || REFUSED   | null
        '@Map(target = "name", constant = "7") List<Item> map(List<Point> a);'                              | 'List.of(new Point(1, 2))' || REFUSED  | null
        '@MapEnum(source = "NOPE", target = "ONE") Other map(Kind a);'                                      | 'Kind.ONE'                || REFUSED   | 'ONE'
        '@MapEnum(source = "ONE", target = "NOPE") Other map(Kind a);'                                      | 'Kind.ONE'                || REFUSED   | INVALID_CODE
        '@MapEnum(source = "ONE", target = "ONE") @Map(target = "name", source = "a.name") Item map(Item a);' | 'new Item("x")' || REFUSED   | 'x'
        '@Map(target = "start", source = "a.start") Line map(Line a);'                                       | 'new Line(new Point(1, 2))' || '1,2'   | null
        '@Map(target = "names", source = "a.labels") Names map(Basket a);'                                   | 'new Basket()'            || '[fruit]' | null
        '@Map(target = "name", constant = "7") Item map(Point a);'                                          | 'new Point(1, 2)'         || '7'       | null
        '@MapEnum(source = "ONE", target = "ONE") Other map(Kind a);'                                       | 'Kind.ONE'                || 'ONE'     | null

        '@Map(target = "day", source = "a.at", format = "dd.MM.yy") Day map(Moment a);'                      | 'new Moment()'            || REFUSED   | null
        '@Map(target = "zip", source = "a.address.zip") Label map(Person a);'                                | 'new Person()'            || '12'      | REFUSED
        '@Map(target = "zip", source = "a.none.zip") Label map(Person a);'                                   | 'new Person()'            || 'null'    | REFUSED
        '@Map(target = "names", source = "a.items.name") Names map(Basket a);'                               | 'new Basket()'            || REFUSED   | null
        '@Map(target = "name", source = "a.name") List<Item> map(Item a);'                                   | 'new Item("x")'           || REFUSED   | '[x]'
        '@Map(target = "id", source = "a.name") @Unset("colour") Parcel map(Item a);'                        | 'new Item("x")'           || REFUSED   | 'x,-'
        '@Map(target = "id", source = "a.name") @Unset("id") Parcel map(Item a);'                            | 'new Item("x")'           || REFUSED   | 'x,-'
        '@Map(target = "id", source = "a.name") @Map(target = "note", constant = "n") @Unset("note") Parcel map(Item a);' | 'new Item("x")' || REFUSED | null
        '@Map(target = "id", source = "a.name") @Unset("note") Parcel map(Item a);'                          | 'new Item("x")'           || 'x,-'     | null

        difference = today ? ", today ${today}" : ''
    }

    private static String mapper(String method) {
        "@Mapper public interface TheMapper { ${method} }"
    }
}
