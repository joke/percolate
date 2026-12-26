package io.github.joke.percolate.spi.builtins.assembly

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.builtins.test.Goals
import io.github.joke.percolate.spi.Rule
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.element.ElementVisitor
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/**
 * {@link SideLocatedBuilder} — {@code new MyClassBuilder().name(v).build()} — unit-tested mock-only over the
 * {@link ResolveCtx} seam. Its discovery is the one that cannot be found by sniffing the target's own members, so
 * the name is only where the search starts: the match is decided structurally, and a same-named type that is
 * private or has no accessible no-arg constructor does not match.
 */
@Tag('unit')
class SideLocatedBuilderSpec extends Specification {

    ResolveCtx ctx = Mock()
    SideLocatedBuilder sideLocatedBuilder = new SideLocatedBuilder()
    TypeMirror targetType = Mock()
    TypeElement targetElement = Mock()
    TypeElement builderElement = Mock()
    TypeMirror builderType = Mock()

    def 'the convention ranks 2, so another convention with the same members never ties with it'() {
        when:
        def rank = sideLocatedBuilder.rank()

        then:
        0 * _

        expect:
        rank == 2
    }

    def 'builderName suffixes the target qualified name'() {
        when:
        def name = sideLocatedBuilder.builderName(targetElement)

        then:
        1 * targetElement.qualifiedName >> nameOf('com.example.MyClass')
        0 * _

        expect:
        name == 'com.example.MyClassBuilder'
    }

    def 'builderFor finds the sibling builder type by name'() {
        def ctor = noArgConstructor()

        when:
        def found = sideLocatedBuilder.builderFor(targetElement, ctx)

        then:
        1 * targetElement.qualifiedName >> nameOf('com.example.MyClass')
        1 * ctx.typeElementNamed('com.example.MyClassBuilder') >> builderElement
        1 * ctx.isPrivate(builderElement) >> false
        1 * ctx.membersOf(builderElement) >> { Stream.of(ctor) }
        1 * ctx.isConstructor(ctor) >> true
        1 * ctx.isPrivate(ctor) >> false
        1 * ctor.parameters >> []
        0 * _

        expect:
        found.get().is(builderElement)
    }

    def 'builderFor yields nothing when no sibling type carries the name'() {
        when:
        def found = sideLocatedBuilder.builderFor(targetElement, ctx)

        then:
        1 * targetElement.qualifiedName >> nameOf('com.example.MyClass')
        1 * ctx.typeElementNamed('com.example.MyClassBuilder') >> null
        0 * _

        expect:
        found.empty
    }

    def 'builderFor yields nothing when the sibling type is private'() {
        when:
        def found = sideLocatedBuilder.builderFor(targetElement, ctx)

        then:
        1 * targetElement.qualifiedName >> nameOf('com.example.MyClass')
        1 * ctx.typeElementNamed('com.example.MyClassBuilder') >> builderElement
        1 * ctx.isPrivate(builderElement) >> true
        0 * _

        expect:
        found.empty
    }

    def 'builderFor yields nothing when the sibling type has no accessible no-arg constructor'() {
        def ctor = noArgConstructor()

        when:
        def found = sideLocatedBuilder.builderFor(targetElement, ctx)

        then:
        1 * targetElement.qualifiedName >> nameOf('com.example.MyClass')
        1 * ctx.typeElementNamed('com.example.MyClassBuilder') >> builderElement
        1 * ctx.isPrivate(builderElement) >> false
        1 * ctx.membersOf(builderElement) >> { Stream.of(ctor) }
        1 * ctx.isConstructor(ctor) >> true
        1 * ctx.isPrivate(ctor) >> true
        0 * _

        expect:
        found.empty
    }

    def 'isNoArgConstructor rejects a member that is not a constructor'() {
        def method = noArgConstructor()

        when:
        def matched = sideLocatedBuilder.isNoArgConstructor(method, ctx)

        then:
        1 * ctx.isConstructor(method) >> false
        0 * _

        expect:
        !matched
    }

    def 'isNoArgConstructor rejects a constructor that takes parameters'() {
        ExecutableElement ctor = Mock()
        VariableElement param = Mock()

        when:
        def matched = sideLocatedBuilder.isNoArgConstructor(ctor, ctx)

        then:
        1 * ctx.isConstructor(ctor) >> true
        1 * ctx.isPrivate(ctor) >> false
        1 * ctor.parameters >> [param]
        0 * _

        expect:
        !matched
    }

    def 'the name of a sibling type says enough, so each builder follows the convention'() {
        expect:
        sideLocatedBuilder.follows([])
    }

    def 'labelHead reads as a construction of the builder'() {
        when:
        def head = sideLocatedBuilder.labelHead(targetElement, builderElement)

        then:
        1 * builderElement.simpleName >> nameOf('MyClassBuilder')
        0 * _

        expect:
        head == 'new MyClassBuilder'
    }

    def 'entryCall opens the chain by constructing the builder, not by a factory on the target'() {
        Element enclosing = Mock()

        when:
        def call = sideLocatedBuilder.entryCall(targetElement, builderElement).toString()

        then:
        1 * builderElement.simpleName >> nameOf('MyClassBuilder')
        1 * builderElement.enclosingElement >> enclosing
        1 * enclosing.accept({ it instanceof ElementVisitor }, null) >> ClassName.get('com.example', 'MyClassBuilder')
        0 * _

        expect:
        call == 'new com.example.MyClassBuilder()'
    }

    private static IncomingValues byName(final Map<String, CodeBlock> slots) {
        [byName: { String slot -> slots[slot] }] as IncomingValues
    }

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }

    private ExecutableElement noArgConstructor() {
        ExecutableElement ctor = Mock()
        ctor.parameters >> []
        ctor
    }

}
