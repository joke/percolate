package io.github.joke.percolate.matrix

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Compilations.compile
import static io.github.joke.percolate.matrix.Compilations.errors
import static io.github.joke.percolate.matrix.Compilations.generated

/**
 * A reader of a third-party annotation, {@code @Subcase}, that declares branches with the key of {@code @MapSubtype}
 * has the same effect as {@code @MapSubtype}. It also states what each branch becomes in a reverse.
 */
@Tag('integration')
class SubcaseReaderSpec extends Specification {

    private static final List<String> TYPES = [
            'public sealed interface Pet permits Dog, Cat {}',
            'public record Dog(String name) implements Pet {}',
            'public record Cat(String name) implements Pet {}',
            'public interface PetDto {}',
            'public record DogDto(String name) implements PetDto {}',
            'public record CatDto(String name) implements PetDto {}',
    ]

    private static final String ELEMENTS = '@MapAll(source = "dog") DogDto dog(Dog dog); ' +
            '@MapAll(source = "cat") CatDto cat(Cat cat);'

    private static final String SUBCASE = '@io.github.joke.percolate.thirdparty.Subcase'

    // The first method covers the dog and the cat. The reverse can also get a fish, which is for its own branch.
    private static final List<String> ANIMALS = [
            'public sealed interface Animal permits Dog, Cat {}',
            'public record Dog(String name) implements Animal {}',
            'public record Cat(String name) implements Animal {}',
            'public sealed interface AnimalDto permits DogDto, CatDto, FishDto {}',
            'public record DogDto(String name) implements AnimalDto {}',
            'public record CatDto(String name) implements AnimalDto {}',
            'public record FishDto(String name) implements AnimalDto {}',
    ]

    private static final String BOTH_ELEMENTS = '@MapAll(source = "dog") DogDto dog(Dog dog); ' +
            '@MapAll(source = "cat") CatDto cat(Cat cat); ' +
            '@MapAll(source = "dto") Dog dogBack(DogDto dto); @MapAll(source = "dto") Cat catBack(CatDto dto); ' +
            '@MapAll(source = "dto") Cat fishBack(FishDto dto); '

    private static final String OWN_FISH = '@MapSubtype(source = FishDto.class, target = Cat.class) '

    private static final String OWN_DOG_AND_CAT = '@MapSubtype(source = DogDto.class, target = Dog.class) ' +
            '@MapSubtype(source = CatDto.class, target = Cat.class) '

    def 'the branches of a third-party annotation have the effect of @MapSubtype'() {
        expect:
        source(SUBCASE + '(sources = {Dog.class, Cat.class}, targets = {DogDto.class, CatDto.class}) PetDto to(Pet pet); ') ==
                source('@MapSubtype(source = Dog.class, target = DogDto.class) ' +
                        '@MapSubtype(source = Cat.class, target = CatDto.class) PetDto to(Pet pet); ')
    }

    def 'a replaced branch is a branch of the reverse, after its own branches'() {
        expect:
        reversed('REPLACED', OWN_FISH + '@Reverse("to")') == handWritten(OWN_FISH + OWN_DOG_AND_CAT)
    }

    def 'a dropped branch gives no branch and no error'() {
        expect:
        reversed('DROPPED', OWN_FISH + OWN_DOG_AND_CAT + '@Reverse("to")') ==
                handWritten(OWN_FISH + OWN_DOG_AND_CAT)
    }

    def 'a refused branch is an error with the reason, at the declaration of the reverse'() {
        def compilation = compile([], declarations(
                'reverse = Subcase.Statement.REFUSED, reason = "a dog stays a dog"', '@Reverse("to")'))

        expect:
        errors(compilation).size() == 1
        errors(compilation).first().contains("a branch of 'to(m.Animal)' has no reverse: a dog stays a dog")
        compilation.errors().first().with {
            source.getCharContent(false).toString().substring(position as int).startsWith('@Reverse')
        }
    }

    def 'an error of a replaced branch stands at the declaration of the reverse'() {
        def compilation = compile([], declarations(
                'reverse = Subcase.Statement.REPLACED',
                OWN_FISH + '@MapSubtype(source = DogDto.class, target = Dog.class) @Reverse("to")'))

        expect:
        errors(compilation).size() == 1
        errors(compilation).first().contains('@MapSubtype declares the source m.DogDto two times')
        compilation.errors().first().with {
            source.getCharContent(false).toString().substring(position as int).startsWith('@Reverse')
        }
    }

    def 'three branches with the same reason give one error'() {
        def found = errors(compile([], [
                mapper(SUBCASE + '(sources = {Dog.class, Cat.class, Cow.class}, ' +
                        'targets = {DogDto.class, CatDto.class, CowDto.class}, ' +
                        'reverse = io.github.joke.percolate.thirdparty.Subcase.Statement.REFUSED, ' +
                        'reason = "lost") AnimalDto to(Animal animal); ' +
                        '@MapAll(source = "dog") DogDto dog(Dog dog); @MapAll(source = "cat") CatDto cat(Cat cat); ' +
                        '@MapAll(source = "cow") CowDto cow(Cow cow); @Reverse("to") Animal map(AnimalDto dto);'),
                'public sealed interface Animal permits Dog, Cat, Cow {}',
                'public record Dog(String name) implements Animal {}',
                'public record Cat(String name) implements Animal {}',
                'public record Cow(String name) implements Animal {}',
                'public interface AnimalDto {}',
                'public record DogDto(String name) implements AnimalDto {}',
                'public record CatDto(String name) implements AnimalDto {}',
                'public record CowDto(String name) implements AnimalDto {}']))

        expect:
        found.size() == 1
        found.first().contains("a branch of 'to(m.Animal)' has no reverse: lost")
    }

    def 'a branch without a statement is an error that names no annotation'() {
        def found = errors(compile([], declarations('reverse = Subcase.Statement.NONE', '@Reverse("to")')))

        expect:
        found.size() == 1
        found.first().contains("a branch of 'to(m.Animal)' has no reverse. Declare the mapping of this method itself")
        !found.first().contains('@MapSubtype')
        !found.first().contains('@Subcase')
    }

    // The mapper with a first method whose branches have this statement, and a reverse with this declaration.
    private static List<String> declarations(final String statement, final String reverse) {
        def stated = statement.replace('Subcase.', 'io.github.joke.percolate.thirdparty.Subcase.')
        [mapper(first(", ${stated}") + BOTH_ELEMENTS + reverse + ' Animal map(AnimalDto dto);')] + ANIMALS
    }

    private static String first(final String statement) {
        SUBCASE + "(sources = {Dog.class, Cat.class}, targets = {DogDto.class, CatDto.class}${statement}) " +
                'AnimalDto to(Animal pet); '
    }

    private static String reversed(final String statement, final String reverse) {
        generatedFrom(declarations("reverse = Subcase.Statement.${statement}", reverse))
    }

    private static String handWritten(final String branches) {
        generatedFrom([mapper(first('') + BOTH_ELEMENTS + branches + 'Animal map(AnimalDto dto);')] + ANIMALS)
    }

    private static String mapper(final String methods) {
        "@Mapper public interface TheMapper { ${methods} }".toString()
    }

    private static String generatedFrom(final List<String> declarations) {
        def compilation = compile([], declarations)
        assert errors(compilation) == []
        generated(compilation)
    }

    private static String source(final String method) {
        def mapper = "@Mapper public interface TheMapper { ${method}${ELEMENTS} }".toString()
        def compilation = compile([], [mapper] + TYPES)
        assert errors(compilation) == []
        generated(compilation)
    }
}
