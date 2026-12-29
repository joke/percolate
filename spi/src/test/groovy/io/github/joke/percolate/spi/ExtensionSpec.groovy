package io.github.joke.percolate.spi

import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class ExtensionSpec extends Specification {

    def 'an extension reads no compiler option unless it declares one'() {
        Extension extension = new Extension() {}

        expect:
        extension.options().toList().empty
    }
}
