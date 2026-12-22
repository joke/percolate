package io.github.joke.percolate.processor.internal.stages.generate.component

import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

@Tag('unit')
class SpringComponentModelSpec extends Specification {

    @Subject
    SpringComponentModel model = new SpringComponentModel()

    def 'the spring model names its token and annotations'() {
        expect:
        verifyAll(model) {
            token() == 'spring'
            typeAnnotations()*.canonicalName() == ['org.springframework.stereotype.Component']
            constructorAnnotations()*.canonicalName() == []
            !createsUsedTypes()
        }
    }
}
