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
        [required, optional, extra]*.overloads == [[], [], []]
    }

    def 'a property can accept more types than its first one'() {
        def first = TypeUse.nonNull(Mock(TypeMirror))
        def second = TypeUse.nonNull(Mock(TypeMirror))

        when:
        def property = Property.optional('age', first).overloaded([second])

        then:
        0 * _

        expect:
        property.types() == [first, second]
        property.overloads == [second]
        property.as(second).type.is(second)
        property.as(second).name == 'age'
        property.as(second).overloads == []
        property.as(second) == Property.optional('age', second)
        property.as(second).hashCode() == Property.optional('age', second).hashCode()
        !property.as(second).mandatory
    }

    def 'a property keeps its declaration with other types'() {
        def type = TypeUse.nonNull(Mock(TypeMirror))
        Subject declared = Mock()

        when:
        def property = Property.required('id', type).at(declared)

        then:
        0 * _

        expect:
        Property.required('id', type).subject == Subjects.none()
        [property.subject, property.overloaded([type]).subject, property.as(type).subject] == [declared] * 3
        property == Property.required('id', type)
    }

    def 'a read and a step have no declaration until they are given one'() {
        def type = TypeUse.nonNull(Mock(TypeMirror))
        Subject declared = Mock()
        OperationCodegen codegen = Mock()
        def read = new Read('a()', 1, codegen, type)

        when:
        def placed = read.at(declared)

        then:
        0 * _

        expect:
        read.subject == Subjects.none()
        new Accessor.Step(type, 'a()', 1, codegen).subject == Subjects.none()
        [Property.optional('a', type).subject, Property.extra('a', type).subject] == [Subjects.none()] * 2
        placed.subject.is(declared)
        placed == read
        new Accessor.Step(type, 'a()', 1, codegen).at(declared) == new Accessor.Step(type, 'a()', 1, codegen)
    }
}
