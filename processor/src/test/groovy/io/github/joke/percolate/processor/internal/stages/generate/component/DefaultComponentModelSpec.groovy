package io.github.joke.percolate.processor.internal.stages.generate.component

import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

@Tag('unit')
class DefaultComponentModelSpec extends Specification {

    @Subject
    DefaultComponentModel model = new DefaultComponentModel()

    def 'the default model names its token and annotations'() {
        expect:
        verifyAll(model) {
            token() == 'default'
            typeAnnotations()*.canonicalName() == []
            constructorAnnotations()*.canonicalName() == []
            createsUsedTypes()
        }
    }
}
