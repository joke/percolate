package io.github.joke.percolate.spi

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

@Tag('unit')
class PortSpec extends Specification {

    TypeMirror type = Mock()

    def 'the selector set is exactly the two closed selectors, in declaration order'() {
        when:
        def selectors = Port.Selector.values().toList()

        then:
        0 * _

        expect:
        selectors == [Port.Selector.BY_TYPE, Port.Selector.BY_NAME]
    }

    def 'the on-miss set is exactly the three closed rules, in declaration order'() {
        when:
        def onMisses = Port.OnMiss.values().toList()

        then:
        0 * _

        expect:
        onMisses == [Port.OnMiss.DECLINE, Port.OnMiss.MINT, Port.OnMiss.REQUIRE]
    }

    def 'a plain concrete port carries its name/type/nullness, no template, defaults to BY_TYPE/MINT, not a sub-target, no binding name'() {
        when:
        def port = new Port('value', type, Nullability.NON_NULL)

        then:
        0 * _

        expect:
        port.name == 'value'
        port.type.is(type)
        port.nullness == Nullability.NON_NULL
        port.template == null
        !port.subTarget
        port.selector == Port.Selector.BY_TYPE
        port.onMiss == Port.OnMiss.MINT
        port.bindingName == ''
    }

    def 'a template port carries the given PortType template, defaults to BY_TYPE/MINT, no binding name'() {
        def template = PortType.variable(0)

        when:
        def port = new Port('value', type, Nullability.NON_NULL, template)

        then:
        0 * _

        expect:
        port.name == 'value'
        port.type.is(type)
        port.nullness == Nullability.NON_NULL
        port.template.is(template)
        !port.subTarget
        port.selector == Port.Selector.BY_TYPE
        port.onMiss == Port.OnMiss.MINT
        port.bindingName == ''
    }

    def 'Port.argument is the sub-target with the reserved name'() {
        when:
        def port = Port.argument(type, Nullability.NULLABLE)

        then:
        0 * _

        expect:
        port == Port.subTarget(Port.ARGUMENT, type, Nullability.NULLABLE)
        port.name == '<argument>'
    }

    def 'Port.byType builds the same BY_TYPE/MINT port as the plain constructor'() {
        when:
        def port = Port.byType('value', type, Nullability.NULLABLE)

        then:
        0 * _

        expect:
        port.name == 'value'
        port.type.is(type)
        port.nullness == Nullability.NULLABLE
        port.template == null
        !port.subTarget
        port.selector == Port.Selector.BY_TYPE
        port.onMiss == Port.OnMiss.MINT
        port.bindingName == ''
    }

    def 'Port.byTypeOrDecline builds a BY_TYPE/DECLINE port carrying its name/type/nullness, with no template and no binding name'() {
        when:
        def port = Port.byTypeOrDecline('value', type, Nullability.NULLABLE)

        then:
        0 * _

        expect:
        port.name == 'value'
        port.type.is(type)
        port.nullness == Nullability.NULLABLE
        port.template == null
        !port.subTarget
        port.selector == Port.Selector.BY_TYPE
        port.onMiss == Port.OnMiss.DECLINE
        port.bindingName == ''
    }

    def 'Port.subTarget builds a sub-target port carrying its name/type/nullness, with no template, no selector/on-miss and no binding name'() {
        when:
        def port = Port.subTarget('value', type, Nullability.NULLABLE)

        then:
        0 * _

        expect:
        port.name == 'value'
        port.type.is(type)
        port.nullness == Nullability.NULLABLE
        port.template == null
        port.subTarget
        port.selector == null
        port.onMiss == null
        port.bindingName == ''
    }

    def 'Port.byName builds a BY_NAME/REQUIRE port carrying its name/type/nullness/binding name, with no template'() {
        when:
        def port = Port.byName('order', type, Nullability.NON_NULL, 'order')

        then:
        0 * _

        expect:
        port.name == 'order'
        port.type.is(type)
        port.nullness == Nullability.NON_NULL
        port.template == null
        !port.subTarget
        port.selector == Port.Selector.BY_NAME
        port.onMiss == Port.OnMiss.REQUIRE
        port.bindingName == 'order'
    }

    def 'Port.byName rejects an empty binding name'() {
        when:
        Port.byName('order', type, Nullability.NON_NULL, '')

        then:
        def error = thrown(IllegalArgumentException)
        0 * _

        expect:
        error.message == 'a BY_NAME port requires a non-empty binding name'
    }

    // Ports are values: two ports built the same way are equal, hash alike, and print their fields — the engine
    // compares and logs them, so the generated members are part of the contract.
    def 'a port is a value: equal by fields, hashing alike, printing its name'() {
        TypeMirror type = Mock()
        def port = Port.byType('source', type, Nullability.NON_NULL)
        def same = Port.byType('source', type, Nullability.NON_NULL)
        def other = Port.byType('other', type, Nullability.NON_NULL)

        when:
        def equal = port == same
        def unequal = port != other

        then:
        0 * _

        expect:
        equal
        unequal
        port.hashCode() == same.hashCode()
        port.toString().contains('source')
    }
}
