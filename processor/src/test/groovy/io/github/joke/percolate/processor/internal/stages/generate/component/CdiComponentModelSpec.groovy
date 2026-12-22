package io.github.joke.percolate.processor.internal.stages.generate.component

import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

@Tag('unit')
class CdiComponentModelSpec extends Specification {

    @Subject
    CdiComponentModel model = new CdiComponentModel()

    def 'the cdi model names its token and annotations'() {
        expect:
        verifyAll(model) {
            token() == 'cdi'
            typeAnnotations()*.canonicalName() == ['jakarta.enterprise.context.Dependent']
            constructorAnnotations()*.canonicalName() == ['jakarta.inject.Inject']
            !createsUsedTypes()
        }
    }
}
