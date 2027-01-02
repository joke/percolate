package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Compilations.compile
import static io.github.joke.percolate.matrix.Compilations.errors
import static io.github.joke.percolate.matrix.Compilations.generated

/**
 * The names of the parameters of a method that percolate calls and that a type inherits two times. Each row with a
 * difference runs with both orders of the names of the supertypes, because the name must not decide.
 */
@Tag('integration')
class CalledNameSpec extends Specification {

    private static final String BY_NAME = '@Mapper(uses = Service.class) public interface TheMapper { ' +
            '@Map(target = "box", using = "box") Dto map(String width, String height); }'

    private static final List<String> TYPES = [
            'public record Box(String value) {}',
            'public record Source(String name) {}',
            'public record Dto(Box box) {}']

    private static final String DIFFERENT = "the parameters of 'box(java.lang.String,java.lang.String)' have " +
            'different names in m.Alpha and m.Beta. Declare the method in '

    def 'a call by name is refused: #type has (#first), #other has (#second)'() {
        def found = errors(usedType(BY_NAME, type, first, other, second))

        expect:
        found.size() == 1
        found.first().contains(DIFFERENT + 'm.Service')

        where:
        type    | other   | first                          | second
        'Alpha' | 'Beta'  | 'String width, String height'  | 'String height, String width'
        'Beta'  | 'Alpha' | 'String width, String height'  | 'String height, String width'
        'Alpha' | 'Beta'  | 'String width, String height'  | 'String x, String y'
        'Beta'  | 'Alpha' | 'String width, String height'  | 'String x, String y'
    }

    def 'a call with a source does not use the names: #type before #other'() {
        def compilation = usedType(
                '@Mapper(uses = Service.class) public interface TheMapper { ' +
                        '@Map(target = "box", source = "source.name", using = "box") Dto map(Source source); }',
                type, 'String a', other, 'String b')

        expect:
        errors(compilation) == []
        generated(compilation).contains('.box(')

        where:
        type    | other
        'Alpha' | 'Beta'
        'Beta'  | 'Alpha'
    }

    def 'a call because of the types does not use the names: #type before #other'() {
        def compilation = usedType(
                '@Mapper(uses = Service.class) public interface TheMapper { ' +
                        '@Map(target = "box", source = "source.name") Dto map(Source source); }',
                type, 'String a', other, 'String b')

        expect:
        errors(compilation) == []
        generated(compilation).contains('.box(')

        where:
        type    | other
        'Alpha' | 'Beta'
        'Beta'  | 'Alpha'
    }

    def 'a call by name of a method of the mapper in class #type and interface #other is refused'() {
        def found = errors(declared([
                "@Mapper public abstract class TheMapper extends ${type} implements ${other} { ".toString() +
                        '@Map(target = "box", using = "box") public abstract Dto map(String width, String height); }',
                ("public class ${type} { public Box box(String width, String height) " +
                        '{ return new Box(width); } }').toString(),
                "public interface ${other} { Box box(String height, String width); }".toString()]))

        expect:
        found.size() == 1
        found.first().contains(DIFFERENT + 'm.TheMapper')

        where:
        type    | other
        'Alpha' | 'Beta'
        'Beta'  | 'Alpha'
    }

    def 'a method with one parameter proposes a source: #type before #other'() {
        def found = errors(usedType(
                '@Mapper(uses = Service.class) public interface TheMapper { ' +
                        '@Map(target = "box", using = "box") Dto map(String width); }',
                type, 'String a', other, 'String b'))

        expect:
        found.size() == 1
        found.first().contains("the parameters of 'box(java.lang.String)' have different names in m.Alpha and m.Beta")
        found.first().contains('Declare source = "width" in @Map')

        where:
        type    | other
        'Alpha' | 'Beta'
        'Beta'  | 'Alpha'
    }

    def 'the declaration of the used type itself gives the names'() {
        def compilation = declared([
                BY_NAME,
                'public interface Service extends Alpha, Beta { @Override Box box(String width, String height); }',
                'public interface Alpha { Box box(String width, String height); }',
                'public interface Beta { Box box(String height, String width); }'])

        expect:
        errors(compilation) == []
        generated(compilation).replaceAll(/\s/, '').contains('.box(width,height)')
    }

    def 'a different overload stays a candidate: #type before #other'() {
        def compilation = declared([
                BY_NAME,
                "public interface Service extends ${type}, ${other} { Box box(Object width, Object height); }"
                        .toString(),
                "public interface ${type} { Box box(String width, String height); }".toString(),
                "public interface ${other} { Box box(String height, String width); }".toString()])

        expect:
        errors(compilation) == []
        generated(compilation).replaceAll(/\s/, '').contains('.box(width,height)')

        where:
        type    | other
        'Alpha' | 'Beta'
        'Beta'  | 'Alpha'
    }

    def 'a written key that is the name of its parameter works beside different names: #type before #other'() {
        def compilation = usedType(
                '@Mapper(uses = Service.class) public interface TheMapper { ' +
                        '@Map(target = "box", source = "source.name", using = "box") ' +
                        'Dto map(Source source, @Ambient("k") Integer amount); }',
                type, 'String a, @Ambient("k") Integer k', other, 'String b, @Ambient("k") Integer k')

        expect:
        errors(compilation) == []
        generated(compilation).replaceAll(/\s/, '').contains('.box(name,amount)')

        where:
        type    | other
        'Alpha' | 'Beta'
        'Beta'  | 'Alpha'
    }

    def 'one declaration from a class file without parameter names refuses a call by name: #source is the source'() {
        def library = [PercolateCompiler.source(
                "m.${compiled}", "package m; public interface ${compiled} { String box(String width, String height); }")]
        def sources = [
                PercolateCompiler.source(
                        "m.${source}",
                        "package m; public interface ${source} { String box(String width, String height); }"),
                PercolateCompiler.source(
                        'm.Service', "package m; public interface Service extends ${source}, ${compiled} {}"),
                PercolateCompiler.source(
                        'm.Dto', 'package m; public class Dto { public void setBox(String box) {} }'),
                PercolateCompiler.source(
                        'm.TheMapper',
                        'package m; import io.github.joke.percolate.*; @Mapper(uses = Service.class) ' +
                                'public interface TheMapper { ' +
                                '@Map(target = "box", using = "box") Dto map(String width, String height); }')]
        def found = errors(PercolateCompiler.compileAgainst([], library, sources))

        expect:
        found.size() == 1
        found.first().contains("the class file of m.${compiled} does not contain the parameter names")

        where:
        source  | compiled
        'Alpha' | 'Beta'
        'Beta'  | 'Alpha'
    }

    def 'a call by name names each used type that inherits the method'() {
        def compilation = declared([
                '@Mapper(uses = { First.class, Second.class }) public interface TheMapper { ' +
                        '@Map(target = "box", using = "box") Dto map(String width, String height); }',
                'public interface First extends Alpha, Beta {}',
                'public interface Second extends Alpha, Beta {}',
                'public interface Alpha { Box box(String width, String height); }',
                'public interface Beta { Box box(String height, String width); }'])
        def found = compilation.errors()*.getMessage(Locale.ROOT)

        expect:
        found.size() == 1
        found.first().contains(DIFFERENT + 'm.First')
        found.first().contains(DIFFERENT + 'm.Second')
    }

    private static usedType(
            final String mapper, final String type, final String first, final String other, final String second) {
        declared([
                mapper,
                "public interface Service extends ${type}, ${other} {}".toString(),
                "public interface ${type} { Box box(${first}); }".toString(),
                "public interface ${other} { Box box(${second}); }".toString()])
    }

    private static declared(final List<String> declarations) {
        compile(['-Apercolate.component.model=jakarta'], declarations + TYPES)
    }
}
