package io.github.joke.percolate.spi.builtins.assembly

import io.github.joke.percolate.spi.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.builtins.TestMembers
import spock.lang.Specification
import spock.lang.Tag
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/** {@link WithBuilder}. What every convention shares is in {@code BuilderAssemblySpec}. */
@Tag('unit')
class WithBuilderSpec extends Specification {

    ResolveCtx ctx = Mock()
    WithBuilder withBuilder = new WithBuilder()
    TypeElement targetElement = TestMembers.classElement('com.example', 'Person')
    TypeUse target = TypeUse.nonNull(Mock(TypeMirror))
    TypeUse opened = TypeUse.nonNull(Mock(TypeMirror))

    def 'the convention ranks 3, so another convention with the same members never ties with it'() {
        expect:
        withBuilder.rank() == 3
    }

    def 'the property of #method is #property'() {
        expect:
        withBuilder.property(method) == Optional.ofNullable(property)

        where:
        method     | property
        'withName' | 'name'
        'withURL'  | 'URL'
        'name'     | null
        'with'     | null
        'withtle'  | null
    }

    def 'a builder follows the convention if one method has the prefix: #methods'() {
        expect:
        withBuilder.follows(methods) == follows

        where:
        methods             | follows
        []                  | false
        ['name']            | false
        ['name', 'withAge'] | true
    }

    def 'builderFor is the builder that the static builder factory of the target returns'() {
        WithBuilder subject = Spy()

        when:
        def found = subject.builderFor(target, targetElement, ctx)

        then:
        1 * subject.staticFactoryBuilder(target, 'builder', ctx) >> Optional.of(opened)
        1 * subject._
        0 * _

        expect:
        found == Optional.of(opened)
    }

    def 'labelHead reads as the target followed by builder'() {
        when:
        def head = withBuilder.labelHead(targetElement, opened)

        then:
        0 * _

        expect:
        head == 'Person.builder'
    }

    def 'entryCall opens the chain with the static builder factory on the target'() {
        expect:
        withBuilder.entryCall(target, targetElement, opened).toString() == 'com.example.Person.builder()'
    }
}
