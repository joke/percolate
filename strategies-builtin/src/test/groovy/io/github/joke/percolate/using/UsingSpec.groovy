package io.github.joke.percolate.using

import com.google.testing.compile.Compilation
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.test.MapperRunner
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/** {@code using}: which methods are candidates, what applies to the argument, and each error. */
@Tag('integration')
class UsingSpec extends Specification {

    private static final String SRC = 'public class Src { public String getV() { return "x"; } ' +
            'public @org.jspecify.annotations.Nullable String getMaybe() { return null; } ' +
            'public java.time.Instant getAt() { return java.time.Instant.EPOCH; } ' +
            'public java.time.LocalDate getDay() { return java.time.LocalDate.of(2020, 1, 2); } ' +
            'public java.util.UUID getId() { return new java.util.UUID(0, 1); } ' +
            'public Src getNext() { return new Src(); } ' +
            'public java.util.List<Item> getItems() { return java.util.List.of(); } }'
    private static final String ITEM = 'public class Item {}'
    private static final String OUT = 'public class Out { final String v; public Out(String v) { this.v = v; } ' +
            'public String toString() { return v; } }'
    private static final String UPPER = 'default String upper(String s) { return s.toUpperCase(); }'

    def '#cause gives #expected'() {
        expect:
        new MapperRunner().run(declarations, 'map', 'new Src()') == expected

        where:
        cause                                   | declarations                                                                                                                                                                                                           |  expected
        'a method of a used type'               | [mapper('uses = Texts.class', using('v', 'upper')), SRC, ITEM, OUT, 'public class Texts { public String upper(String s) { return "used " + s; } }']                                                                    |  'used x'
        'the own method beside a used one'      | [mapper('uses = Texts.class', using('v', 'upper'), UPPER), SRC, ITEM, OUT, 'public class Texts { public String upper(String s) { return "used " + s; } }']                                                             |  'X'
        'the first used type of two'            | [mapper('uses = { Texts.class, Words.class }', using('v', 'upper')), SRC, ITEM, OUT, 'public class Texts { public String upper(String s) { return "texts"; } }', 'public class Words { public String upper(String s) { return "words"; } }'] |  'texts'
        'an inherited method'                   | ['@Mapper public interface TheMapper extends Base { ' + using('v', 'upper') + ' }', SRC, ITEM, OUT, 'public interface Base { default String upper(String s) { return "base " + s; } }']                               |  'base x'
        'an inherited generic method'           | ['@Mapper public interface TheMapper extends Base<String> { ' + using('v', 'same') + ' }', SRC, ITEM, OUT, 'public interface Base<T> { default T same(T s) { return s; } }']                                         |  'x'
        'a protected method of the mapper'      | ['@Mapper public abstract class TheMapper { ' + using('v', 'upper').replace('Out map', 'public abstract Out map') + ' protected String upper(String s) { return s + "!"; } }', SRC, ITEM, OUT]                         |  'x!'
        'a format for the argument'             | [mapper('', '@Map(target = "v", source = "s.day", using = "upper", format = "dd.MM.yy") Out map(Src s);', UPPER), SRC, ITEM, OUT]                                                                                      |  '02.01.20'
        'a zone for the argument'               | [mapper('', '@Map(target = "v", source = "s.at", using = "text", zone = "Europe/Berlin") Out map(Src s);', 'default String text(java.time.LocalDateTime t) { return t.toString(); }'), SRC, ITEM, OUT] |  '1970-01-01T01:00'
    }

    def 'the named method gets the list of the source and not a copy'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "same", source = "h.items", using = "identity") ' +
                'Out map(Holder h); default boolean identity(java.util.List<Item> items) { return items == Holder.ITEMS; } }'
        def holder = 'public class Holder { static final java.util.List<Item> ITEMS = new java.util.ArrayList<>(); ' +
                'public java.util.List<Item> getItems() { return ITEMS; } }'
        def out = 'public class Out { final boolean same; public Out(boolean same) { this.same = same; } ' +
                'public String toString() { return String.valueOf(same); } }'

        expect:
        new MapperRunner().run([mapper, holder, out, ITEM], 'map', 'new Holder()') == 'true'
    }

    def 'recursion on the next value ends with the last one'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "next", source = "n.next", using = "map") ' +
                '@Map(target = "id", source = "n.id") View map(Node n); ' +
                'default String text(int id) { return "" + id; } }'
        def node = 'public class Node { final int id; final @Nullable Node next; public Node(int id, @Nullable Node next) ' +
                '{ this.id = id; this.next = next; } public int getId() { return id; } public @Nullable Node getNext() { return next; } }'
        def view = 'public class View { final String id; final @Nullable View next; ' +
                'public View(String id, @Nullable View next) { this.id = id; this.next = next; } ' +
                'public String toString() { return id + next; } }'

        expect:
        new MapperRunner().run([mapper, node, view], 'map', 'new Node(1, new Node(2, null))') == '12null'
    }

    def 'an ambient value reaches the named method'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "v", source = "s.v", using = "mark") ' +
                'Out map(Src s, @Ambient Integer times); default String mark(String v, @Ambient Integer times) { return v.repeat(times); } }'

        expect:
        new MapperRunner().run([mapper, SRC, ITEM, OUT], 'map', 'new Src(), 3') == 'xxx'
    }

    def 'a generated method is named although an automatic selection would not choose it'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "item", source = "s.next", using = "inner") ' +
                'Holder map(Src s); @Map(target = "v", source = "s.v") Out inner(Src s); }'
        def holder = 'public class Holder { final Out item; public Holder(Out item) { this.item = item; } ' +
                'public String toString() { return item.toString(); } }'

        expect:
        new MapperRunner().run([mapper, SRC, ITEM, OUT, holder], 'map', 'new Src()') == 'x'
    }

    def 'an abstract method can name another abstract method with the same types'() {
        def mapper = '@Mapper public interface TheMapper { @Map(source = "s", using = "other") Out map(Src s); ' +
                '@Map(target = "v", source = "s.v") Out other(Src s); }'

        expect:
        new MapperRunner().run([mapper, SRC, ITEM, OUT], 'map', 'new Src()') == 'x'
    }

    def 'an overloaded setter takes the type of the result of the named method'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "v", source = "s.v", using = "size") ' +
                'Bean map(Src s); default Integer size(String v) { return v.length(); } }'
        def bean = 'public class Bean { String out = "-"; public void setV(String v) { out = "string " + v; } ' +
                'public void setV(Integer v) { out = "integer " + v; } public String toString() { return out; } }'

        expect:
        new MapperRunner().run([mapper, SRC, ITEM, bean], 'map', 'new Src()') == 'integer 1'
    }

    def 'the error of #cause'() {
        expect:
        errors(methods) == [expected]

        where:
        cause                             | methods                                                                                                  | expected
        'an unknown name'                 | ['@Map(target = "v", source = "s.v", using = "uper") Out map(Src s);', UPPER]                            | 'map(test.Src): using = "uper": no method with the name \'uper\' exists in the mapper or in a used type. Did you mean \'upper\'?'
        'a private method'                | ['@Map(target = "v", source = "s.v", using = "hidden") public abstract Out map(Src s);', 'private String hidden(String s) { return s; }'] | 'map(test.Src): using = "hidden" names \'hidden(java.lang.String)\', which is private, so percolate cannot call it'
        'a static method'                 | ['@Map(target = "v", source = "s.v", using = "fixed") public abstract Out map(Src s);', 'static String fixed(String s) { return s; }'] | 'map(test.Src): using = "fixed" names \'fixed(java.lang.String)\', which is static, so percolate cannot call it'
        'two parameters'                  | ['@Map(target = "v", source = "s.v", using = "join") Out map(Src s);', 'default String join(String a, String b) { return a; }'] | 'map(test.Src): using = "join": the method must have exactly one mapped parameter, and \'join(java.lang.String,java.lang.String)\' has 2 parameters without @Ambient (at the target \'v\')'
        'types that do not fit'           | ['@Map(target = "v", source = "s.v", using = "size") Out map(Src s);', 'default String size(Item item) { return ""; }'] | 'map(test.Src): no conversion from java.lang.String to java.lang.String for the target \'v\' (source \'s.v\') with using = "size": \'size(test.Item)\' returns java.lang.String'
        'a result that does not fit'      | ['@Map(target = "v", source = "s.v", using = "make") Out map(Src s);', 'default Item make(String v) { return new Item(); }'] | 'map(test.Src): no conversion from java.lang.String to java.lang.String for the target \'v\' (source \'s.v\') with using = "make": \'make(java.lang.String)\' returns test.Item'
        'an element method for a list'    | ['@Map(target = "v", source = "s.items", using = "name") Out map(Src s);', 'default String name(Item item) { return ""; }'] | 'map(test.Src): no conversion from java.util.List<test.Item> to test.Item: a sequence never becomes one value (at the target \'v\'). @Map names \'name\' with using: \'name(test.Item)\' returns java.lang.String. Add a method such as \'test.Item convert(java.util.List<test.Item> source)\''
        'the own complete source'         | ['@Map(source = "s", using = "map") Out map(Src s);']                                                    | 'map(test.Src): using = "map" calls the method itself with its complete source, so the call never ends. Give it a part of the source, or name a different method'
        'two methods that name each other' | ['@Map(source = "s", using = "other") Out map(Src s);', '@Map(source = "s", using = "map") Out other(Src s);'] | 'map(test.Src), other(test.Src) call each other without an end, because no call reads a part of its source. Likely missing: a conversion method for the element types'
        'overloads that both convert'     | ['@Map(target = "v", source = "s.id", using = "near") Out map(Src s);', 'default String near(CharSequence c) { return ""; }', 'default String near(Item i) { return ""; }', 'default Item item(java.util.UUID id) { return new Item(); }', 'default CharSequence chars(java.util.UUID id) { return ""; }'] | 'ambiguous method for the target \'v\' in map(test.Src): using = "near" names \'test.TheMapper.near(java.lang.CharSequence)\' and \'test.TheMapper.near(test.Item)\', and both can take the source. Give the methods different names'
        'a null result without a place for it' | ['@Map(target = "v", source = "s.v", using = "none") Out map(Src s);', 'default @org.jspecify.annotations.Nullable String none(String s) { return s; }'] | 'map(test.Src): using = "none": the method can return null, and the target \'v\' does not accept null here. Name a method whose result is not @Nullable, or let the target accept null'
        'a null result for a null argument' | ['@Map(target = "v", source = "s.maybe", using = "none") Out map(Src s);', 'default @org.jspecify.annotations.Nullable String none(@org.jspecify.annotations.Nullable String s) { return s; }'] | 'map(test.Src): using = "none": the method can return null, and the target \'v\' does not accept null here. Name a method whose result is not @Nullable, or let the target accept null'
        'a method with type parameters' | ['@Map(target = "v", source = "s.v", using = "same") Out map(Src s);', 'default <T> T same(T value) { return value; }'] | 'map(test.Src): no conversion from java.lang.String to java.lang.String for the target \'v\' (source \'s.v\') with using = "same": \'same(T)\' returns T and has type parameters, which percolate does not fill in'
        'the result of the complete source' | ['@Map(source = "s", using = "same") Out map(Src s);', 'default Src same(Src s) { return s; }'] | 'map(test.Src): no conversion from test.Src to test.Out: percolate does not call \'map(…)\' again on the result of using = "same", because \'same\' takes the complete source and can return it, so that the calls would never end. Name \'v\' of test.Out with @Map. Name a part of the source, or add a method with a body that converts test.Src'
        'unrelated parameter types'       | ['@Map(target = "v", source = "s.v", using = "both") Out map(Src s);', 'default String both(java.io.Serializable s) { return ""; }', 'default String both(CharSequence s) { return ""; }'] | 'map(test.Src): ambiguous method: using = "both" names \'both(java.io.Serializable)\' and \'both(java.lang.CharSequence)\', and neither is more specific (at the target \'v\'). Give the methods different names'
        'a checked exception'             | ['@Map(target = "v", source = "s.v", using = "read") Out map(Src s);', 'default String read(String s) throws java.io.IOException { return s; }'] | 'map(test.Src): \'read(java.lang.String)\' declares the checked exception java.io.IOException, which map(test.Src) does not declare. Catch the exception inside of the method, or declare it on map'
        'an unused format'                | ['@Map(target = "v", source = "s.v", using = "upper", format = "yy") Out map(Src s);', UPPER]            | "map(test.Src): 'format' has no effect on 'v'. Remove it"
        'a null source'                   | ['@Map(target = "v", source = "s.maybe", using = "upper") Out map(Src s);', UPPER]                       | 'the source of the target \'v\' in map(test.Src) can be null, but the target is not @Nullable. @Map names \'upper\' with using: \'upper(java.lang.String)\' returns java.lang.String. Make the target @Nullable, declare a defaultValue in @Map, or add a method such as \'java.lang.String convert(@Nullable java.lang.String source)\''
        'using without a source'          | ['@Map(target = "v", using = "upper") Out map(Src s);', UPPER]                                           | '@Map \'using\' = "upper" requires a \'source\''
        'using with a constant'           | ['@Map(target = "v", constant = "c", using = "upper") Out map(Src s);', UPPER]                           | '@Map declares \'using\' = "upper" and \'constant\'. A constant is not converted by a method; remove one of them'
        'an empty name'                   | ['@Map(target = "v", source = "s.v", using = "") Out map(Src s);']                                       | '@Map \'using\' is empty. Name a method, or remove it'
    }

    def 'using on a target with a nested target is an error that names the method'() {
        expect:
        errors([
                '@Map(target = "item", source = "s.v", using = "upper") @Map(target = "item.v", source = "s.v") Nest map(Src s);',
                UPPER]) == ["map(test.Src): the target 'item' and its part 'item.v' are both declared. Remove one of them, or using = \"upper\""]
    }

    def 'the error of #cause stands at its declaration'() {
        def compilation = compile(['@Map(target = "v", source = "s.v", using = "upper") Out first(Src s);', method, UPPER],
                'interface TheMapper {', '}')

        expect:
        compilation.errors()*.lineNumber == [7]

        where:
        cause                    | method
        'an unknown name'        | '@Map(target = "v", source = "s.v", using = "uper") Out map(Src s);'
        'a missing source'       | '@Map(target = "v", using = "upper") Out map(Src s);'
        'a constant'             | '@Map(target = "v", constant = "c", using = "upper") Out map(Src s);'
        'an empty name'          | '@Map(target = "v", source = "s.v", using = "") Out map(Src s);'
        'types that do not fit'  | '@Map(target = "v", source = "s.items", using = "upper") Out map(Src s);'
    }

    def 'two methods of one signature with a different using are an error'() {
        def found = compile([], 'interface TheMapper extends First, Second {}',
                'interface First { @Map(target = "v", source = "s.v", using = "upper") Out map(Src s); ' + UPPER + ' }',
                'interface Second { @Map(target = "v", source = "s.v", using = "lower") Out map(Src s); }').errors().collect { summary(it.getMessage(null)) }

        expect:
        found == ["'map(test.Src)' is declared by two supertypes with different mapping declarations. Declare the method in the mapper"]
    }

    def 'a method that two interfaces inherit is one method with the name'() {
        def mapper = '@Mapper public interface TheMapper extends First, Second { ' +
                '@Map(source = "s", using = "other") Out map(Src s); }'
        def first = 'public interface First { @io.github.joke.percolate.Map(target = "v", source = "s.v") Out other(Src s); }'
        def second = 'public interface Second { @io.github.joke.percolate.Map(target = "v", source = "s.v") Out other(Src s); }'

        expect:
        new MapperRunner().run([mapper, first, second, SRC, ITEM, OUT], 'map', 'new Src()') == 'x'
    }

    private static List<String> errors(final List<String> methods) {
        def abstractClass = methods.any { it.contains('abstract') }
        def head = abstractClass ? 'abstract class TheMapper {' : 'interface TheMapper {'
        compile(methods, head, '}').errors().collect { summary(it.getMessage(null)) }
    }

    private static Compilation compile(final List<String> methods, final String head, final String... tail) {
        def lines = [
                'package test;',
                'import io.github.joke.percolate.Map;',
                'import io.github.joke.percolate.Mapper;',
                '@org.jspecify.annotations.NullMarked @Mapper',
                head,
                *methods,
                *tail,
                SRC.replace('public class', 'class'),
                ITEM.replace('public class', 'class'),
                OUT.replace('public class', 'class'),
                'class Nest { public Nest(Out item) {} }']
        PercolateCompiler.compile(JavaFileObjects.forSourceLines('test.TheMapper', lines as String[]))
    }

    private static String mapper(final String annotation, final String method, final String more = '') {
        "@Mapper(${annotation}) public interface TheMapper { ${method} ${more} }"
    }

    private static String using(final String target, final String method) {
        "@Map(target = \"${target}\", source = \"s.v\", using = \"${method}\") Out map(Src s);"
    }
}
