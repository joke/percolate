package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Offer
import io.github.joke.percolate.spi.PortType
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subject
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/**
 * {@link Unifier} unit-tested mock-only over the {@link ResolveCtx} type-query seam: every {@link TypeMirror} is an
 * opaque, never-interrogated token. {@code unify}'s dispatch to {@code bindVariable}/{@code unifyApp} and
 * {@code unifyApp}'s per-argument recursion back into {@code unify} are the collaborator's genuine self-recursion
 * (design D4/D5 of change {@code decompose-engine-stages}) — isolated here with a {@code Spy} on the subject; every
 * other method ({@code bindVariable}, {@code isGroundable}, {@code unifyApp}'s own guards) is tested directly against
 * a mocked {@code ResolveCtx}. {@code bindVariable}'s bound consultation (design D6 of change
 * {@code decouple-engine-from-strategy-semantics}) is tested against a stubbed {@link PortType.Bound}.
 */
@Tag('unit')
class UnifierSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror sourceType = Mock()
    TypeUse source = TypeUse.nonNull(sourceType)
    TypeMirror concreteType = Mock()

    // ---- unify: depth bound, then dispatch to the sibling method for each template shape -----------------

    def 'unify aborts past the recursion bound without any ctx interaction'() {
        Unifier unifier = new Unifier(ctx)

        when:
        def result = unifier.unify(PortType.concrete(TypeUse.nonNull(concreteType)), source, [:], 33, [])

        then:
        0 * _

        expect:
        !result
    }

    def 'unify at exactly the recursion bound still dispatches on the template shape'() {
        Unifier unifier = new Unifier(ctx)

        when:
        def result = unifier.unify(PortType.concrete(TypeUse.nonNull(concreteType)), source, [:], 32, [])

        then:
        1 * ctx.fits(source, TypeUse.nonNull(concreteType)) >> true
        0 * _

        expect:
        result
    }

    def 'unify dispatches a Var template to bindVariable, returning its verdict'() {
        Unifier unifier = Spy(constructorArgs: [ctx])
        def bindings = [:]
        def refusals = []
        def template = PortType.variable(2)

        when:
        def result = unifier.unify(template, source, bindings, 5, refusals)

        then:
        1 * unifier.bindVariable(template, source, bindings, refusals) >> verdict
        1 * unifier._
        0 * _

        expect:
        result == verdict

        where:
        verdict << [true, false]
    }

    def 'unify dispatches an App template to unifyApp, returning its verdict'() {
        Unifier unifier = Spy(constructorArgs: [ctx])
        def template = PortType.app(Mock(TypeElement), [])
        def bindings = [:]
        def refusals = []

        when:
        def result = unifier.unify(template, source, bindings, 5, refusals)

        then:
        1 * unifier.unifyApp(template, source, bindings, 5, refusals) >> verdict
        1 * unifier._
        0 * _

        expect:
        result == verdict

        where:
        verdict << [true, false]
    }

    // ---- unify: Concrete template matches a source that fits, ignoring bindings ---------------------------------

    def 'unify a Concrete template asks if the source fits'() {
        Unifier unifier = new Unifier(ctx)

        when:
        def result = unifier.unify(PortType.concrete(TypeUse.nonNull(concreteType)), source, [:], 0, [])

        then:
        1 * ctx.fits(source, TypeUse.nonNull(concreteType)) >> same
        0 * _

        expect:
        result == same

        where:
        same << [true, false]
    }

    // ---- bindVariable: groundable/non-groundable, fresh/existing binding -----------------------------------

    def 'bindVariable refuses a non-groundable source'() {
        Unifier unifier = new Unifier(ctx)

        when:
        def result = unifier.bindVariable(PortType.variable(0), source, [:], [])

        then:
        1 * ctx.isDeclared(sourceType) >> false
        1 * ctx.isArray(sourceType) >> false
        0 * _

        expect:
        !result
    }

    def 'bindVariable stores a fresh binding for a groundable source'() {
        Unifier unifier = new Unifier(ctx)
        def bindings = [:]

        when:
        def result = unifier.bindVariable(PortType.variable(3), source, bindings, [])

        then:
        1 * ctx.isDeclared(sourceType) >> true
        0 * _

        expect:
        result
        bindings[3].is(source)
    }

    def 'bindVariable accepts a second source only with the same type and nullness: #what'() {
        Unifier unifier = new Unifier(ctx)
        def person = FakeType.declared('Person')

        when:
        def result = unifier.bindVariable(PortType.variable(1), TypeUse.nonNull(person), [1: existing], [])

        then:
        1 * ctx.isDeclared(person) >> true
        0 * _

        expect:
        result == consistent

        where:
        what              | existing                                       | consistent
        'equal'           | TypeUse.nonNull(FakeType.declared('Person'))   | true
        'other nullness'  | TypeUse.nullable(FakeType.declared('Person'))  | false
        'other type'      | TypeUse.nonNull(FakeType.declared('Employee')) | false
    }

    // ---- bindVariable: an unbound Var carries no Bound, so binding proceeds untouched -----------------------

    def 'bindVariable with no bound proceeds straight to binding, consulting nothing'() {
        Unifier unifier = new Unifier(ctx)
        def bindings = [:]

        when:
        def result = unifier.bindVariable(PortType.variable(0), source, bindings, [])

        then:
        1 * ctx.isDeclared(sourceType) >> true
        0 * _

        expect:
        result
        bindings[0].is(source)
    }

    // ---- bindVariable: a bound is consulted before binding, refusing (and recording) a rejected grounding ----

    def 'bindVariable accepts a groundable source its bound does not refuse, then binds it'() {
        Unifier unifier = new Unifier(ctx)
        PortType.Bound bound = { s, c -> Optional.empty() }
        def bindings = [:]
        def refusals = []

        when:
        def result = unifier.bindVariable(PortType.variable(0, bound), source, bindings, refusals)

        then:
        1 * ctx.isDeclared(sourceType) >> true
        0 * _

        expect:
        result
        bindings[0].is(source)
        refusals.empty
    }

    def 'bindVariable refuses a groundable source its bound rejects, recording the refusal and binding nothing'() {
        Unifier unifier = new Unifier(ctx)
        Subject subject = Mock()
        def refusal = Offer.refusal(subject, 'not an enum')
        PortType.Bound bound = { s, c -> Optional.of(refusal) }
        def bindings = [:]
        def refusals = []

        when:
        def result = unifier.bindVariable(PortType.variable(0, bound), source, bindings, refusals)

        then:
        1 * ctx.isDeclared(sourceType) >> true
        0 * _

        expect:
        !result
        bindings == [:]
        refusals == [refusal]
    }

    // ---- isGroundable: declared or array, never neither ------------------------------------------------------

    def 'isGroundable is true for a declared source, without asking whether it is an array'() {
        Unifier unifier = new Unifier(ctx)

        when:
        def result = unifier.isGroundable(source)

        then:
        1 * ctx.isDeclared(sourceType) >> true
        0 * _

        expect:
        result
    }

    def 'isGroundable is true for a non-declared array source'() {
        Unifier unifier = new Unifier(ctx)

        when:
        def result = unifier.isGroundable(source)

        then:
        1 * ctx.isDeclared(sourceType) >> false
        1 * ctx.isArray(sourceType) >> true
        0 * _

        expect:
        result
    }

    def 'isGroundable is false for a source that is neither declared nor an array'() {
        Unifier unifier = new Unifier(ctx)

        when:
        def result = unifier.isGroundable(source)

        then:
        1 * ctx.isDeclared(sourceType) >> false
        1 * ctx.isArray(sourceType) >> false
        0 * _

        expect:
        !result
    }

    // ---- unifyApp: guards short-circuit before any argument is unified ----------------------------------------

    def 'unifyApp never unifies a non-declared source, checking nothing further'() {
        Unifier unifier = new Unifier(ctx)

        when:
        def result = unifier.unifyApp(PortType.app(Mock(TypeElement), [PortType.variable(0)]), source, [:], 0, [])

        then:
        1 * ctx.isDeclared(sourceType) >> false
        0 * _

        expect:
        !result
    }

    def 'unifyApp never unifies a source that is no subtype of the template'() {
        Unifier unifier = new Unifier(ctx)
        TypeElement erasureElement = Mock()
        def template = PortType.app(erasureElement, [PortType.variable(0)])

        when:
        def result = unifier.unifyApp(template, source, [:], 0, [])

        then:
        1 * ctx.isDeclared(sourceType) >> true
        1 * ctx.asSuper(source, erasureElement) >> Optional.empty()
        0 * _

        expect:
        !result
    }

    def 'unifyApp never unifies a source with a different number of type arguments, such as a raw type'() {
        Unifier unifier = new Unifier(ctx)
        TypeElement erasureElement = Mock()
        def template = PortType.app(erasureElement, [PortType.variable(0)])

        when:
        def result = unifier.unifyApp(template, source, [:], 0, [])

        then:
        1 * ctx.isDeclared(sourceType) >> true
        1 * ctx.asSuper(source, erasureElement) >> Optional.of(TypeUse.nonNull(sourceType))
        0 * _

        expect:
        !result
    }

    def 'asTemplate describes a source of a subtype as the type of the template'() {
        Unifier unifier = new Unifier(ctx)
        TypeElement erasureElement = Mock()
        def described = TypeUse.nonNull(Mock(TypeMirror), TypeUse.nullable(concreteType))

        when:
        def result = unifier.asTemplate(PortType.app(erasureElement, [PortType.variable(0)]), source)

        then:
        1 * ctx.isDeclared(sourceType) >> true
        1 * ctx.asSuper(source, erasureElement) >> Optional.of(described)
        0 * _

        expect:
        result.get().is(described)
    }

    // ---- unifyApp: the matching path recurses into unify per argument (self-recursion, isolated by Spy) ----
    // asTemplate is stubbed on the spy so each feature exercises only unifyApp's own recursion; its checks are covered
    // by the feature methods above, which run it for real.

    def 'unifyApp unifies a single-argument template by recursing into unify at depth + 1'() {
        TypeElement erasureElement = Mock()
        TypeMirror argType = Mock()
        def argSource = TypeUse.nullable(Mock(TypeMirror))
        def described = TypeUse.nonNull(sourceType, argSource)
        Unifier unifier = Spy(constructorArgs: [ctx])
        def argTemplate = PortType.concrete(TypeUse.nonNull(argType))
        def template = PortType.app(erasureElement, [argTemplate])
        def bindings = [:]
        def refusals = []

        when:
        def result = unifier.unifyApp(template, source, bindings, 0, refusals)

        then:
        1 * unifier.asTemplate(template, source) >> Optional.of(described)
        1 * unifier.unify(argTemplate, argSource, bindings, 1, refusals) >> true
        1 * unifier._
        0 * _

        expect:
        result
    }

    def 'unifyApp short-circuits on the first argument that fails to unify, never checking the rest'() {
        TypeElement erasureElement = Mock()
        def firstArgSource = TypeUse.nonNull(Mock(TypeMirror))
        def described = TypeUse.nonNull(sourceType, firstArgSource, TypeUse.nonNull(Mock(TypeMirror)))
        Unifier unifier = Spy(constructorArgs: [ctx])
        def firstTemplate = PortType.variable(0)
        def secondTemplate = PortType.variable(1)
        def template = PortType.app(erasureElement, [firstTemplate, secondTemplate])
        def bindings = [:]
        def refusals = []

        when:
        def result = unifier.unifyApp(template, source, bindings, 0, refusals)

        then:
        1 * unifier.asTemplate(template, source) >> Optional.of(described)
        1 * unifier.unify(firstTemplate, firstArgSource, bindings, 1, refusals) >> false
        1 * unifier._
        0 * _

        expect:
        !result
    }
}
