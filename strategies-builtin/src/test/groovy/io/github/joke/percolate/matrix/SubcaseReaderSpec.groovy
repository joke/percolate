package io.github.joke.percolate.matrix

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Compilations.compile
import static io.github.joke.percolate.matrix.Compilations.errors
import static io.github.joke.percolate.matrix.Compilations.generated

/**
 * A reader of a third-party annotation, {@code @Subcase}, that declares branches with the key of {@code @MapSubtype}
 * has the same effect as {@code @MapSubtype}.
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

    def 'the branches of a third-party annotation have the effect of @MapSubtype'() {
        expect:
        source(SUBCASE + '(sources = {Dog.class, Cat.class}, targets = {DogDto.class, CatDto.class}) PetDto to(Pet pet); ') ==
                source('@MapSubtype(source = Dog.class, target = DogDto.class) ' +
                        '@MapSubtype(source = Cat.class, target = CatDto.class) PetDto to(Pet pet); ')
    }

    private static String source(final String method) {
        def mapper = "@Mapper public interface TheMapper { ${method}${ELEMENTS} }".toString()
        def compilation = compile([], [mapper] + TYPES)
        assert errors(compilation) == []
        generated(compilation)
    }
}
