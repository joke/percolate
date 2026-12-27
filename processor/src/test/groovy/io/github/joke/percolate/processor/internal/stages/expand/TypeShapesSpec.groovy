package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.ContainerView
import io.github.joke.percolate.spi.Modifiability
import io.github.joke.percolate.spi.Presence
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Sequence
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Nullability
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.nullable
import static io.github.joke.percolate.processor.test.Graphs.type

/** What the structure rule asks about a type. */
@Tag('unit')
class TypeShapesSpec extends Specification {

    ResolveCtx ctx = Mock()
    @Subject
    TypeShapes shapes = new TypeShapes(ctx)

    def 'a presence type is readable if it gives its value without blocking: #readable'() {
        Presence presence = Mock()

        when:
        def result = shapes.isReadable(nullable('Box'))

        then:
        1 * ctx.containerOf(type('Box')) >> Optional.of(new ContainerView(presence, type('Box', type('A'))))
        1 * presence.valueOrNull(CodeBlock.of('')) >> (readable ? Optional.of(CodeBlock.of('x')) : Optional.empty())
        0 * _

        expect:
        result == readable

        where:
        readable << [true, false]
    }

    def 'each type that is no presence type is readable: #contained'() {
        Sequence sequence = Mock()

        when:
        def result = shapes.isReadable(type('A'))

        then:
        1 * ctx.containerOf(type('A')) >>
                (contained ? Optional.of(new ContainerView(sequence, type('A'))) : Optional.empty())
        0 * _

        expect:
        result

        where:
        contained << [true, false]
    }

    def 'a target of the type of the content takes null if it is nullable: #target'() {
        expect:
        shapes.takesNull(target, type('T')) == expected

        where:
        target        | expected
        nullable('T') | true
        type('T')     | false
    }

    def 'a target of a different type takes null only as a container of it'() {
        TypeShapes spied = Spy(constructorArgs: [ctx])

        when:
        def takes = spied.takesNull(type('Box'), type('T'))

        then:
        1 * spied.isNullableContent(type('Box'), type('T')) >> true
        1 * spied._
        0 * _

        expect:
        takes
    }

    def 'a presence type takes a null content only if it says so: #element, #presence, #nullness'() {
        Presence container = Mock()
        ContainerView view = new ContainerView(presence ? container : Mock(Sequence), type('Box', type(element)))

        when:
        def takes = shapes.isNullableContent(nullable('Box'), type('T'))

        then:
        1 * ctx.containerOf(type('Box')) >> Optional.of(view)
        asked * container.contentNullness() >> nullness
        0 * _

        expect:
        takes == expected

        where:
        element | presence | nullness             | asked | expected
        'T'     | true     | Nullability.NULLABLE | 1     | true
        'T'     | true     | Nullability.NON_NULL | 1     | false
        'T'     | false    | Nullability.NULLABLE | 0     | false
        'U'     | true     | Nullability.NULLABLE | 0     | false
    }

    def 'a type that is no container takes no null content'() {
        when:
        def takes = shapes.isNullableContent(type('A'), type('T'))

        then:
        1 * ctx.containerOf(type('A')) >> Optional.empty()
        0 * _

        expect:
        !takes
    }

    def 'a value has a part to map if #name'() {
        TypeShapes spied = Spy(constructorArgs: [ctx])
        def source = TypeUse.nonNull(type('List').type, type('A').withModifiability(mark))

        when:
        def result = spied.hasPartToMap(source, source)

        then:
        1 * spied.canBeAbsent(source) >> absent
        1 * spied._
        0 * _

        expect:
        result == expected

        where:
        name                                 | mark                       | absent | expected
        'a part is a view'                   | Modifiability.VIEW         | false  | true
        'no part has a different mark'       | Modifiability.MODIFIABLE   | false  | false
        'it can be absent, so no' | Modifiability.VIEW         | true   | false
    }
}
