package io.github.joke.percolate.matrix

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Compilations.compile
import static io.github.joke.percolate.matrix.Compilations.errors
import static io.github.joke.percolate.matrix.Compilations.generated

/**
 * What an option or a branch becomes in a reverse is a part of a declaration that two supertypes make for one method.
 * Each row runs with both orders of the names of the supertypes, because the name must not decide.
 */
@Tag('integration')
class SharedReverseSpec extends Specification {

    private static final String DIFFERENT =
            'is declared by two supertypes with different mapping declarations. Declare the method in the mapper'

    private static final List<String> DATES = [
            'public record Event(java.time.LocalDate day) {}',
            'public record Dto(String text) {}',
    ]

    private static final List<String> ANIMALS = [
            'public sealed interface Animal permits Dog, Cat {}',
            'public record Dog(String name) implements Animal {}',
            'public record Cat(String name) implements Animal {}',
            'public interface AnimalDto {}',
            'public record DogDto(String name) implements AnimalDto {}',
            'public record CatDto(String name) implements AnimalDto {}',
    ]

    def 'different replacements of an option are a conflict: #first and #second'() {
        def found = errors(compile([], [
                '@Mapper public interface TheMapper extends Alpha, Beta { @Reverse Event back(Dto dto); }',
                link('Alpha', first),
                link('Beta', second)] + DATES))

        expect:
        found.size() == 1
        found.first().contains(DIFFERENT)

        where:
        first        | second
        'dd.MM.yyyy' | 'yyyy/MM/dd'
        'yyyy/MM/dd' | 'dd.MM.yyyy'
    }

    def 'an equal statement about the reverse of an option is used: #first and #second'() {
        def compilation = compile([], [
                "@Mapper public interface TheMapper extends ${first}, ${second} { @Reverse Event back(Dto dto); }"
                        .toString(),
                link('Alpha', 'dd.MM.yyyy'),
                link('Beta', 'dd.MM.yyyy')] + DATES)

        expect:
        errors(compilation) == []
        generated(compilation).contains('ofPattern("dd.MM.yyyy")')

        where:
        first   | second
        'Alpha' | 'Beta'
        'Beta'  | 'Alpha'
    }

    def 'a statement about a branch in one declaration only is a conflict: #first and #second'() {
        def found = errors(compile([], [
                '@Mapper public interface TheMapper extends Alpha, Beta { ' +
                        '@MapAll(source = "dog") DogDto dog(Dog dog); @MapAll(source = "cat") CatDto cat(Cat cat); }',
                subcase('Alpha', first),
                subcase('Beta', second)] + ANIMALS))

        expect:
        found.size() == 1
        found.first().contains(DIFFERENT)

        where:
        first     | second
        'DROPPED' | 'NONE'
        'NONE'    | 'DROPPED'
    }

    def 'an enum mapping in a generic supertype is a conflict: #generic is generic'() {
        def found = errors(compile([], [
                "@Mapper public interface TheMapper extends ${generic}<E, F>, ${concrete} { @Reverse E back(F f); }"
                        .toString(),
                "public interface ${generic}<S, T> { @MapEnum(source = \"A\", target = \"X\") T map(S s); }".toString(),
                "public interface ${concrete} { @MapEnum(source = \"A\", target = \"X\") F map(E s); }".toString(),
                'public enum E { A, B }',
                'public enum F { X, B }']))

        // Percolate continues with one of the declarations, so the @Reverse can give a second error.
        expect:
        found.any { it.contains(DIFFERENT) }

        where:
        generic | concrete
        'Alpha' | 'Beta'
        'Beta'  | 'Alpha'
    }

    def 'a declaration in the mapper solves the conflict of an enum mapping: #generic is generic'() {
        def compilation = compile([], [
                "@Mapper public interface TheMapper extends ${generic}<E, F>, ${concrete} { ".toString() +
                        '@Override @MapEnum(source = "A", target = "X") F map(E s); @Reverse E back(F f); }',
                "public interface ${generic}<S, T> { @MapEnum(source = \"A\", target = \"X\") T map(S s); }".toString(),
                "public interface ${concrete} { @MapEnum(source = \"A\", target = \"X\") F map(E s); }".toString(),
                'public enum E { A, B }',
                'public enum F { X, B }'])

        expect:
        errors(compilation) == []

        where:
        generic | concrete
        'Alpha' | 'Beta'
        'Beta'  | 'Alpha'
    }

    private static String link(final String name, final String reverseFormat) {
        "public interface ${name} { @io.github.joke.percolate.thirdparty.Link(target = \"text\", source = \"event.day\", " +
                "format = \"yyyy-MM-dd\", reverseFormat = \"${reverseFormat}\") Dto map(Event event); }"
    }

    private static String subcase(final String name, final String statement) {
        "public interface ${name} { @io.github.joke.percolate.thirdparty.Subcase(" +
                'sources = {Dog.class, Cat.class}, targets = {DogDto.class, CatDto.class}, ' +
                "reverse = io.github.joke.percolate.thirdparty.Subcase.Statement.${statement}) " +
                'AnimalDto map(Animal animal); }'
    }
}
