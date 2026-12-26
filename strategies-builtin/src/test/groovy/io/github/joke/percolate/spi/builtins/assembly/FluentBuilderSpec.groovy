package io.github.joke.percolate.spi.builtins.assembly

import io.github.joke.percolate.spi.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.builtins.TestMembers
import spock.lang.Specification
import spock.lang.Tag
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/** {@link FluentBuilder}. What every convention shares is in {@code BuilderAssemblySpec}. */
@Tag('unit')
class FluentBuilderSpec extends Specification {

    ResolveCtx ctx = Mock()
    FluentBuilder fluentBuilder = new FluentBuilder()
    TypeElement targetElement = TestMembers.classElement('com.example', 'Person')
    TypeUse target = TypeUse.nonNull(Mock(TypeMirror))
    TypeUse opened = TypeUse.nonNull(Mock(TypeMirror))

    def 'the convention ranks 0, so another convention with the same members never ties with it'() {
        expect:
        fluentBuilder.rank() == 0
    }

    def 'a builder follows the convention unless all its methods start with with: #methods'() {
        expect:
        fluentBuilder.follows(methods) == follows

        where:
        methods               | follows
        []                    | true
        ['name', 'age']       | true
        ['withName', 'age']   | true
        ['withName']          | false
        ['withdraw']          | true
    }

    def 'builderFor is the builder that the static builder factory of the target returns'() {
        FluentBuilder subject = Spy()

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
        def head = fluentBuilder.labelHead(targetElement, opened)

        then:
        0 * _

        expect:
        head == 'Person.builder'
    }

    def 'entryCall opens the chain with the static builder factory on the target'() {
        expect:
        fluentBuilder.entryCall(target, targetElement, opened).toString() == 'com.example.Person.builder()'
    }
}
