package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * A conversion that is a list of statements, as the classic {@code switch} of an enum, at each place below the return
 * value of a method.
 */
@Tag('integration')
class StatementBodyMatrixSpec extends Specification {

    private static final List<String> ENUMS = [
            'public enum K { ON, OFF }',
            'public enum O { ON, OFF }']

    private static final String PROPERTIES = ['k', 'ks', 'maybe', 'none']
            .collect { "@Map(target = \"${it}\", source = \"in.${it}\")" }
            .join(' ') + ' Beans.Out map(Beans.In in);'

    private static final String BEANS = '''
        |public class Beans {
        |    public static final class In {
        |        public K getK() { return K.ON; }
        |        public List<K> getKs() { return List.of(K.ON, K.OFF); }
        |        public Optional<K> getMaybe() { return Optional.of(K.OFF); }
        |        public @Nullable K getNone() { return null; }
        |    }
        |    public static final class Out {
        |        private final String text;
        |        public Out(O k, List<O> ks, Optional<O> maybe, @Nullable O none) {
        |            text = k + " " + ks + " " + maybe + " " + none;
        |        }
        |        public String toString() { return text; }
        |    }
        |}'''.stripMargin()

    def 'an enum conversion stands #place with switch.style=#style'() {
        def runner = new MapperRunner({ sources ->
            PercolateCompiler.compileWith(["-Apercolate.switch.style=${style}".toString()], *sources)
        })

        expect:
        runner.run(["@Mapper public interface TheMapper { ${members} }", *ENUMS, BEANS], 'map', argument) == expected

        where:
        [place, members, argument, expected, style] << [
                [
                        ['at each property', PROPERTIES, 'new Beans.In()',
                         'ON [ON, OFF] Optional[OFF] null'],
                        ['at an element', 'List<O> map(List<K> ks);', 'List.of(K.OFF)', '[OFF]'],
                        ['at the content of an Optional', 'Optional<O> map(Optional<K> k);', 'Optional.of(K.ON)',
                         'Optional[ON]'],
                        ['at a nullable value', '@Nullable O map(@Nullable K k);', 'K.OFF', 'OFF'],
                        ['at the argument of a method',
                         'String map(K k); default String text(O o) { return "o=" + o; }', 'K.ON', 'o=ON'],
                ],
                ['classic', 'arrow'],
        ].combinations().collect { row, style -> [*row, style] }
    }

    def 'a method of the mapper with the name of a helper is not overridden'() {
        def mapper = '@Mapper public interface TheMapper {' +
                ' default String toO(K k) { return "mine"; }' +
                ' List<O> map(List<K> ks); }'

        expect:
        new MapperRunner({ sources -> PercolateCompiler.compileWith(['--release', '11'], *sources) })
                .run([mapper, *ENUMS], 'map', 'List.of(K.ON)') == '[ON]'
    }
}
