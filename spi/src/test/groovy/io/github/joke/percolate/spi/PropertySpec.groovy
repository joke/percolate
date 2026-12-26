package io.github.joke.percolate.spi

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

@Tag('unit')
class PropertySpec extends Specification {

    def 'a property is required, optional or extra'() {
        def type = TypeUse.nonNull(Mock(TypeMirror))

        when:
        def required = Property.required('id', type)
        def optional = Property.optional('note', type)
        def extra = Property.extra('tag', type)

        then:
        0 * _

        expect:
        [required.name, required.type, required.mandatory, required.demanded] == ['id', type, true, true]
        [optional.name, optional.type, optional.mandatory, optional.demanded] == ['note', type, false, true]
        [extra.name, extra.type, extra.mandatory, extra.demanded] == ['tag', type, false, false]
    }
}
