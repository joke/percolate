package io.github.joke.percolate.matrix

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.matrix.Compilations.compile
import static io.github.joke.percolate.matrix.Compilations.errors
import static io.github.joke.percolate.matrix.Compilations.generated

/** One generic method that two used types inherit with different type arguments. */
@Tag('integration')
class SharedGenericMethodMatrixSpec extends Specification {

    def 'each used type takes the types of its own type arguments: #first, #second'() {
        def compilation = compile(['-Apercolate.component.model=jakarta'], [
                "@Mapper(uses = {${first}.class, ${second}.class}) public interface TheMapper { ".toString() +
                        '@Map(target = "box", source = "source.number") ' +
                        '@Map(target = "bag", source = "source.total") ' +
                        'Dto map(Source source); }',
                'public interface Base<S, T> { T conv(S value); }',
                'public interface First extends Base<Integer, Box> {}',
                'public interface Second extends Base<Long, Bag> {}',
                'public record Box(String name, int size) {}',
                'public record Bag(String name, int size) {}',
                'public record Source(Integer number, Long total) {}',
                'public record Dto(Box box, Bag bag) {}'])

        expect:
        errors(compilation) == []
        generated(compilation).contains('first.conv(source.number())')
        generated(compilation).contains('second.conv(source.total())')

        where:
        first    | second
        'First'  | 'Second'
        'Second' | 'First'
    }
}
