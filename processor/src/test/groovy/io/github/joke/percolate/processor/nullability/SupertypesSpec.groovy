package io.github.joke.percolate.processor.nullability

import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror
import javax.lang.model.util.Types

import static io.github.joke.percolate.spi.type.Modifiability.MODIFIABLE
import static io.github.joke.percolate.spi.type.Modifiability.UNMODIFIABLE
import static io.github.joke.percolate.spi.type.Modifiability.VIEW

/** {@link Supertypes}: the mark for modifiability of a type argument that stands for a type variable. */
@Tag('unit')
class SupertypesSpec extends Specification {

    NullabilityResolver resolver = Mock()
    TypeMirror type = Mock()
    Supertypes supertypes = new Supertypes(Mock(Types), resolver)

    def 'a #argument argument for a #declared variable that the annotation says is #annotated is #expected'() {
        def use = TypeUse.nonNull(type).withModifiability(argument)
        def variable = TypeUse.nonNull(type).withModifiability(declared)

        when:
        def result = supertypes.annotated(use, variable)

        then:
        1 * resolver.annotatedNullness(type) >> Optional.empty()
        1 * resolver.annotatedModifiability(type) >> Optional.ofNullable(annotated)
        0 * _

        expect:
        result.modifiability == expected

        where:
        argument     | declared     | annotated  | expected
        UNMODIFIABLE | MODIFIABLE   | null       | UNMODIFIABLE
        MODIFIABLE   | UNMODIFIABLE | null       | UNMODIFIABLE
        VIEW         | UNMODIFIABLE | null       | UNMODIFIABLE
        UNMODIFIABLE | MODIFIABLE   | MODIFIABLE | MODIFIABLE
        MODIFIABLE   | MODIFIABLE   | VIEW       | VIEW
    }
}
