package io.github.joke.percolate.spi.builtins.assembly

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import io.github.joke.percolate.spi.builtins.test.Goals
import io.github.joke.percolate.spi.Premise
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
 * {@link FluentBuilder} — the baseline builder convention — unit-tested mock-only over the {@link ResolveCtx}
 * type-query seam. Member reflection is stubbed over opaque member tokens; no javac, no {@code ResolveCtxBuilder}.
 *
 * <p>What every convention shares is in {@code BuilderAssemblySpec}.
 */
@Tag('unit')
class FluentBuilderSpec extends Specification {

    ResolveCtx ctx = Mock()
    FluentBuilder fluentBuilder = new FluentBuilder()
    TypeMirror targetType = Mock()
    TypeElement targetElement = Mock()
    TypeElement builderElement = Mock()
    TypeMirror builderType = Mock()

    def 'the convention ranks 0, so another convention with the same members never ties with it'() {
        when:
        def rank = fluentBuilder.rank()

        then:
        0 * _

        expect:
        rank == 0
    }

    def 'a builder follows the convention unless all its methods start with with: #methods'() {
        expect:
        fluentBuilder.follows(methods) == follows

        where:
        methods               || follows
        []                    || true
        ['name', 'age']       || true
        ['withName', 'age']   || true
        ['withName']          || false
        ['withdraw']          || true
    }

    def 'returnsBuilder compares the erased setter return against the erased builder'() {
        ExecutableElement setter = singleArgMethod()
        TypeMirror setterReturn = Mock()
        TypeMirror erased = Mock()

        when:
        def fluent = fluentBuilder.returnsBuilder(setter, builderElement, ctx)

        then:
        1 * setter.returnType >> setterReturn
        1 * ctx.erasure(setterReturn) >> erased
        1 * builderElement.asType() >> builderType
        1 * ctx.erasure(builderType) >> erased
        1 * ctx.isAssignable(erased, erased) >> true
        0 * _

        expect:
        fluent
    }

    // ---- entry point and terminal build() ---------------------------------------------------------------------

    def 'builderFor yields the type the static builder() factory returns'() {
        ExecutableElement entry = noArgMethod()
        ExecutableElement other = noArgMethod()

        when:
        def found = fluentBuilder.builderFor(targetElement, ctx)

        then:
        1 * ctx.membersOf(targetElement) >> { Stream.of(other, entry) }
        1 * ctx.isMethod(other) >> true
        1 * ctx.isPrivate(other) >> false
        1 * other.simpleName >> nameOf('toString')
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
        found.get().is(builderElement)
    }

    def 'builderFor yields nothing when the factory is not static'() {
        ExecutableElement entry = noArgMethod()

        when:
        def found = fluentBuilder.builderFor(targetElement, ctx)

        then:
        1 * ctx.membersOf(targetElement) >> { Stream.of(entry) }
        1 * ctx.isMethod(entry) >> true
        1 * ctx.isPrivate(entry) >> false
        1 * entry.simpleName >> nameOf('builder')
        1 * entry.parameters >> []
        1 * ctx.isStatic(entry) >> false
        0 * _

        expect:
        found.empty
    }

    def 'builderFor yields nothing when the factory is private'() {
        ExecutableElement entry = noArgMethod()

        when:
        def found = fluentBuilder.builderFor(targetElement, ctx)

        then:
        1 * ctx.membersOf(targetElement) >> { Stream.of(entry) }
        1 * ctx.isMethod(entry) >> true
        1 * ctx.isPrivate(entry) >> true
        0 * _

        expect:
        found.empty
    }

    def 'builderFor yields nothing when no member carries the factory name'() {
        ExecutableElement other = noArgMethod()

        when:
        def found = fluentBuilder.builderFor(targetElement, ctx)

        then:
        1 * ctx.membersOf(targetElement) >> { Stream.of(other) }
        1 * ctx.isMethod(other) >> true
        1 * ctx.isPrivate(other) >> false
        1 * other.simpleName >> nameOf('toString')
        0 * _

        expect:
        found.empty
    }

    def 'builderFor yields nothing when the returned builder type is private'() {
        ExecutableElement entry = noArgMethod()

        when:
        def found = fluentBuilder.builderFor(targetElement, ctx)

        then:
        1 * ctx.membersOf(targetElement) >> { Stream.of(entry) }
        1 * ctx.isMethod(entry) >> true
        1 * ctx.isPrivate(entry) >> false
        1 * entry.simpleName >> nameOf('builder')
        1 * entry.parameters >> []
        1 * ctx.isStatic(entry) >> true
        1 * entry.returnType >> builderType
        1 * ctx.asTypeElement(builderType) >> Optional.of(builderElement)
        1 * ctx.isPrivate(builderElement) >> true
        0 * _

        expect:
        found.empty
    }

    def 'hasBuild compares the erased build return against the erased target'() {
        ExecutableElement other = noArgMethod()
        ExecutableElement build = noArgMethod()
        TypeMirror buildReturn = Mock()
        TypeMirror erased = Mock()

        when:
        def hasBuild = fluentBuilder.hasBuild(builderElement, targetType, ctx)

        then:
        1 * ctx.membersOf(builderElement) >> { Stream.of(other, build) }
        1 * ctx.isMethod(other) >> true
        1 * ctx.isPrivate(other) >> false
        1 * other.simpleName >> nameOf('toString')
        1 * ctx.isMethod(build) >> true
        1 * ctx.isPrivate(build) >> false
        1 * build.simpleName >> nameOf('build')
        1 * build.parameters >> []
        1 * build.returnType >> buildReturn
        1 * ctx.erasure(buildReturn) >> erased
        1 * ctx.erasure(targetType) >> erased
        1 * ctx.isAssignable(erased, erased) >> true
        0 * _

        expect:
        hasBuild
    }

    def 'hasBuild is false when an assignable method is not named build'() {
        ExecutableElement other = noArgMethod()

        when:
        def hasBuild = fluentBuilder.hasBuild(builderElement, targetType, ctx)

        then:
        1 * ctx.membersOf(builderElement) >> { Stream.of(other) }
        1 * ctx.isMethod(other) >> true
        1 * ctx.isPrivate(other) >> false
        1 * other.simpleName >> nameOf('toString')
        0 * _

        expect:
        !hasBuild
    }

    def 'hasBuild is false when build() does not produce the target'() {
        ExecutableElement build = noArgMethod()

        when:
        def hasBuild = fluentBuilder.hasBuild(builderElement, targetType, ctx)

        then:
        1 * ctx.membersOf(builderElement) >> { Stream.of(build) }
        1 * ctx.isMethod(build) >> true
        1 * ctx.isPrivate(build) >> false
        1 * build.simpleName >> nameOf('build')
        1 * build.parameters >> []
        1 * build.returnType >> builderType
        1 * ctx.erasure(builderType) >> builderType
        1 * ctx.erasure(targetType) >> targetType
        1 * ctx.isAssignable(builderType, targetType) >> false
        0 * _

        expect:
        !hasBuild
    }

    // ---- member matching helpers, each exercised directly -----------------------------------------------------

    def 'noArgMethodNamed rejects a method that takes parameters'() {
        ExecutableElement method = singleArgMethod()

        when:
        def found = fluentBuilder.noArgMethodNamed(method, 'builder', ctx)

        then:
        1 * ctx.isMethod(method) >> true
        1 * ctx.isPrivate(method) >> false
        1 * method.simpleName >> nameOf('builder')
        1 * method.parameters >> [Mock(VariableElement)]
        0 * _

        expect:
        found.empty
    }

    def 'noArgMethodNamed accepts a zero-parameter match'() {
        ExecutableElement method = noArgMethod()

        when:
        def found = fluentBuilder.noArgMethodNamed(method, 'builder', ctx)

        then:
        1 * ctx.isMethod(method) >> true
        1 * ctx.isPrivate(method) >> false
        1 * method.simpleName >> nameOf('builder')
        1 * method.parameters >> []
        0 * _

        expect:
        found.get().is(method)
    }

    // ---- the fluent convention's own axes ---------------------------------------------------------------------

    def 'labelHead reads as the target followed by its factory'() {
        when:
        def head = fluentBuilder.labelHead(targetElement, builderElement)

        then:
        1 * targetElement.simpleName >> nameOf('Person')
        0 * _

        expect:
        head == 'Person.builder'
    }

    def 'entryCall opens the chain with the static factory on the target'() {
        Element enclosing = Mock()

        when:
        def call = fluentBuilder.entryCall(targetElement, builderElement).toString()

        then:
        1 * targetElement.simpleName >> nameOf('Person')
        1 * targetElement.enclosingElement >> enclosing
        1 * enclosing.accept({ it instanceof ElementVisitor }, null) >> ClassName.get('com.example', 'Person')
        0 * _

        expect:
        call == 'com.example.Person.builder()'
    }

    // ---- weight: priced inverse to ConstructorCall ------------------------------------------------------------

    // ---- premise typing ------------------------------------------------------------------------------------------

    def 'premise is named after the declared child and typed from the setter parameter'() {
        TypeMirror paramType = Mock()
        VariableElement param = Mock()
        ExecutableElement setter = Mock()

        when:
        def premise = fluentBuilder.premise('name', setter, ctx)

        then:
        1 * setter.parameters >> [param]
        1 * param.asType() >> paramType
        1 * ctx.typeUse(paramType, param) >> TypeUse.nullable(paramType)
        0 * _

        expect:
        premise.type.nullness == Nullability.NULLABLE
        premise.name == 'name'
        premise.kind == Premise.Kind.MEMBER
    }

    /** An {@link IncomingValues} resolving each premise by its slot name, as an assembly operation does. */
    private static IncomingValues byName(final Map<String, CodeBlock> slots) {
        [byName: { String slot -> slots[slot] }] as IncomingValues
    }

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }

    private ExecutableElement noArgMethod() {
        Mock(ExecutableElement)
    }

    private ExecutableElement singleArgMethod() {
        Mock(ExecutableElement)
    }
}
