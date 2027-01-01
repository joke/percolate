package io.github.joke.percolate.spi.construction

import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/** The default of {@link Construction}. */
@Tag('unit')
class ConstructionSpec extends Specification {

    def 'by default a form says nothing about a type that does not have it'() {
        ResolveCtx ctx = Mock()
        Construction construction = new Construction() {
            @Override
            Stream<Shape> constructions(final TypeUse target, final ResolveCtx c) {
                Stream.empty()
            }
        }

        when:
        def reason = construction.unavailable(TypeUse.nonNull(Mock(TypeMirror)), ctx)

        then:
        0 * _

        expect:
        reason == Optional.empty()
    }
}
