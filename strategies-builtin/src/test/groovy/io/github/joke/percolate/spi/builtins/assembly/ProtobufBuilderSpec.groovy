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

    def 'the protobuf convention prefixes the child with set'() {
        when:
        def name = protobufBuilder.setterName('name')
        def email = protobufBuilder.setterName('emailAddress')

        then:
        0 * _

        expect:
        name == 'setName'
        email == 'setEmailAddress'
    }

    def 'prefixed capitalises the child and appends it to the prefix'() {
        when:
        def actual = protobufBuilder.prefixed(prefix, child)

        then:
        0 * _

        expect:
        actual == expected

        where:
        prefix | child          | expected
        'set'  | 'name'         | 'setName'
        'with' | 'name'         | 'withName'
        'set'  | 'emailAddress' | 'setEmailAddress'
        'set'  | 'a'            | 'setA'
        'set'  | 'URL'          | 'setURL'
    }

    def 'prefixed leaves the prefix alone for an empty child'() {
        when:
        def actual = protobufBuilder.prefixed('set', '')

        then:
        0 * _

        expect:
        actual == 'set'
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

    def 'setter resolves the declared child through its set-prefixed builder method'() {
        ExecutableElement plainName = Mock()
        ExecutableElement setName = Mock()
        VariableElement nameParam = Mock()

        when:
        def method = protobufBuilder.setter(builderElement, 'name', ctx)

        then:
        1 * ctx.membersOf(builderElement) >> { Stream.of(plainName, setName) }
        1 * ctx.isMethod(plainName) >> true
        1 * ctx.isPrivate(plainName) >> false
        1 * plainName.simpleName >> nameOf('name')
        1 * ctx.isMethod(setName) >> true
        1 * ctx.isPrivate(setName) >> false
        1 * setName.simpleName >> nameOf('setName')
        1 * setName.parameters >> [nameParam]
        1 * setName.returnType >> builderType
        2 * ctx.erasure(builderType) >> builderType
        1 * builderElement.asType() >> builderType
        1 * ctx.isAssignable(builderType, builderType) >> true
        0 * _

        expect:
        method.get().is(setName)
    }

    def 'emits one operation whose premises carry the declared child names, not the setter names'() {
        ExecutableElement build = Mock()
        ExecutableElement setName = Mock()
        ExecutableElement setAge = Mock()
        ExecutableElement entry = Mock()
        VariableElement nameParam = Mock()
        VariableElement ageParam = Mock()
        TypeMirror nameType = Mock()
        TypeMirror ageType = Mock()

        when:
        def specs = protobufBuilder.rules(Goals.assembling(targetType, ['name', 'age'] as Set), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(targetElement)
        1 * ctx.membersOf(targetElement) >> { Stream.of(entry) }
        1 * ctx.isMethod(entry) >> true
        1 * ctx.isPrivate(entry) >> false
        1 * entry.simpleName >> nameOf('newBuilder')
        1 * entry.parameters >> []
        1 * ctx.isStatic(entry) >> true
        1 * entry.returnType >> builderType
        1 * ctx.asTypeElement(builderType) >> Optional.of(builderElement)
        1 * ctx.isPrivate(builderElement) >> false
        3 * ctx.membersOf(builderElement) >> { Stream.of(build, setName, setAge) }
        3 * ctx.isMethod(build) >> true
        3 * ctx.isPrivate(build) >> false
        3 * build.simpleName >> nameOf('build')
        1 * build.parameters >> []
        1 * build.returnType >> targetType
        2 * ctx.erasure(targetType) >> targetType
        1 * ctx.isAssignable(targetType, targetType) >> true
        2 * ctx.isMethod(setName) >> true
        2 * ctx.isPrivate(setName) >> false
        3 * setName.simpleName >> nameOf('setName')
        2 * setName.parameters >> [nameParam]
        1 * setName.returnType >> builderType
        1 * ctx.isMethod(setAge) >> true
        1 * ctx.isPrivate(setAge) >> false
        2 * setAge.simpleName >> nameOf('setAge')
        2 * setAge.parameters >> [ageParam]
        1 * setAge.returnType >> builderType
        4 * ctx.erasure(builderType) >> builderType
        2 * builderElement.asType() >> builderType
        2 * ctx.isAssignable(builderType, builderType) >> true
        1 * nameParam.asType() >> nameType
        1 * ctx.typeUse(nameType, nameParam) >> TypeUse.nonNull(nameType)
        1 * ageParam.asType() >> ageType
        1 * ctx.typeUse(ageType, ageParam) >> TypeUse.nonNull(ageType)
        1 * targetElement.simpleName >> nameOf('Person')
        1 * nameType.kind
        1 * nameType.toString() >> 'String'
        1 * ageType.toString() >> 'String'
        1 * ageType.kind
        1 * ctx.option('percolate.construction.preference') >> Optional.of('builder')
        0 * _

        expect:
        specs.size() == 1
        verifyAll(specs[0]) {
            premises*.name == ['name', 'age']
            kind == Rule.Kind.BUILD
            weight == Weights.STEP + Weights.TIE_BREAK
            label == 'Person.newBuilder(String, String).build()'
        }
    }

    def 'renders the set-prefixed chain'() {
        ExecutableElement build = Mock()
        ExecutableElement setName = Mock()
        ExecutableElement entry = Mock()
        VariableElement nameParam = Mock()
        TypeMirror nameType = Mock()
        Element enclosing = Mock()

        when:
        def spec = protobufBuilder.rules(Goals.assembling(targetType, ['name'] as Set), ctx).toList().first()
        def rendered = CodeBlock.of('$L\n', spec.codegen.render(byName([name: CodeBlock.of('$N', 'n')]))).toString()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(targetElement)
        1 * ctx.membersOf(targetElement) >> { Stream.of(entry) }
        1 * ctx.isMethod(entry) >> true
        1 * ctx.isPrivate(entry) >> false
        1 * entry.simpleName >> nameOf('newBuilder')
        1 * entry.parameters >> []
        1 * ctx.isStatic(entry) >> true
        1 * entry.returnType >> builderType
        1 * ctx.asTypeElement(builderType) >> Optional.of(builderElement)
        1 * ctx.isPrivate(builderElement) >> false
        2 * ctx.membersOf(builderElement) >> { Stream.of(build, setName) }
        2 * ctx.isMethod(build) >> true
        2 * ctx.isPrivate(build) >> false
        2 * build.simpleName >> nameOf('build')
        1 * build.parameters >> []
        1 * build.returnType >> targetType
        2 * ctx.erasure(targetType) >> targetType
        1 * ctx.isAssignable(targetType, targetType) >> true
        1 * ctx.isMethod(setName) >> true
        1 * ctx.isPrivate(setName) >> false
        2 * setName.simpleName >> nameOf('setName')
        2 * setName.parameters >> [nameParam]
        1 * setName.returnType >> builderType
        2 * ctx.erasure(builderType) >> builderType
        1 * builderElement.asType() >> builderType
        1 * ctx.isAssignable(builderType, builderType) >> true
        1 * nameParam.asType() >> nameType
        1 * ctx.typeUse(nameType, nameParam) >> TypeUse.nonNull(nameType)
        2 * targetElement.simpleName >> nameOf('Person')
        1 * targetElement.enclosingElement >> enclosing
        1 * enclosing.accept({ it instanceof ElementVisitor }, null) >> ClassName.get('com.example', 'Person')
        1 * nameType.kind
        1 * nameType.toString() >> 'String'
        1 * ctx.option('percolate.construction.preference') >> Optional.empty()
        0 * _

        expect:
        rendered.contains('com.example.Person.newBuilder()')
        rendered.contains('.setName(n)')
        rendered.contains('.build()')
    }

    private static IncomingValues byName(final Map<String, CodeBlock> slots) {
        [byName: { String slot -> slots[slot] }] as IncomingValues
    }

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }
}
