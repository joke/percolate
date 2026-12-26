package io.github.joke.percolate.spi

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

@Tag('unit')
class PropertySpec extends Specification {

    def 'a property is required or optional'() {
        def type = TypeUse.nonNull(Mock(TypeMirror))

        when:
        def required = Property.required('id', type)
        def optional = Property.optional('note', type)

        then:
        0 * _

        expect:
        [required.name, required.type, required.mandatory] == ['id', type, true]
        [optional.name, optional.type, optional.mandatory] == ['note', type, false]
    }
}
