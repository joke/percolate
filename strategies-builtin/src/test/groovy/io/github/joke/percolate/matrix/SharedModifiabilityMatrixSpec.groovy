package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.MapperRunner
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Compilations.compile
import static io.github.joke.percolate.matrix.Compilations.errors
import static io.github.joke.percolate.matrix.Compilations.generated

/**
 * The marks for modifiability of the two declarations that two supertypes make for one method. Each row with a
 * difference runs with both orders of the names of the supertypes, because the name must not decide.
 */
@Tag('integration')
class SharedModifiabilityMatrixSpec extends Specification {

    private static final String DIFFERENT = 'is declared by two supertypes with different marks for modifiability, ' +
            'such as @Unmodifiable. Declare the method in the mapper'

    private static final List<String> MARKS = ['Unmodifiable', 'Immutable', 'Modifiable'].collect {
        '@java.lang.annotation.Target({java.lang.annotation.ElementType.TYPE_USE}) ' +
                "public @interface ${it} {}"
    }

    private static final String NAMED = 'public class Named { private final String name; ' +
            'public Named(String name) { this.name = name; } public String getName() { return name; } }'

    def 'a different mark #place is a conflict: swapped #swapped'() {
        def found = errors(compile([], [
                '@Mapper public interface TheMapper extends Alpha, Beta {}',
                "public interface Alpha { ${one}; }".toString(),
                "public interface Beta { ${other}; }".toString(),
                NAMED] + MARKS))

        expect:
        found.size() == 1
        found.first().contains(DIFFERENT)

        where:
        place | marked | plain
        'at the result' |
                '@Unmodifiable List<String> map(List<String> a)' |
                'List<String> map(List<String> a)'
        'at a parameter' |
                '@Unmodifiable List<String> map(@Unmodifiable List<String> a)' |
                '@Unmodifiable List<String> map(List<String> a)'
        'at a part' |
                'List<@Unmodifiable List<String>> map(List<List<String>> a)' |
                'List<List<String>> map(List<List<String>> a)'
        'at a result type below another' |
                '@Unmodifiable List<String> map(List<String> a)' |
                'Collection<String> map(List<String> a)'
        'at a bean' |
                '@Unmodifiable Named map(Named a)' |
                'Named map(Named a)'

        combined:
        swapped << [false, true]

        one = swapped ? plain : marked
        other = swapped ? marked : plain
    }

    def 'a mark from a type argument is a conflict: #generic is generic'() {
        def found = errors(compile([], [
                ("@Mapper public interface TheMapper extends ${generic}<java.util.@Unmodifiable List<String>>, " +
                        "${concrete} {}").toString(),
                "public interface ${generic}<T> { T map(List<String> a); }".toString(),
                "public interface ${concrete} { List<String> map(List<String> a); }".toString()] + MARKS))

        expect:
        found.size() == 1
        found.first().contains(DIFFERENT)

        where:
        generic | concrete
        'Alpha' | 'Beta'
        'Beta'  | 'Alpha'
    }

    def 'marks that say the same are no conflict: #first and #second'() {
        expect:
        change([
                "@Mapper public interface TheMapper extends Alpha, Beta { ${changing()} }".toString(),
                "public interface Alpha { ${first} List<String> map(List<String> a); }".toString(),
                "public interface Beta { ${second} List<String> map(List<String> a); }".toString()]) == outcome

        where:
        first           | second          | outcome
        '@Unmodifiable' | '@Immutable'    | 'refused'
        '@Immutable'    | '@Unmodifiable' | 'refused'
        '@Modifiable'   | ''              | 'accepted'
        ''              | '@Modifiable'   | 'accepted'
    }

    def 'a declaration in the mapper solves the conflict: #first and #second'() {
        expect:
        change([
                ("@Mapper public interface TheMapper extends ${first}, ${second} { " +
                        "@Override @Unmodifiable List<String> map(List<String> a); ${changing()} }").toString(),
                'public interface Alpha { @Unmodifiable List<String> map(List<String> a); }',
                'public interface Beta { List<String> map(List<String> a); }']) == 'refused'

        where:
        first   | second
        'Alpha' | 'Beta'
        'Beta'  | 'Alpha'
    }

    def 'an interface that declares a method again has the only declaration'() {
        expect:
        change([
                "@Mapper public interface TheMapper extends Beta { ${changing()} }".toString(),
                'public interface Alpha { List<String> map(List<String> a); }',
                'public interface Beta extends Alpha { @Override @Unmodifiable List<String> map(List<String> a); }']) ==
                'refused'
    }

    // A mark selects no method, so the used type has one candidate.
    def 'different marks in two supertypes of a used type are no conflict: #first and #second'() {
        def compilation = compile(['-Apercolate.component.model=jakarta'], [
                '@Mapper(uses = Service.class) public interface TheMapper { ' +
                        '@Map(target = "titles", source = "source.titles") Dto map(Source source); }',
                'public interface Service extends Alpha, Beta {}',
                "public interface Alpha { Box box(${first} List<String> titles); }".toString(),
                "public interface Beta { Box box(${second} List<String> titles); }".toString(),
                'public record Box(int size) {}',
                'public record Source(List<String> titles) {}',
                'public record Dto(Box titles) {}'] + MARKS)

        expect:
        errors(compilation) == []
        generated(compilation).contains('.box(')

        where:
        first           | second
        '@Unmodifiable' | ''
        ''              | '@Unmodifiable'
    }

    private static String changing() {
        'default String change() { List<String> result = map(new ArrayList<>(List.of("x"))); ' +
                'try { result.add("y"); return "accepted"; } ' +
                'catch (UnsupportedOperationException e) { return "refused"; } }'
    }

    private static String change(final List<String> declarations) {
        new MapperRunner().run(declarations + MARKS, 'change', '')
    }
}
