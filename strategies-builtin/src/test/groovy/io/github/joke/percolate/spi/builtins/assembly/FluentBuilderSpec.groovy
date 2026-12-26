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
 * <p>Because {@code FluentBuilder} is the baseline, this spec also exercises the {@link BuilderAssembly} shape every
 * convention shares: the containment gate, the terminal {@code build()} check, and the one-operation emission. The
 * sibling specs cover only what their own convention varies.
 *
 * <p>The gate under test is <b>containment</b>, not the equality {@code ConstructorCall} uses: a builder offering
 * more setters than the demand declares still applies, and only the declared children become premises.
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

    def 'emits no operation when the target type is not DECLARED'() {
        when:
        def specs = fluentBuilder.rules(Goals.assembling(targetType, ['name'] as Set), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.empty()
        0 * _

        expect:
        specs.empty
    }

    def 'a leaf demand (no declared children) is never assembled through a builder'() {
        when:
        def specs = fluentBuilder.rules(Goals.forTarget(targetType), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(targetElement)
        0 * _

        expect:
        specs.empty
    }

    def 'emits one n-ary operation whose sub-target premises are the declared children, in declared order'() {
        ExecutableElement entry = noArgMethod()
        ExecutableElement build = noArgMethod()
        ExecutableElement nameSetter = singleArgMethod()
        ExecutableElement ageSetter = singleArgMethod()
        VariableElement nameParam = Mock()
        VariableElement ageParam = Mock()
        TypeMirror nameType = Mock()
        TypeMirror ageType = Mock()

        when:
        def specs = fluentBuilder.rules(Goals.assembling(targetType, ['name', 'age'] as Set, Nullability.NULLABLE), ctx).toList()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(targetElement)
        1 * ctx.membersOf(targetElement) >> { Stream.of(entry) }
        1 * ctx.isMethod(entry) >> true
        1 * ctx.isPrivate(entry) >> false
        1 * entry.simpleName >> nameOf('builder')
        1 * entry.parameters >> []
        1 * ctx.isStatic(entry) >> true
        1 * entry.returnType >> builderType
        1 * ctx.asTypeElement(builderType) >> Optional.of(builderElement)
        1 * ctx.isPrivate(builderElement) >> false
        3 * ctx.membersOf(builderElement) >> { Stream.of(build, nameSetter, ageSetter) }
        3 * ctx.isMethod(build) >> true
        3 * ctx.isPrivate(build) >> false
        3 * build.simpleName >> nameOf('build')
        1 * build.parameters >> []
        1 * build.returnType >> targetType
        2 * ctx.erasure(targetType) >> targetType
        1 * ctx.isAssignable(targetType, targetType) >> true
        2 * ctx.isMethod(nameSetter) >> true
        2 * ctx.isPrivate(nameSetter) >> false
        3 * nameSetter.simpleName >> nameOf('name')
        2 * nameSetter.parameters >> [nameParam]
        1 * nameSetter.returnType >> builderType
        4 * ctx.erasure(builderType) >> builderType
        2 * builderElement.asType() >> builderType
        2 * ctx.isAssignable(builderType, builderType) >> true
        1 * ctx.isMethod(ageSetter) >> true
        1 * ctx.isPrivate(ageSetter) >> false
        2 * ageSetter.simpleName >> nameOf('age')
        2 * ageSetter.parameters >> [ageParam]
        1 * ageSetter.returnType >> builderType
        1 * nameParam.asType() >> nameType
        1 * ctx.typeUse(nameType, nameParam) >> TypeUse.nonNull(nameType)
        1 * ageParam.asType() >> ageType
        1 * ctx.typeUse(ageType, ageParam) >> TypeUse.nonNull(ageType)
        1 * nameType.kind
        1 * nameType.toString() >> 'String'
        1 * ageType.kind
        1 * ageType.toString() >> 'String'
        1 * targetElement.simpleName >> nameOf('Person')
        1 * ctx.option('percolate.construction.preference') >> Optional.empty()
        0 * _

        expect:
        specs.size() == 1
        verifyAll(specs[0]) {
            codegen instanceof OperationCodegen
            premises.size() == 2
            premises*.name == ['name', 'age']
            premises.every { it.kind == Premise.Kind.MEMBER }
            kind == Rule.Kind.BUILD
            weight == Weights.EXPENSIVE
            label == 'Person.builder(String, String).build()'
        }
    }

    def 'renders one chained expression carrying a wrap marker at every continuation'() {
        ExecutableElement entry = noArgMethod()
        ExecutableElement build = noArgMethod()
        ExecutableElement nameSetter = singleArgMethod()
        VariableElement nameParam = Mock()
        TypeMirror nameType = Mock()
        Element enclosing = Mock()

        when:
        def spec = fluentBuilder.rules(Goals.assembling(targetType, ['name'] as Set), ctx).toList().first()
        def rendered = CodeBlock.of('$L\n', spec.codegen.render(byName([name: CodeBlock.of('$N', 'n')]))).toString()

        then:
        1 * ctx.asTypeElement(targetType) >> Optional.of(targetElement)
        1 * ctx.membersOf(targetElement) >> { Stream.of(entry) }
        1 * ctx.isMethod(entry) >> true
        1 * ctx.isPrivate(entry) >> false
        1 * entry.simpleName >> nameOf('builder')
        1 * entry.parameters >> []
        1 * ctx.isStatic(entry) >> true
        1 * entry.returnType >> builderType
        1 * ctx.asTypeElement(builderType) >> Optional.of(builderElement)
        1 * ctx.isPrivate(builderElement) >> false
        2 * ctx.membersOf(builderElement) >> { Stream.of(build, nameSetter) }
        2 * ctx.isMethod(build) >> true
        2 * ctx.isPrivate(build) >> false
        2 * build.simpleName >> nameOf('build')
        1 * build.parameters >> []
        1 * build.returnType >> targetType
        2 * ctx.erasure(targetType) >> targetType
        1 * ctx.isAssignable(targetType, targetType) >> true
        1 * ctx.isMethod(nameSetter) >> true
        1 * ctx.isPrivate(nameSetter) >> false
        2 * nameSetter.simpleName >> nameOf('name')
        2 * nameSetter.parameters >> [nameParam]
        1 * nameSetter.returnType >> builderType
        2 * ctx.erasure(builderType) >> builderType
        1 * builderElement.asType() >> builderType
        1 * ctx.isAssignable(builderType, builderType) >> true
        1 * nameParam.asType() >> nameType
        1 * ctx.typeUse(nameType, nameParam) >> TypeUse.nonNull(nameType)
        1 * nameType.kind
        1 * nameType.toString() >> 'String'
        2 * targetElement.simpleName >> nameOf('Person')
        1 * targetElement.enclosingElement >> enclosing
        1 * enclosing.accept({ it instanceof ElementVisitor }, null) >> ClassName.get('com.example', 'Person')
        1 * ctx.option('percolate.construction.preference') >> Optional.empty()
        0 * _

        expect:
        rendered.contains('com.example.Person.builder()')
        rendered.contains('.name(n)')
        rendered.contains('.build()')
    }

    // ---- the containment gate ------------------------------------------------------------------------------

    def 'setters matches when the declared children are a strict subset of the builder setters'() {
        ExecutableElement build = noArgMethod()
        ExecutableElement nameSetter = singleArgMethod()
        ExecutableElement ageSetter = singleArgMethod()
        ExecutableElement emailSetter = singleArgMethod()
        VariableElement nameParam = Mock()
        VariableElement ageParam = Mock()

        when:
        def matched = fluentBuilder.setters(builderElement, ['name', 'age'], ctx).get()

        then:
        2 * ctx.membersOf(builderElement) >> { Stream.of(build, nameSetter, ageSetter, emailSetter) }
        2 * ctx.isMethod(build) >> true
        2 * ctx.isPrivate(build) >> false
        2 * build.simpleName >> nameOf('build')
        2 * ctx.isMethod(nameSetter) >> true
        2 * ctx.isPrivate(nameSetter) >> false
        1 * nameSetter.simpleName >> nameOf('name')
        1 * nameSetter.parameters >> [nameParam]
        1 * nameSetter.returnType >> builderType
        1 * ctx.isMethod(ageSetter) >> true
        1 * ctx.isPrivate(ageSetter) >> false
        1 * ageSetter.simpleName >> nameOf('age')
        1 * ageSetter.parameters >> [ageParam]
        1 * ageSetter.returnType >> builderType
        4 * ctx.erasure(builderType) >> builderType
        2 * builderElement.asType() >> builderType
        2 * ctx.isAssignable(builderType, builderType) >> true
        1 * nameSetter.simpleName >> nameOf('name')
        0 * _

        expect:
        matched == [nameSetter, ageSetter]
    }

    def 'setters yields nothing when a declared child has no matching setter'() {
        ExecutableElement build = noArgMethod()
        ExecutableElement nameSetter = singleArgMethod()
        VariableElement nameParam = Mock()

        when:
        def matched = fluentBuilder.setters(builderElement, ['name', 'nickname'], ctx)

        then:
        2 * ctx.membersOf(builderElement) >> { Stream.of(build, nameSetter) }
        2 * ctx.isMethod(build) >> true
        2 * ctx.isPrivate(build) >> false
        2 * build.simpleName >> nameOf('build')
        2 * ctx.isMethod(nameSetter) >> true
        2 * ctx.isPrivate(nameSetter) >> false
        1 * nameSetter.simpleName >> nameOf('name')
        1 * nameSetter.parameters >> [nameParam]
        1 * nameSetter.returnType >> builderType
        2 * ctx.erasure(builderType) >> builderType
        1 * builderElement.asType() >> builderType
        1 * ctx.isAssignable(builderType, builderType) >> true
        1 * nameSetter.simpleName >> nameOf('name')
        0 * _

        expect:
        matched.empty
    }

    def 'setter rejects a method that does not return the builder'() {
        ExecutableElement notFluent = singleArgMethod()
        VariableElement param = Mock()

        when:
        def found = fluentBuilder.setter(builderElement, 'name', ctx)

        then:
        1 * ctx.membersOf(builderElement) >> { Stream.of(notFluent) }
        1 * ctx.isMethod(notFluent) >> true
        1 * ctx.isPrivate(notFluent) >> false
        1 * notFluent.simpleName >> nameOf('name')
        1 * notFluent.parameters >> [param]
        1 * notFluent.returnType >> targetType
        1 * ctx.erasure(targetType) >> targetType
        1 * builderElement.asType() >> builderType
        1 * ctx.erasure(builderType) >> builderType
        1 * ctx.isAssignable(targetType, builderType) >> false
        0 * _

        expect:
        found.empty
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

    def 'offer yields nothing when the builder has no build() producing the target, though its setters match'() {
        ExecutableElement entry = noArgMethod()
        ExecutableElement build = noArgMethod()

        when:
        def offered = fluentBuilder.offer(TypeUse.nonNull(targetType), targetElement, ['name'], ctx)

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
        offered.empty
    }

    // ---- member matching helpers, each exercised directly -----------------------------------------------------

    def 'methodNamed yields nothing for a member that is not a method'() {
        Element member = Mock()

        when:
        def found = fluentBuilder.methodNamed(member, 'builder', ctx)

        then:
        1 * ctx.isMethod(member) >> false
        0 * _

        expect:
        found.empty
    }

    def 'methodNamed yields nothing for a private method'() {
        ExecutableElement method = noArgMethod()

        when:
        def found = fluentBuilder.methodNamed(method, 'builder', ctx)

        then:
        1 * ctx.isMethod(method) >> true
        1 * ctx.isPrivate(method) >> true
        0 * _

        expect:
        found.empty
    }

    def 'methodNamed yields nothing when the name differs'() {
        ExecutableElement method = noArgMethod()

        when:
        def found = fluentBuilder.methodNamed(method, 'builder', ctx)

        then:
        1 * ctx.isMethod(method) >> true
        1 * ctx.isPrivate(method) >> false
        1 * method.simpleName >> nameOf('newBuilder')
        0 * _

        expect:
        found.empty
    }

    def 'methodNamed yields the method when it is a non-private match'() {
        ExecutableElement method = noArgMethod()

        when:
        def found = fluentBuilder.methodNamed(method, 'builder', ctx)

        then:
        1 * ctx.isMethod(method) >> true
        1 * ctx.isPrivate(method) >> false
        1 * method.simpleName >> nameOf('builder')
        0 * _

        expect:
        found.get().is(method)
    }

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

    def 'singleArgMethodNamed rejects a zero-parameter method'() {
        ExecutableElement method = noArgMethod()

        when:
        def found = fluentBuilder.singleArgMethodNamed(method, 'name', ctx)

        then:
        1 * ctx.isMethod(method) >> true
        1 * ctx.isPrivate(method) >> false
        1 * method.simpleName >> nameOf('name')
        1 * method.parameters >> []
        0 * _

        expect:
        found.empty
    }

    def 'singleArgMethodNamed accepts a one-parameter match'() {
        ExecutableElement method = singleArgMethod()

        when:
        def found = fluentBuilder.singleArgMethodNamed(method, 'name', ctx)

        then:
        1 * ctx.isMethod(method) >> true
        1 * ctx.isPrivate(method) >> false
        1 * method.simpleName >> nameOf('name')
        1 * method.parameters >> [Mock(VariableElement)]
        0 * _

        expect:
        found.get().is(method)
    }

    // ---- the fluent convention's own axes ---------------------------------------------------------------------

    def 'the fluent convention names the setter after the child itself'() {
        when:
        def name = fluentBuilder.setterName('name')

        then:
        0 * _

        expect:
        name == 'name'
    }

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

    def 'weight is EXPENSIVE when the preference is absent, so the constructor is preferred by default'() {
        when:
        def weight = fluentBuilder.weight(ctx)

        then:
        1 * ctx.option('percolate.construction.preference') >> Optional.empty()
        0 * _

        expect:
        weight == Weights.EXPENSIVE
    }

    def 'weight is STEP when the preference names the builder'() {
        when:
        def weight = fluentBuilder.weight(ctx)

        then:
        1 * ctx.option('percolate.construction.preference') >> Optional.of('builder')
        0 * _

        expect:
        weight == Weights.STEP
    }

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

    def 'premises pairs each declared child with the setter matched for it, by position'() {
        ExecutableElement nameSetter = singleArgMethod()
        ExecutableElement ageSetter = singleArgMethod()
        VariableElement nameParam = Mock()
        VariableElement ageParam = Mock()
        TypeMirror nameType = Mock()
        TypeMirror ageType = Mock()

        when:
        def premises = fluentBuilder.premises(['name', 'age'], [nameSetter, ageSetter], ctx)

        then:
        1 * nameSetter.parameters >> [nameParam]
        1 * ageSetter.parameters >> [ageParam]
        1 * nameParam.asType() >> nameType
        1 * ageParam.asType() >> ageType
        1 * ctx.typeUse(nameType, nameParam) >> TypeUse.nonNull(nameType)
        1 * ctx.typeUse(ageType, ageParam) >> TypeUse.nonNull(ageType)
        0 * _

        expect:
        premises*.name == ['name', 'age']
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
