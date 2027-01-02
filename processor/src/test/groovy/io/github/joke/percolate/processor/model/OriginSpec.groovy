package io.github.joke.percolate.processor.model

import io.github.joke.percolate.spi.method.MethodCandidate
import io.github.joke.percolate.spi.method.ThisReceiver
import spock.lang.Specification
import spock.lang.Tag

/**
 * Where a called method comes from.
 */
@Tag('unit')
class OriginSpec extends Specification {

    def 'the position of a method is that of its used type, or 0 for the mapper itself'() {
        expect:
        Origin.of(new MethodCandidate(null, ThisReceiver.INSTANCE, [], null, Optional.empty())).position() == 0
        Origin.of(new MethodCandidate(null, new FieldReceiver('texts', 2), [], null, Optional.empty())).position() == 2
    }
}
