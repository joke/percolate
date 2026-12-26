package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import spock.lang.Specification
import spock.lang.Tag

/**
 * The outcomes of {@link MapperRunner}, each with one real mapper.
 */
@Tag('integration')
class MapperRunnerSpec extends Specification {

    private static final String A = 'public class A { final int id; public A(int id) { this.id = id; } public String toString() { return "A" + id; } }'
    private static final String C = 'public class C { final int id; public C(int id) { this.id = id; } public String toString() { return "C" + id; } }'
    private static final String TWO = 'List.of(new A(1), new A(2))'

    def 'runs the mapper and gives its result as text'() {
        expect:
        new MapperRunner().run([mapper('List<C> map(List<A> a);'), A, C], 'map', TWO) == '[C1, C2]'
    }

    def 'runs a default method of the mapper'() {
        def mapper = '@Mapper public interface TheMapper { List<C> map(List<A> a); ' +
                'default String size(List<A> a) { return "" + map(a).size(); } default C c(A a) { return new C(a.id); } }'

        expect:
        new MapperRunner().run([mapper, A, C], 'size', TWO) == '2'
    }

    def 'a mapper that percolate rejects is refused'() {
        expect:
        new MapperRunner().run([mapper('C map(List<A> a);'), A, C], 'map', TWO) == MapperRunner.REFUSED
    }

    // Percolate calls a method that throws a checked exception, so javac rejects the call.
    def 'generated code that javac rejects is invalid code'() {
        def mapper = '@Mapper public interface TheMapper { String map(A a); default String text(A a) throws Exception { return ""; } }'

        expect:
        new MapperRunner().run([mapper, A], 'map', 'new A(1)') == MapperRunner.INVALID_CODE
    }

    def 'an internal failure of the processor is a crash'() {
        def mapper = '@Mapper public interface TheMapper { @Map(target = "kind", source = "a.kind") Target map(Source a); }'

        expect:
        new MapperRunner().run(
                [mapper,
                 'public class Source { public Kind getKind() { return Kind.ONE; } }',
                 'public class Target { public Target(Other kind) {} }',
                 'public enum Kind { ONE }',
                 'public enum Other { ONE }'],
                'map',
                'new Source()') == MapperRunner.CRASH
    }

    def 'a mapper that throws names the exception'() {
        def mapper = '@Mapper public interface TheMapper { List<C> map(List<A> a); default C c(A a) { throw new IllegalStateException(); } }'

        expect:
        new MapperRunner().run([mapper, A, C], 'map', TWO) == 'throws IllegalStateException'
    }

    def 'an error in the row fails with the text of javac'() {
        when:
        new MapperRunner().run([mapper('Missing map(A a);'), A, C], 'map', 'new A(1)')

        then:
        def error = thrown(IllegalArgumentException)
        0 * _

        expect:
        error.message.contains('cannot find symbol')
    }

    def 'writes an array as a list'() {
        expect:
        new MapperRunner().run([mapper('C[] map(List<A> a);'), A, C], 'map', TWO) == '[C1, C2]'
    }

    def 'writes a stream as a list'() {
        expect:
        new MapperRunner().run([mapper('Stream<C> map(List<A> a);'), A, C], 'map', TWO) == '[C1, C2]'
    }

    def 'writes a map as Java does'() {
        expect:
        new MapperRunner().run([mapper('java.util.Map<String, A> map(java.util.Map<String, A> a);'), A, C], 'map', 'java.util.Collections.singletonMap("k", new A(1))') == '{k=A1}'
    }

    def 'sorts a set'() {
        expect:
        new MapperRunner().run([mapper('Set<C> map(List<A> a);'), A, C], 'map', 'List.of(new A(3), new A(1), new A(2))') == '[C1, C2, C3]'
    }

    private static String mapper(String method) {
        "@Mapper public interface TheMapper { ${method} default C c(A a) { return new C(a.id); } }"
    }
}
