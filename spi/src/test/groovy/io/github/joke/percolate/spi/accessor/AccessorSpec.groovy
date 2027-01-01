package io.github.joke.percolate.spi.accessor

import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/** The default of {@link Accessor}. */
@Tag('unit')
class AccessorSpec extends Specification {

    def 'by default an accessor lists no segment'() {
        ResolveCtx ctx = Mock()
        Accessor accessor = new Accessor() {
            @Override
            Stream<Read> accessors(final TypeUse parent, final String segment, final ResolveCtx c) {
                Stream.empty()
            }
        }

        when:
        def segments = accessor.segments(TypeUse.nonNull(Mock(TypeMirror)), ctx).toList()

        then:
        0 * _

        expect:
        segments.empty
    }
}
