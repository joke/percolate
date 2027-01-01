package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.test.FakeElements
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.type.Nullability
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeKind
import javax.lang.model.type.WildcardType
import javax.lang.model.util.Types

import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * How deeply a type is nested.
 */
@Tag('unit')
class TypeDepthSpec extends Specification {

    Types types = Mock()

    def 'the depth of #use is #depth'() {
        expect:
        new TypeDepth(types).of(use) == depth

        where:
        use                                         | depth
        type('A')                                   | 1
        type('List', type('A'))                     | 2
        type('Map', type('A'), type('List', type('B'))) | 3
    }

    def 'a supertype can name deeper types than the type shows'() {
        def rows = type('Rows')
        def parent = type('ArrayList', type('List', type('A')))

        when:
        def depth = new TypeDepth(types).declared(rows)

        then:
        1 * types.directSupertypes(rows.type) >> [parent.type]
        1 * types.directSupertypes(parent.type) >> []
        1 * types.directSupertypes(parent.type.typeArguments[0]) >> []
        1 * types.directSupertypes(parent.type.typeArguments[0].typeArguments[0]) >> []
        0 * _

        expect:
        depth == 3
    }

    def 'a class that is named by its own supertype is followed one time'() {
        def cat = FakeType.use(FakeType.declared(FakeElements.simpleElement('Cat')))
        def parent = type('ArrayList', cat)

        when:
        def depth = new TypeDepth(types).declared(cat)

        then:
        1 * types.directSupertypes(cat.type) >> [parent.type]
        1 * types.directSupertypes(parent.type) >> []
        0 * _

        expect:
        depth == 2
    }

    def 'an array is one level deeper than its component'() {
        def component = type('A').type

        when:
        def depth = new TypeDepth(types).reach(FakeType.array(FakeType.array(component)), [] as Set)

        then:
        1 * types.directSupertypes(component) >> []
        0 * _

        expect:
        depth == 3
    }

    def 'a wildcard reaches as far as its upper bound, and a type without parts is one level'() {
        WildcardType bounded = Mock()
        WildcardType unbounded = Mock()
        def bound = type('A').type

        when:
        def depth = new TypeDepth(types).reach(bounded, [] as Set)
        def open = new TypeDepth(types).reach(unbounded, [] as Set)
        def primitive = new TypeDepth(types).reach(FakeType.marker(TypeKind.INT), [] as Set)

        then:
        1 * bounded.kind >> TypeKind.WILDCARD
        1 * bounded.extendsBound >> bound
        1 * types.directSupertypes(bound) >> []
        1 * unbounded.kind >> TypeKind.WILDCARD
        1 * unbounded.extendsBound >> null
        0 * _

        expect:
        depth == 1
        open == 1
        primitive == 1
    }

    def 'the depth that a declaration names is never less than the written depth'() {
        def use = type('List', type('A'))

        when:
        def depth = new TypeDepth(types).declared(new TypeUse(use.type, Nullability.NON_NULL, [use]))

        then:
        1 * types.directSupertypes(use.type) >> []
        1 * types.directSupertypes(use.type.typeArguments[0]) >> []
        0 * _

        expect:
        depth == 3
    }
}
