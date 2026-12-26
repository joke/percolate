package io.github.joke.percolate.spi.builtins.assembly

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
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
 * {@link ProtobufBuilder} — {@code Person.newBuilder().setName(v).build()} — unit-tested mock-only over the
 * {@link ResolveCtx} seam. It varies both naming axes from {@link FluentBuilder}, which is what proves
 * {@link BuilderAssembly} is not secretly shaped around one convention.
 */
@Tag('unit')
class ProtobufBuilderSpec extends Specification {

    ResolveCtx ctx = Mock()
    ProtobufBuilder protobufBuilder = new ProtobufBuilder()
    TypeMirror targetType = Mock()
    TypeElement targetElement = Mock()
    TypeElement builderElement = Mock()
    TypeMirror builderType = Mock()

    def 'the convention ranks 1, so another convention with the same members never ties with it'() {
        when:
        def rank = protobufBuilder.rank()

        then:
        0 * _

        expect:
        rank == 1
    }

    def 'the property of #method is #property'() {
        expect:
        protobufBuilder.property(method) == Optional.ofNullable(property)

        where:
        method            || property
        'setName'          || 'name'
        'setURL'           || 'URL'
        'name'            || null
        'set'              || null
        'settle'           || null
    }

    def 'a builder follows the convention if one method has the prefix: #methods'() {
        expect:
        protobufBuilder.follows(methods) == follows

        where:
        methods               || follows
        []                    || false
        ['name']              || false
        ['name', 'setAge']     || true
    }

    def 'labelHead reads as the target followed by newBuilder'() {
        when:
        def label = protobufBuilder.labelHead(targetElement, builderElement)

        then:
        1 * targetElement.simpleName >> nameOf('Person')
        0 * _

        expect:
        label == 'Person.newBuilder'
    }

    def 'entryCall opens the chain with the static newBuilder factory'() {
        Element enclosing = Mock()

        when:
        def call = protobufBuilder.entryCall(targetElement, builderElement)

        then:
        1 * targetElement.simpleName >> nameOf('Person')
        1 * targetElement.enclosingElement >> enclosing
        1 * enclosing.accept({ it instanceof ElementVisitor }, null) >> ClassName.get('com.example', 'Person')
        0 * _

        expect:
        call.toString() == 'com.example.Person.newBuilder()'
    }

    def 'builderFor finds the type the static newBuilder factory returns'() {
        ExecutableElement entry = Mock()

        when:
        def builder = protobufBuilder.builderFor(targetElement, ctx)

        then:
        1 * ctx.membersOf(targetElement) >> { Stream.of(entry) }
        1 * ctx.isMethod(entry) >> true
        1 * ctx.isPrivate(entry) >> false
        1 * entry.simpleName >> nameOf('newBuilder')
        1 * entry.parameters >> []
        1 * ctx.isStatic(entry) >> true
        1 * entry.returnType >> builderType
        1 * ctx.asTypeElement(builderType) >> Optional.of(builderElement)
        1 * ctx.isPrivate(builderElement) >> false
        0 * _

        expect:
        builder.get().is(builderElement)
    }

    def 'builderFor ignores a fluent-style builder factory'() {
        ExecutableElement entry = Mock()

        when:
        def builder = protobufBuilder.builderFor(targetElement, ctx)

        then:
        1 * ctx.membersOf(targetElement) >> { Stream.of(entry) }
        1 * ctx.isMethod(entry) >> true
        1 * ctx.isPrivate(entry) >> false
        1 * entry.simpleName >> nameOf('builder')
        0 * _

        expect:
        builder.empty
    }

    private static IncomingValues byName(final Map<String, CodeBlock> slots) {
        [byName: { String slot -> slots[slot] }] as IncomingValues
    }

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }
}
