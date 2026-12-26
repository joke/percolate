package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Vocabulary.A
import static io.github.joke.percolate.matrix.Vocabulary.C
import static io.github.joke.percolate.matrix.Vocabulary.CONVERSION
import static io.github.joke.percolate.test.MapperRunner.REFUSED

/**
 * Which members of a class percolate uses, and with which types: generic classes, classes of a different package,
 * more than one setter, methods of the mapper, and classes that cannot be created.
 */
@Tag('integration')
class MemberMatrixSpec extends Specification {

    private static final String TEXT = 'public String toString() { return String.valueOf(value); } '

    private static final String BEAN_BOX = 'public class Box<T> { T value; public T getValue() { return value; } ' +
            "public void setValue(T value) { this.value = value; } ${TEXT}}"
    private static final String CTOR_BOX = 'public class Box<T> { final T value; public Box(T value) { this.value = value; } ' +
            "public T getValue() { return value; } ${TEXT}}"
    private static final String BUILDER_BOX = 'public class Box<T> { T value; public T getValue() { return value; } ' +
            'public static <T> Builder<T> builder() { return new Builder<T>(); } ' +
            'public static class Builder<T> { final Box<T> made = new Box<T>(); ' +
            "public Builder<T> value(T value) { made.value = value; return this; } public Box<T> build() { return made; } } ${TEXT}}"

    private static final String BY_FIELD = 'public class Filled { public static Box<A> box() { ' +
            'Box<A> box = new Box<A>(); box.value = new A(1); return box; } }'
    private static final String BY_CTOR = 'public class Filled { public static Box<A> box() { return new Box<A>(new A(1)); } }'

    private static final String BASE = 'public class BaseEntity<T> { T id; public T getId() { return id; } ' +
            'public void setId(T id) { this.id = id; } public String toString() { return "id=" + id; } }'
    private static final String ORDER = 'public class Order extends BaseEntity<Long> {}'
    private static final String MIDDLE = 'public class Middle<K> extends BaseEntity<K> {}'
    private static final String DEEP = 'public class Deep extends Middle<Long> {}'
    private static final String DTO = 'public class Dto { Long id = 7L; public Long getId() { return id; } ' +
            'public void setId(Long id) { this.id = id; } public String toString() { return "id=" + id; } }'

    def 'a generic #form gives #expected'() {
        def mapper = "@Mapper public interface TheMapper { @Map(target = \"value\", source = \"a.value\") Box<C> map(Box<A> a); ${CONVERSION} }"

        expect:
        run([mapper, box, A, C, filled], 'Filled.box()') == expected

        where:
        form      | box         | filled  | expected
        'bean'    | BEAN_BOX    | BY_FIELD | 'C1'
        'class'   | CTOR_BOX    | BY_CTOR  | 'C1'
        'builder' | BUILDER_BOX | BY_FIELD | 'C1'
    }

    def 'an id of a generic base class of #type as a source gives #expected'() {
        def mapper = "@Mapper public interface TheMapper { @Map(target = \"id\", source = \"a.id\") Dto map(${type} a); }"

        expect:
        run([mapper, DTO, BASE, ORDER, MIDDLE, DEEP], "new ${type}()") == expected

        where:
        type    | expected
        'Order' | 'id=null'
        'Deep'  | 'id=null'
    }

    def 'an id of a generic base class of #type as a target gives #expected'() {
        def mapper = "@Mapper public interface TheMapper { @Map(target = \"id\", source = \"a.id\") ${type} map(Dto a); }"

        expect:
        run([mapper, DTO, BASE, ORDER, MIDDLE, DEEP], 'new Dto()') == expected

        where:
        type    | expected
        'Order' | 'id=7'
        'Deep'  | 'id=7'
    }

    def 'a package-private #member of a different package gives #expected'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "x", source = "a.x") Near map(Far a); }'
        def far = "package dto; public class Far { ${source} }"
        def near = 'public class Near { String x; public void setX(String x) { this.x = x; } public String toString() { return x; } }'

        expect:
        run([mapper, near, far], 'new Far()') == expected

        where:
        member   | source                          | expected
        'getter' | 'String getX() { return "1"; }' | REFUSED
        'field'  | 'String x = "1";'               | REFUSED
        'method' | 'String x() { return "1"; }'    | REFUSED
    }

    def 'a package-private #member of a target in a different package gives #expected'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "x", source = "a.x") Far map(Near a); }'
        def far = "package dto; public class Far { String x; ${target} public String toString() { return x; } }"
        def near = 'public class Near { public String getX() { return "1"; } }'

        expect:
        run([mapper, near, far], 'new Near()') == expected

        where:
        member        | target                                                                                                  | expected
        'setter'      | 'void setX(String x) { this.x = x; }'                                                                   | REFUSED
        'constructor' | 'Far(String x) { this.x = x; }'                                                                         | REFUSED
        'no-argument constructor' | 'Far() {} public void setX(String x) { this.x = x; }'                                       | REFUSED
        'builder'     | 'public static Builder builder() { return new Builder(); } public static class Builder { final Far made = new Far(); Builder x(String x) { made.x = x; return this; } public Far build() { return made; } }' | REFUSED
        'factory'     | 'static Builder builder() { return new Builder(); } public static class Builder { final Far made = new Far(); public Builder x(String x) { made.x = x; return this; } public Far build() { return made; } }'        | REFUSED
    }

    def 'a builder of a different package beside a package-private constructor gives #expected'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "x", source = "a.x") Far map(Near a); }'
        def far = 'package dto; public class Far { final String x; Far(String x) { this.x = x; } ' +
                'public static Builder builder() { return new Builder(); } ' +
                'public static class Builder { String x; public Builder x(String x) { this.x = x; return this; } ' +
                'public Far build() { return new Far(x); } } public String toString() { return x; } }'
        def near = 'public class Near { public String getX() { return "1"; } }'

        expect:
        run([mapper, near, far], 'new Near()') == '1'
    }

    def 'two setters in the order #order with an int source give #expected'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "age", source = "a.age") Target map(Source a); }'
        def target = "public class Target { String seen; ${setters} public String toString() { return seen; } }"
        def source = 'public class Source { public int getAge() { return 1; } }'

        expect:
        run([mapper, target, source], 'new Source()') == expected

        where:
        order          | setters                                                                                             | expected
        'String, int'  | 'public void setAge(String a) { seen = "String"; } public void setAge(int a) { seen = "int"; }'      | 'int'
        'int, String'  | 'public void setAge(int a) { seen = "int"; } public void setAge(String a) { seen = "String"; }'      | 'int'
    }

    def 'a #modifier method of the mapper beside a default method gives #expected'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "x", source = "a.x") T map(S a); ' +
                "default C c(A a) { return new C(\"default\"); } ${method} }"

        expect:
        run([mapper, 'public class S { public A getX() { return new A(1); } }',
             'public class T { final C x; public T(C x) { this.x = x; } public String toString() { return x.toString(); } }',
             A, C], 'new S()') == expected

        where:
        modifier  | method                                              | expected
        'private' | 'private C other(A a) { return new C("private"); }' | 'Cdefault'
        'static'  | 'static C other(A a) { return new C("static"); }'   | 'Cdefault'
    }

    def 'only a #modifier method of the mapper gives #expected'() {
        def mapper = "@Mapper public interface TheMapper { C map(A a); ${method} }"

        expect:
        run([mapper, A, C], 'new A(1)') == expected

        where:
        modifier  | method                                              | expected
        'private' | 'private C other(A a) { return new C("private"); }' | REFUSED
        'static'  | 'static C other(A a) { return new C("static"); }'   | REFUSED
    }

    def 'a target that is #kind gives #expected'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "x", source = "a.x") Outer.Target map(Near a); }'
        def outer = "public class Outer { ${declaration} }"
        def near = 'public class Near { public String getX() { return "1"; } }'

        expect:
        run([mapper, outer, near], 'new Near()') == expected

        where:
        kind                     | declaration                                                                        | expected
        'an abstract class'      | 'public static abstract class Target { public Target(String x) {} }'                | REFUSED
        'an abstract bean'       | 'public static abstract class Target { public void setX(String x) {} }'             | REFUSED
        'an interface'           | 'public interface Target {}'                                                       | REFUSED
        'an inner class'         | 'public class Target { public Target(String x) {} }'                                | REFUSED
        'an inner bean'          | 'public class Target { public void setX(String x) {} }'                             | REFUSED
    }

    def 'a checked exception of a #member gives #expected'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "x", source = "a.x") Target map(Source a); }'

        expect:
        run([mapper, "public class Source { ${source} }", "public class Target { ${target} }"], 'new Source()') == expected

        where:
        member        | source                                                               | target                                                             | expected
        'getter'      | 'public String getX() throws java.io.IOException { return "1"; }'     | 'public Target(String x) {}'                                       | REFUSED
        'constructor' | 'public String getX() { return "1"; }'                               | 'public Target(String x) throws Exception {}'                      | REFUSED
        'setter'      | 'public String getX() { return "1"; }'                               | 'public void setX(String x) throws Exception {}'                   | REFUSED
    }

    def 'a package-private #member of the same package is used'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "x", source = "a.x") Target map(Source a); }'
        def target = "public class Target { String x; ${write} public String toString() { return x; } }"

        expect:
        run([mapper, "public class Source { ${read} }", target], 'new Source()') == '1'

        where:
        member        | read                             | write
        'getter'      | 'String getX() { return "1"; }'  | 'Target(String x) { this.x = x; }'
        'field'       | 'String x = "1";'                | 'void setX(String x) { this.x = x; }'
        'constructor' | 'String x() { return "1"; }'     | 'protected Target(String x) { this.x = x; }'
    }

    def 'a protected #member of a different package gives refused'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "x", source = "a.x") Near map(Far a); }'
        def near = 'public class Near { String x; public void setX(String x) { this.x = x; } }'

        expect:
        run([mapper, near, "package dto; public class Far { ${source} }"], 'new Far()') == REFUSED

        where:
        member   | source
        'getter' | 'protected String getX() { return "1"; }'
        'field'  | 'protected String x = "1";'
    }

    def 'an element that may be null into #result gives #expected'() {
        def mapper = "@Mapper public interface TheMapper { @Map(target = \"value\", source = \"a.value\") ${result} map(Box<@Nullable A> a); " +
                'default @Nullable C one(@Nullable A a) { return a == null ? null : new C("" + a.id); } }'

        expect:
        run([mapper, BEAN_BOX, A, C], 'new Box<A>()') == expected

        where:
        result             | expected
        'Box<C>'           | REFUSED
        'Box<@Nullable C>' | 'null'
    }

    def 'a raw generic source gives #expected'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "value", source = "a.value") Holder map(Box a); }'
        def holder = 'public class Holder { Object value; public void setValue(Object value) { this.value = value; } ' +
                'public String toString() { return String.valueOf(value); } }'

        expect:
        run([mapper, holder, BEAN_BOX], 'new Box<String>()') == expected

        where:
        expected << ['null']
    }

    def 'a source with the wildcard #wildcard gives #expected'() {
        def mapper = "@Mapper public interface TheMapper { @Map(target = \"value\", source = \"a.value\") Holder map(Box<${wildcard}> a); }"
        def holder = 'public class Holder { Number value; public void setValue(Number value) { this.value = value; } ' +
                'public String toString() { return String.valueOf(value); } }'

        expect:
        run([mapper, holder, BEAN_BOX], 'new Box<Integer>()') == expected

        where:
        wildcard           | expected
        '? extends Number' | 'null'
        '?'                | REFUSED
    }

    def 'a target with a wildcard gives refused'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "value", source = "a.value") Box<?> map(Box<A> a); }'

        expect:
        run([mapper, BEAN_BOX, A], 'new Box<A>()') == REFUSED
    }

    def 'a generic builder of the #kind convention gives #expected'() {
        def mapper = "@Mapper public interface TheMapper { @Map(target = \"value\", source = \"a.value\") Box<C> map(Box<A> a); ${CONVERSION} }"

        expect:
        run([mapper, *declarations, A, C], 'new Box<A>(new A(1))') == expected

        where:
        kind           | declarations | expected
        'side-located' | [
                'public class Box<T> { final T value; public Box(T value) { this.value = value; } public T getValue() { return value; } ' + TEXT + '}',
                'public class BoxBuilder<T> { T value; public BoxBuilder<T> value(T value) { this.value = value; return this; } public Box<T> build() { return new Box<T>(value); } }'] | 'C1'
    }

    def 'setters of #types with a source of #source give #expected'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "v", source = "a.v") Target map(Source a); }'
        def setters = types.collect { "public void setV(${it} v) { seen = \"${it}\"; }" }.join(' ')

        expect:
        run([mapper, "public class Target { String seen; ${setters} public String toString() { return seen; } }",
             "public class Source { public ${source} getV() { return ${value}; } }"], 'new Source()') == expected

        where:
        types                                  | source   | value  | expected
        ['Object', 'CharSequence']             | 'String' | '"x"'  | 'CharSequence'
        ['long', 'Object']                     | 'Long'   | '1L'   | 'Object'
        ['Integer', 'String']                  | 'int'    | '1'    | 'Integer'
        ['Comparable<String>', 'CharSequence'] | 'String' | '"x"'  | REFUSED
        ['Integer', 'Long']                    | 'String' | '"x"'  | REFUSED
    }

    def 'setters with a constant give refused'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "v", constant = "1") Target map(Source a); }'

        expect:
        run([mapper, 'public class Target { public void setV(int v) {} public void setV(String v) {} }',
             'public class Source {}'], 'new Source()') == REFUSED
    }

    def 'setters with a source that a method converts give #expected'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "v", source = "a.v") Target map(Source a); ' +
                'default C c(A a) { return new C("" + a.id); } }'
        def target = 'public class Target { String seen; public void setV(C v) { seen = v.toString(); } ' +
                'public void setV(Integer v) { seen = "Integer"; } public String toString() { return seen; } }'

        expect:
        run([mapper, target, 'public class Source { public A getV() { return new A(1); } }', A, C], 'new Source()') == expected

        where:
        expected << ['C1']
    }

    def 'a mapper with a static method in its interface gives refused'() {
        def mapper = '@Mapper public interface TheMapper { C map(A a); static C other(A a) { return new C("static"); } }'

        expect:
        run([mapper, A, C], 'new A(1)') == REFUSED
    }

    def 'a private field of a superclass is data of a builder, so another method needs no value'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "name", source = "a.name") Target map(Source a); }'
        def base = 'public class Base { private String name; public void name(String name) { this.name = name; } ' +
                'public String toString() { return name; } }'
        def target = 'public class Target extends Base { public static Builder builder() { return new Builder(); } ' +
                'public static class Builder { final Target made = new Target(); ' +
                'public Builder name(String v) { made.name(v); return this; } ' +
                'public Builder extra(String v) { return this; } public Target build() { return made; } } }'

        expect:
        run([mapper, base, target, 'public class Source { public String getName() { return "n"; } }'], 'new Source()') == 'n'
    }

    def 'a source path does not read #kind'() {
        def mapper = "@Mapper public interface TheMapper { @Map(target = \"x\", source = \"a.${path}\") T map(S a); }"
        def target = 'public class T { private final String x; public T(Object x) { this.x = String.valueOf(x); } }'

        expect:
        run([mapper, "public class S { ${member} }", target], 'new S()') == REFUSED

        where:
        kind                         | path     | member
        'a method of Object'         | 'class'  | ''
        'the text of the object'     | 'string' | ''
        'a static field'             | 'x'      | 'public static String x = "1";'
        'a private field'            | 'x'      | 'private String x = "1";'
        'a static method'            | 'x'      | 'public static String x() { return "1"; }'
        'a static getter'            | 'x'      | 'public static String getX() { return "1"; }'
        'a method with a parameter'  | 'x'      | 'public String getX(int at) { return "1"; }'
        'a part of a primitive type' | 'x.y'    | 'public int getX() { return 1; }'
    }

    def 'a member with a type that the mapper cannot write is not used: #kind'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "x", source = "a.x") Target map(dto.Far a); }'
        def far = "package dto; public class Far { ${member} } class Hidden {}"
        def target = 'public class Target { public void setX(Object x) {} }'

        expect:
        run([mapper, target, far], 'new dto.Far()') == REFUSED

        where:
        kind              | member
        'the result'      | 'public Hidden getX() { return new Hidden(); }'
        'a type argument' | 'public java.util.List<Hidden> getX() { return null; }'
        'a wildcard'      | 'public java.util.List<? extends Hidden> getX() { return null; }'
        'an array'        | 'public Hidden[] getX() { return new Hidden[0]; }'
        'a field'         | 'public Hidden x;'
    }

    def 'a public field is used beside a getter with a type that the mapper cannot write'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "x", source = "a.x") Target map(dto.Far a); }'
        def far = 'package dto; public class Far { public String x = "field"; Hidden getX() { return null; } } class Hidden {}'
        def target = 'public class Target { String x; public void setX(String x) { this.x = x; } public String toString() { return x; } }'

        expect:
        run([mapper, target, far], 'new dto.Far()') == 'field'
    }

    def 'a field that a class below hides with a #modifier field is not read through it'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "x", source = "a.x") Target map(Sub a); }'
        def base = 'public class Base { public String x = "base"; }'
        def sub = "public class Sub extends Base { ${modifier} String x = \"sub\"; }"
        def target = 'public class Target { String x; public void setX(String x) { this.x = x; } public String toString() { return x; } }'

        expect:
        run([mapper, target, base, sub], 'new Sub()') == REFUSED

        where:
        modifier << ['private', 'public static']
    }

    def 'the elements of a sequence of a source with the wildcard #wildcard give #expected as #element'() {
        def mapper = "@Mapper public interface TheMapper { @Map(target = \"items\", source = \"a.items\") Target map(Items<${wildcard}> a); ${method} }"
        def items = 'public class Items<T extends Number> { public java.util.List<T> getItems() { return java.util.List.of((T) Integer.valueOf(1)); } }'
        def target = "public class Target { java.util.List<${element}> items; public void setItems(java.util.List<${element}> v) { items = v; } " +
                'public String toString() { return String.valueOf(items); } }'

        expect:
        run([mapper, target, items], 'new Items<Integer>()') == expected

        where:
        wildcard           | element  | method                                         | expected
        '? extends Number' | 'Number' | ''                                             | '[1]'
        '?'                | 'Object' | ''                                             | '[1]'
        '? extends Number' | 'String' | 'default String one(Number n) { return "n" + n; }' | '[n1]'
    }

    def 'setters of #types with a default give #expected'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "v", source = "a.v", defaultValue = "7") Target map(Source a); }'
        def target = 'public class Target { String seen; public void setV(Integer v) { seen = "int " + v; } ' +
                'public void setV(String v) { seen = "text " + v; } public String toString() { return seen; } }'
        def source = 'public class Source { public @org.jspecify.annotations.Nullable String getV() { return null; } }'

        expect:
        run([mapper, target, source], 'new Source()') == expected

        where:
        types               | expected
        'Integer or String' | 'text 7'
    }

    def 'setters of #types with a source that can be absent, #source, give #expected'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "v", source = "a.v") Target map(Source a); }'
        def setters = types.collect { "public void setV(${it} v) { seen = \"${it.tokenize(' ').last()}\"; }" }.join(' ')

        expect:
        run([mapper, "public class Target { String seen; ${setters} public String toString() { return seen; } }",
             "public class Source { public ${source} getV() { return ${value}; } }"], 'new Source()') == expected

        where:
        types                                                        | source                                          | value                     | expected
        ['java.util.Optional<String>', 'String']                     | 'java.util.Optional<String>'                    | 'java.util.Optional.empty()' | 'java.util.Optional<String>'
        ['String', '@org.jspecify.annotations.Nullable Object']      | '@org.jspecify.annotations.Nullable String'     | 'null'                    | 'Object'
    }

    def 'declared parts select the setter type that can have them'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "v.x", source = "a.v") Target map(Source a); }'
        def target = 'public class Target { String seen; public void setV(String v) { seen = v; } ' +
                'public void setV(Inner v) { seen = "Inner " + v.x; } public String toString() { return seen; } }'
        def inner = 'public class Inner { String x; public void setX(String x) { this.x = x; } }'

        expect:
        run([mapper, target, inner, 'public class Source { public String getV() { return "1"; } }'], 'new Source()') ==
                'Inner 1'
    }

    private static String run(List<String> declarations, String argument) {
        new MapperRunner().run(declarations, 'map', argument)
    }
}
