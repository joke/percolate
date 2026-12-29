package io.github.joke.percolate.using

import io.github.joke.percolate.test.MapperRunner
import spock.lang.Specification
import spock.lang.Tag

/** The method that {@code using} selects decides the type of an overloaded setter. */
@Tag('integration')
class OverloadedSetterSpec extends Specification {

    private static final String PET = 'public class Pet {}'
    private static final String DUCK = 'public class Duck extends Pet {}'
    private static final String SRC = 'public class Src { public Duck getPet() { return new Duck(); } }'
    private static final String BEAN = 'public class Bean { String out = "-"; ' +
            'public void setV(String v) { out = "string " + v; } public void setV(Integer v) { out = "integer " + v; } ' +
            'public String toString() { return out; } }'

    static String mapper(final String body) {
        '@Mapper public interface TheMapper { @Map(target = "v", source = "s.pet", using = "map") Bean convert(Src s); ' +
                body + ' }'
    }

    def 'the setter takes the result of the selected method only: #cause'() {
        expect:
        new MapperRunner().run([mapper(methods), PET, DUCK, SRC, BEAN], 'convert', 'new Src()') == 'integer 2'

        where:
        cause                            | methods
        'an overload for the supertype'  | 'default String map(Pet pet) { return "pet"; } ' +
                'default Integer map(Duck duck) { return 2; }'
        'an ambient parameter that does' | 'default Integer map(Duck duck) { return 2; } ' +
                'default String map(Integer n, @io.github.joke.percolate.Ambient Object s) { return "n"; }'
    }
}
