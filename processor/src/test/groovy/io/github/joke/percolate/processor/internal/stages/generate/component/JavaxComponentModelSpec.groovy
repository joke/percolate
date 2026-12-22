package io.github.joke.percolate.processor.internal.stages.generate.component

import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

@Tag('unit')
class JavaxComponentModelSpec extends Specification {

    @Subject
    JavaxComponentModel model = new JavaxComponentModel()

    def 'the javax model names its token and annotations'() {
        expect:
        verifyAll(model) {
            token() == 'javax'
            typeAnnotations()*.canonicalName() == ['javax.inject.Singleton']
            constructorAnnotations()*.canonicalName() == ['javax.inject.Inject']
            !createsUsedTypes()
        }
    }
}
