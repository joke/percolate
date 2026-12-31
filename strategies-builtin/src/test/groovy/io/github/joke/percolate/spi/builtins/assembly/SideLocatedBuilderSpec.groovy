package io.github.joke.percolate.spi.builtins.assembly

import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.builtins.TestMembers
import spock.lang.Specification
import spock.lang.Tag
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror
import javax.lang.model.element.TypeParameterElement
import java.util.stream.Stream

/**
 * {@link SideLocatedBuilder} — {@code new MyClassBuilder().name(v).build()}. Its discovery is the one that cannot be
 * found by the members of the target, so the name is only where the search starts: a type of that name without a usable
 * constructor without parameters does not match.
 */
@Tag('unit')
class SideLocatedBuilderSpec extends Specification {

    ResolveCtx ctx = Mock()
    SideLocatedBuilder sideLocatedBuilder = Spy()
    TypeElement targetElement = TestMembers.classElement('com.example', 'MyClass')
    TypeElement builderElement = Mock()
    TypeUse target = TypeUse.nonNull(Mock(TypeMirror))
    TypeUse opened = TypeUse.nonNull(TestMembers.declaredType('com.example', 'MyClassBuilder'))

    def 'the convention ranks 2, so another convention with the same members never ties with it'() {
        expect:
        new SideLocatedBuilder().rank() == 2
    }

    def 'builderName suffixes the target qualified name'() {
        expect:
        new SideLocatedBuilder().builderName(targetElement) == 'com.example.MyClassBuilder'
    }

    def 'builderFor finds the sibling builder type by name'() {
        when:
        def found = sideLocatedBuilder.builderFor(target, targetElement, ctx)

        then:
        1 * sideLocatedBuilder.builderName(targetElement) >> 'com.example.MyClassBuilder'
        1 * ctx.typeNamed('com.example.MyClassBuilder') >> Optional.of(opened)
        1 * sideLocatedBuilder.builderOf(opened, target, ctx) >> Optional.of(opened)
        1 * sideLocatedBuilder.hasNoArgConstructor(opened, ctx) >> constructible
        1 * sideLocatedBuilder._
        0 * _

        expect:
        found.present == constructible

        where:
        constructible << [true, false]
    }

    def 'builderFor yields nothing when no sibling type carries the name'() {
        when:
        def found = sideLocatedBuilder.builderFor(target, targetElement, ctx)

        then:
        1 * sideLocatedBuilder.builderName(targetElement) >> 'com.example.MyClassBuilder'
        1 * ctx.typeNamed('com.example.MyClassBuilder') >> Optional.empty()
        1 * sideLocatedBuilder._
        0 * _

        expect:
        found.empty
    }

    def 'a builder without type parameters is its declared type'() {
        when:
        def found = sideLocatedBuilder.builderOf(opened, target, ctx)

        then:
        1 * ctx.asTypeElement(opened) >> Optional.of(builderElement)
        1 * builderElement.typeParameters >> []
        1 * sideLocatedBuilder._
        0 * _

        expect:
        found == Optional.of(opened)
    }

    def 'a generic builder gets the type arguments of the target'() {
        TypeMirror argument = Mock()
        def made = TypeUse.nonNull(Mock(TypeMirror))
        def use = TypeUse.nonNull(argument)
        def generic = TypeUse.nonNull(target.type, use)

        when:
        def found = sideLocatedBuilder.builderOf(opened, generic, ctx)

        then:
        1 * ctx.asTypeElement(opened) >> Optional.of(builderElement)
        1 * builderElement.typeParameters >> [Mock(TypeParameterElement)]
        1 * ctx.withArguments(opened, use) >> made
        1 * sideLocatedBuilder._
        0 * _

        expect:
        found == Optional.of(made)
    }

    def 'a builder with a different number of type parameters than the target has arguments does not match'() {
        when:
        def found = sideLocatedBuilder.builderOf(opened, target, ctx)

        then:
        1 * ctx.asTypeElement(opened) >> Optional.of(builderElement)
        1 * builderElement.typeParameters >> [Mock(TypeParameterElement)]
        1 * sideLocatedBuilder._
        0 * _

        expect:
        found.empty
    }

    def 'a builder needs a constructor without parameters: #reason'() {
        when:
        def found = sideLocatedBuilder.hasNoArgConstructor(opened, ctx)

        then:
        1 * ctx.members(opened) >> Stream.of(member.call(opened))
        1 * sideLocatedBuilder._
        0 * _

        expect:
        found == result

        where:
        reason           | member                                                                          | result
        'it has one'     | { TypeUse it -> TestMembers.constructor(it) }                                   | true
        'a parameter'    | { TypeUse it -> TestMembers.constructor(it, [TestMembers.parameter('x', it)]) } | false
        'a method only'  | { TypeUse it -> TestMembers.method('make', it) }                                | false
    }

    def 'the name of a sibling type says enough, so each builder follows the convention'() {
        expect:
        new SideLocatedBuilder().follows([])
    }

    def 'labelHead reads as a construction of the builder'() {
        expect:
        new SideLocatedBuilder().labelHead(targetElement, opened) == 'new MyClassBuilder'
    }

    def 'entryCall opens the chain by constructing the builder, not by a factory on the target'() {
        expect:
        new SideLocatedBuilder().entryCall(target, targetElement, opened).toString() ==
                'new com.example.MyClassBuilder()'
    }
}
