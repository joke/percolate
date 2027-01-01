package io.github.joke.percolate.spi.construction

import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.conversion.Rule
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

@Tag('unit')
class ShapeSpec extends Specification {

    def 'a form has its order, a copy of its properties and the rule for the supplied properties'() {
        def property = Property.optional('name', TypeUse.nonNull(Mock(TypeMirror)))
        def properties = [property]
        def rule = Rule.of(Rule.Kind.BUILD, 'x', 1, Mock(Codegen), [])

        when:
        def shape = Shape.of(Shape.BUILDER, properties) { supplied -> rule }
        properties.clear()

        then:
        0 * _

        expect:
        verifyAll(shape) {
            order == 100
            it.properties == [property]
            it.rule([property]).is(rule)
            refusal.empty
        }
    }

    def 'a refused form has its reason, and no rule can be taken from it'() {
        def shape = Shape.refused(Shape.CONSTRUCTOR, 'two constructors')

        when:
        shape.rule([])

        then:
        def error = thrown(NullPointerException)
        0 * _

        expect:
        error.message == 'two constructors'
        shape.order == 300
        shape.properties.empty
        shape.refusal == Optional.of('two constructors')
    }

    def 'two forms with the same content are equal'() {
        expect:
        Shape.refused(1, 'x') == Shape.refused(1, 'x')
        Shape.refused(1, 'x') != Shape.refused(2, 'x')
    }
}
