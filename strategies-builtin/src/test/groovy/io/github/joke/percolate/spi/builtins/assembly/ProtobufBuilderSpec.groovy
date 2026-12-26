package io.github.joke.percolate.spi.builtins.assembly

import io.github.joke.percolate.spi.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.builtins.TestMembers
import spock.lang.Specification
import spock.lang.Tag
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/** {@link ProtobufBuilder}. What every convention shares is in {@code BuilderAssemblySpec}. */
@Tag('unit')
class ProtobufBuilderSpec extends Specification {

    ResolveCtx ctx = Mock()
    ProtobufBuilder protobufBuilder = new ProtobufBuilder()
    TypeElement targetElement = TestMembers.classElement('com.example', 'Person')
    TypeUse target = TypeUse.nonNull(Mock(TypeMirror))
    TypeUse opened = TypeUse.nonNull(Mock(TypeMirror))

    def 'the convention ranks 1, so another convention with the same members never ties with it'() {
        expect:
        protobufBuilder.rank() == 1
    }

    def 'the property of #method is #property'() {
        expect:
        protobufBuilder.property(method) == Optional.ofNullable(property)

        where:
        method    | property
        'setName' | 'name'
        'setURL'  | 'URL'
        'name'    | null
        'set'     | null
        'settle'  | null
    }

    def 'a builder follows the convention if one method has the prefix: #methods'() {
        expect:
        protobufBuilder.follows(methods) == follows

        where:
        methods            | follows
        []                 | false
        ['name']           | false
        ['name', 'setAge'] | true
    }

    def 'builderFor is the builder that the static newBuilder factory of the target returns'() {
        ProtobufBuilder subject = Spy()

        when:
        def found = subject.builderFor(target, targetElement, ctx)

        then:
        1 * subject.staticFactoryBuilder(target, 'newBuilder', ctx) >> Optional.of(opened)
        1 * subject._
        0 * _

        expect:
        found == Optional.of(opened)
    }

    def 'labelHead reads as the target followed by newBuilder'() {
        when:
        def head = protobufBuilder.labelHead(targetElement, opened)

        then:
        0 * _

        expect:
        head == 'Person.newBuilder'
    }

    def 'entryCall opens the chain with the static newBuilder factory on the target'() {
        expect:
        protobufBuilder.entryCall(target, targetElement, opened).toString() == 'com.example.Person.newBuilder()'
    }
}
