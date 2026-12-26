package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Vocabulary.A
import static io.github.joke.percolate.matrix.Vocabulary.C
import static io.github.joke.percolate.matrix.Vocabulary.CONVERSION
import static io.github.joke.percolate.test.MapperRunner.INVALID_CODE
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
        'bean'    | BEAN_BOX    | BY_FIELD | INVALID_CODE
        'class'   | CTOR_BOX    | BY_CTOR  | 'A1'
        'builder' | BUILDER_BOX | BY_FIELD | REFUSED
    }

    def 'an id of a generic base class of #type as a source gives #expected'() {
        def mapper = "@Mapper public interface TheMapper { @Map(target = \"id\", source = \"a.id\") Dto map(${type} a); }"

        expect:
        run([mapper, DTO, BASE, ORDER, MIDDLE, DEEP], "new ${type}()") == expected

        where:
        type    | expected
        'Order' | REFUSED
        'Deep'  | REFUSED
    }

    def 'an id of a generic base class of #type as a target gives #expected'() {
        def mapper = "@Mapper public interface TheMapper { @Map(target = \"id\", source = \"a.id\") ${type} map(Dto a); }"

        expect:
        run([mapper, DTO, BASE, ORDER, MIDDLE, DEEP], 'new Dto()') == expected

        where:
        type    | expected
        'Order' | REFUSED
        'Deep'  | REFUSED
    }

    def 'a package-private #member of a different package gives #expected'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "x", source = "a.x") Near map(Far a); }'
        def far = "package dto; public class Far { ${source} }"
        def near = 'public class Near { String x; public void setX(String x) { this.x = x; } public String toString() { return x; } }'

        expect:
        run([mapper, near, far], 'new Far()') == expected

        where:
        member   | source                          | expected
        'getter' | 'String getX() { return "1"; }' | INVALID_CODE
        'field'  | 'String x = "1";'               | INVALID_CODE
        'method' | 'String x() { return "1"; }'    | INVALID_CODE
    }

    def 'a package-private #member of a target in a different package gives #expected'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "x", source = "a.x") Far map(Near a); }'
        def far = "package dto; public class Far { String x; ${target} public String toString() { return x; } }"
        def near = 'public class Near { public String getX() { return "1"; } }'

        expect:
        run([mapper, near, far], 'new Near()') == expected

        where:
        member        | target                                                                                                  | expected
        'setter'      | 'void setX(String x) { this.x = x; }'                                                                   | INVALID_CODE
        'constructor' | 'Far(String x) { this.x = x; }'                                                                         | INVALID_CODE
        'no-argument constructor' | 'Far() {} public void setX(String x) { this.x = x; }'                                       | INVALID_CODE
        'builder'     | 'public static Builder builder() { return new Builder(); } public static class Builder { final Far made = new Far(); Builder x(String x) { made.x = x; return this; } public Far build() { return made; } }' | INVALID_CODE
        'factory'     | 'static Builder builder() { return new Builder(); } public static class Builder { final Far made = new Far(); public Builder x(String x) { made.x = x; return this; } public Far build() { return made; } }'        | INVALID_CODE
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
        'String, int'  | 'public void setAge(String a) { seen = "String"; } public void setAge(int a) { seen = "int"; }'      | REFUSED
        'int, String'  | 'public void setAge(int a) { seen = "int"; } public void setAge(String a) { seen = "String"; }'      | 'int'
    }

    def 'a #modifier method of the mapper beside a default method gives #expected'() {
        def mapper = "@Mapper public interface TheMapper { @Map(target = \"x\", source = \"a.x\") T map(S a); " +
                "default C c(A a) { return new C(\"default\"); } ${method} }"

        expect:
        run([mapper, 'public class S { public A getX() { return new A(1); } }',
             'public class T { final C x; public T(C x) { this.x = x; } public String toString() { return x.toString(); } }',
             A, C], 'new S()') == expected

        where:
        modifier  | method                                              | expected
        'private' | 'private C other(A a) { return new C("private"); }' | REFUSED
        'static'  | 'static C other(A a) { return new C("static"); }'   | REFUSED
    }

    def 'only a #modifier method of the mapper gives #expected'() {
        def mapper = "@Mapper public interface TheMapper { C map(A a); ${method} }"

        expect:
        run([mapper, A, C], 'new A(1)') == expected

        where:
        modifier  | method                                              | expected
        'private' | 'private C other(A a) { return new C("private"); }' | INVALID_CODE
        'static'  | 'static C other(A a) { return new C("static"); }'   | INVALID_CODE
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
        'an inner class'         | 'public class Target { public Target(String x) {} }'                                | INVALID_CODE
        'an inner bean'          | 'public class Target { public void setX(String x) {} }'                             | INVALID_CODE
    }

    def 'a checked exception of a #member gives #expected'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "x", source = "a.x") Target map(Source a); }'

        expect:
        run([mapper, "public class Source { ${source} }", "public class Target { ${target} }"], 'new Source()') == expected

        where:
        member        | source                                                               | target                                                             | expected
        'getter'      | 'public String getX() throws java.io.IOException { return "1"; }'     | 'public Target(String x) {}'                                       | INVALID_CODE
        'constructor' | 'public String getX() { return "1"; }'                               | 'public Target(String x) throws Exception {}'                      | INVALID_CODE
        'setter'      | 'public String getX() { return "1"; }'                               | 'public void setX(String x) throws Exception {}'                   | INVALID_CODE
    }

    private static String run(List<String> declarations, String argument) {
        new MapperRunner().run(declarations, 'map', argument)
    }
}
