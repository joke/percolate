package io.github.joke.percolate.processor.internal.stages.generate.component

import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

@Tag('unit')
class JakartaComponentModelSpec extends Specification {

    @Subject
    JakartaComponentModel model = new JakartaComponentModel()

    def 'the jakarta model names its token and annotations'() {
        expect:
        verifyAll(model) {
            token() == 'jakarta'
            typeAnnotations()*.canonicalName() == ['jakarta.inject.Singleton']
            constructorAnnotations()*.canonicalName() == ['jakarta.inject.Inject']
            !createsUsedTypes()
        }
    }
}
