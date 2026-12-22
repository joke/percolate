package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.declaration.UsedTypeDescriptor
import io.github.joke.percolate.processor.declaration.UsedTypeReader
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement

/** {@link UsedTypeCycleFinder} on plain descriptors: the {@link UsedTypeReader} is the only compiler seam. */
@Tag('unit')
class UsedTypeCycleFinderSpec extends Specification {

    UsedTypeReader reader = Mock()
    UsedTypeCycleFinder finder = new UsedTypeCycleFinder(reader)

    TypeElement order = Mock()
    TypeElement left = Mock()
    TypeElement right = Mock()

    def 'a cycle through the mapper names its members'() {
        when:
        def cycle = finder.cycleThrough('Order', order)

        then:
        1 * reader.declared(order) >> [used('Left', left)]
        1 * reader.declared(left) >> [used('Order', order)]
        0 * _

        expect:
        cycle == ['Left', 'Order']
    }

    def 'two paths to one type are read once and are no cycle'() {
        TypeElement price = Mock()

        when:
        def cycle = finder.cycleThrough('Order', order)

        then:
        1 * reader.declared(order) >> [used('Left', left), used('Right', right)]
        1 * reader.declared(left) >> [used('Price', price)]
        1 * reader.declared(right) >> [used('Price', price)]
        1 * reader.declared(price) >> []
        0 * _

        expect:
        cycle == []
    }

    def 'a cycle that does not contain the mapper is left to its own members'() {
        when:
        def cycle = finder.cycleThrough('Order', order)

        then:
        1 * reader.declared(order) >> [used('Left', left), used('int', null)]
        1 * reader.declared(left) >> [used('Right', right)]
        1 * reader.declared(right) >> [used('Left', left)]
        0 * _

        expect:
        cycle == []
    }

    private UsedTypeDescriptor used(String name, TypeElement element) {
        new UsedTypeDescriptor(element, name, name, false, false, Subjects.none())
    }
}
