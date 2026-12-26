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
 * {@link WithBuilder} — {@code Person.builder().withName(v).build()} — unit-tested mock-only over the
 * {@link ResolveCtx} seam. It shares {@link FluentBuilder}'s entry point and varies only the setter naming, so the
 * two are disjoint by setter match rather than by factory name.
 */
@Tag('unit')
class WithBuilderSpec extends Specification {

    ResolveCtx ctx = Mock()
    WithBuilder withBuilder = new WithBuilder()
    TypeMirror targetType = Mock()
    TypeElement targetElement = Mock()
    TypeElement builderElement = Mock()
    TypeMirror builderType = Mock()

    def 'the convention ranks 3, so another convention with the same members never ties with it'() {
        when:
        def rank = withBuilder.rank()

        then:
        0 * _

        expect:
        rank == 3
    }

    def 'the property of #method is #property'() {
        expect:
        withBuilder.property(method) == Optional.ofNullable(property)

        where:
        method            || property
        'withName'          || 'name'
        'withURL'           || 'URL'
        'name'            || null
        'with'              || null
        'withtle'           || null
    }

    def 'a builder follows the convention if one method has the prefix: #methods'() {
        expect:
        withBuilder.follows(methods) == follows

        where:
        methods               || follows
        []                    || false
        ['name']              || false
        ['name', 'withAge']     || true
    }

    def 'labelHead reads as the target followed by builder'() {
        when:
        def label = withBuilder.labelHead(targetElement, builderElement)

        then:
        1 * targetElement.simpleName >> nameOf('Person')
        0 * _

        expect:
        label == 'Person.builder'
    }

    def 'entryCall opens the chain with the static builder factory'() {
        Element enclosing = Mock()

        when:
        def call = withBuilder.entryCall(targetElement, builderElement)

        then:
        1 * targetElement.simpleName >> nameOf('Person')
        1 * targetElement.enclosingElement >> enclosing
        1 * enclosing.accept({ it instanceof ElementVisitor }, null) >> ClassName.get('com.example', 'Person')
        0 * _

        expect:
        call.toString() == 'com.example.Person.builder()'
    }

    def 'builderFor finds the type the static builder factory returns'() {
        ExecutableElement entry = Mock()

        when:
        def builder = withBuilder.builderFor(targetElement, ctx)

        then:
        1 * ctx.membersOf(targetElement) >> { Stream.of(entry) }
        1 * ctx.isMethod(entry) >> true
        1 * ctx.isPrivate(entry) >> false
        1 * entry.simpleName >> nameOf('builder')
        1 * entry.parameters >> []
        1 * ctx.isStatic(entry) >> true
        1 * entry.returnType >> builderType
        1 * ctx.asTypeElement(builderType) >> Optional.of(builderElement)
        1 * ctx.isPrivate(builderElement) >> false
        0 * _

        expect:
        builder.get().is(builderElement)
    }

    private static IncomingValues byName(final Map<String, CodeBlock> slots) {
        [byName: { String slot -> slots[slot] }] as IncomingValues
    }

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }
}
