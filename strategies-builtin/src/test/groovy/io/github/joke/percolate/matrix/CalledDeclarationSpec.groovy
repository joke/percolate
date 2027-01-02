package io.github.joke.percolate.matrix

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Compilations.compile
import static io.github.joke.percolate.matrix.Compilations.errors
import static io.github.joke.percolate.matrix.Compilations.generated

/**
 * The annotations at the parameters of a method that percolate calls and that a type inherits two times. Each row with
 * a difference runs with both orders of the names of the supertypes, because the name must not decide.
 */
@Tag('integration')
class CalledDeclarationSpec extends Specification {

    private static final String USED = '@Mapper(uses = Service.class) public interface TheMapper { ' +
            '@Map(target = "name", source = "source.name") Dto map(Source source); }'

    private static final List<String> TYPES = [
            'public record Box(String value) {}',
            'public record Source(String name) {}',
            'public record Dto(String name) {}']

    private static final String DIFFERENT = "'box(java.lang.String,java.lang.Integer)' is declared by two " +
            'supertypes of m.Service with different mapping declarations. Declare the method in m.Service'

    def 'a used type with #first in #type and #second in #other is refused'() {
        expect:
        errors(usedType(type, first, other, second)) == [DIFFERENT]

        where:
        type    | other   | first                           | second
        'Alpha' | 'Beta'  | '@Ambient Integer k'            | 'Integer k'
        'Beta'  | 'Alpha' | '@Ambient Integer k'            | 'Integer k'
        'Alpha' | 'Beta'  | '@Ambient("a") Integer k'       | '@Ambient("b") Integer k'
        'Beta'  | 'Alpha' | '@Ambient("a") Integer k'       | '@Ambient("b") Integer k'
        'Alpha' | 'Beta'  | '@Ambient Integer a'            | '@Ambient Integer b'
        'Beta'  | 'Alpha' | '@Ambient Integer a'            | '@Ambient Integer b'
    }

    def 'a used type with @OnlyByName in #type only is refused'() {
        expect:
        errors(declared([
                USED,
                "public interface Service extends ${type}, ${other} {}".toString(),
                "public interface ${type} { @OnlyByName Box box(String s, Integer k); }".toString(),
                "public interface ${other} { Box box(String s, Integer k); }".toString()])) == [DIFFERENT]

        where:
        type    | other
        'Alpha' | 'Beta'
        'Beta'  | 'Alpha'
    }

    def 'equal annotations give the parameter its ambient value: #type before #other'() {
        def compilation = declared([
                '@Mapper(uses = Service.class) public interface TheMapper { ' +
                        '@Map(target = "box", source = "source.name", using = "box") ' +
                        'Out map(Source source, @Ambient("a") Integer amount); }',
                "public interface Service extends ${type}, ${other} {}".toString(),
                "public interface ${type} { Box box(String s, @Ambient(\"a\") Integer x); }".toString(),
                "public interface ${other} { Box box(String s, @Ambient(\"a\") Integer y); }".toString(),
                'public record Out(Box box) {}'])

        expect:
        errors(compilation) == []
        generated(compilation).replaceAll(/\s/, '').contains('.box(name,amount)')

        where:
        type    | other
        'Alpha' | 'Beta'
        'Beta'  | 'Alpha'
    }

    def 'the declaration of the used type itself decides'() {
        def compilation = declared([
                USED,
                'public interface Service extends Alpha, Beta { ' +
                        '@Override Box box(String s, @Ambient Integer k); }',
                'public interface Alpha { Box box(String s, @Ambient("a") Integer k); }',
                'public interface Beta { Box box(String s, Integer k); }'])

        expect:
        errors(compilation) == []
    }

    def 'an abstract method of the mapper has one error'() {
        def compilation = declared([
                '@Mapper public interface TheMapper extends Alpha, Beta {}',
                'public interface Alpha { Box box(String value, @Ambient Integer k); }',
                'public interface Beta { Box box(String value, Integer k); }'])

        expect:
        errors(compilation) == ["'box(java.lang.String,java.lang.Integer)' is declared by two supertypes with " +
                'different mapping declarations. Declare the method in the mapper']
    }

    def 'a method of the mapper with a body in #type is refused'() {
        def compilation = declared([
                "@Mapper public abstract class TheMapper extends ${type} implements ${other} { ".toString() +
                        '@Map(target = "name", source = "source.name") public abstract Dto map(Source source); }',
                "public class ${type} { public Box box(String s, @Ambient Integer k) { return null; } }".toString(),
                "public interface ${other} { Box box(String s, Integer k); }".toString()])

        expect:
        errors(compilation) == [DIFFERENT.replace('m.Service', 'm.TheMapper')]

        where:
        type    | other
        'Alpha' | 'Beta'
        'Beta'  | 'Alpha'
    }

    def 'each used type that inherits the method has its own error'() {
        def compilation = declared([
                '@Mapper(uses = { First.class, Second.class }) public interface TheMapper { ' +
                        '@Map(target = "name", source = "source.name") Dto map(Source source); }',
                'public interface First extends Alpha, Beta {}',
                'public interface Second extends Alpha, Beta {}',
                'public interface Alpha { Box box(String s, @Ambient Integer k); }',
                'public interface Beta { Box box(String s, Integer k); }'])

        expect:
        errors(compilation).sort() == ['First', 'Second'].collect { DIFFERENT.replace('Service', it) }
    }

    def 'one different declaration of three is one error'() {
        def compilation = declared([
                USED,
                'public interface Service extends Alpha, Beta, Gamma {}',
                'public interface Alpha { Box box(String s, Integer k); }',
                'public interface Beta { Box box(String s, Integer k); }',
                'public interface Gamma { Box box(String s, @Ambient Integer k); }'])

        expect:
        errors(compilation) == [DIFFERENT]
    }

    private static usedType(final String type, final String first, final String other, final String second) {
        declared([
                USED,
                "public interface Service extends ${type}, ${other} {}".toString(),
                "public interface ${type} { Box box(String s, ${first}); }".toString(),
                "public interface ${other} { Box box(String s, ${second}); }".toString()])
    }

    private static declared(final List<String> declarations) {
        compile(['-Apercolate.component.model=jakarta'], declarations + TYPES)
    }
}
