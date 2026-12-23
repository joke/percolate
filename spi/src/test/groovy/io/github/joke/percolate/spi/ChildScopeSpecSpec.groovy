package io.github.joke.percolate.spi

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/**
 * {@link ChildScopeSpec} is a plain {@code @Value} data carrier for a scope-owning operation's child-scope
 * declaration: the four-argument constructor for a fully-known (concrete) child, and the
 * {@link ChildScopeSpec#lifted} factory for a functor-lift child whose element-in is a type-variable template
 * grounded later by the engine (the {@code elementIn} field is seeded with the concrete {@code elementOut} as a
 * representative placeholder until then). Unit-tested over opaque {@link TypeMirror} tokens and a real
 * {@link PortType}; no javac.
 */
@Tag('unit')
class ChildScopeSpecSpec extends Specification {

    TypeMirror elementIn = Mock()
    TypeMirror elementOut = Mock()
    PortType elementInTemplate = PortType.variable(0)

    def 'the concrete constructor carries both element types and nullnesses, with no templates'() {
        when:
        def spec = new ChildScopeSpec(elementIn, Nullability.NON_NULL, elementOut, Nullability.NULLABLE)

        then:
        0 * _

        expect:
        spec.elementIn.is(elementIn)
        spec.elementInNullness == Nullability.NON_NULL
        spec.elementOut.is(elementOut)
        spec.elementOutNullness == Nullability.NULLABLE
        spec.elementInTemplate == null
        spec.elementOutTemplate == null
        !spec.ownerBinding
    }

    def 'lifted seeds elementIn with the concrete elementOut and carries the elementInTemplate'() {
        when:
        def spec = ChildScopeSpec.lifted(elementInTemplate, Nullability.NON_NULL, elementOut, Nullability.NULLABLE)

        then:
        0 * _

        expect:
        spec.elementIn.is(elementOut)
        spec.elementInNullness == Nullability.NON_NULL
        spec.elementOut.is(elementOut)
        spec.elementOutNullness == Nullability.NULLABLE
        spec.elementInTemplate.is(elementInTemplate)
        spec.elementOutTemplate == null
        !spec.ownerBinding
    }

    def 'withOwnerBinding maps the present value to a result that can be null, with the binding of the owner'() {
        when:
        def spec = ChildScopeSpec.withOwnerBinding(elementIn, elementOut)

        then:
        0 * _

        expect:
        verifyAll(spec) {
            it.elementIn.is(this.elementIn)
            elementInNullness == Nullability.NON_NULL
            it.elementOut.is(this.elementOut)
            elementOutNullness == Nullability.NULLABLE
            it.elementInTemplate == null
            elementOutTemplate == null
            ownerBinding
        }
    }

    // A child scope is a value too: the engine compares specs while pruning over-emitted offers.
    def 'a child scope is a value: equal by fields, hashing alike, printing its nullnesses'() {
        def scope = new ChildScopeSpec(elementIn, Nullability.NON_NULL, elementOut, Nullability.NULLABLE)
        def same = new ChildScopeSpec(elementIn, Nullability.NON_NULL, elementOut, Nullability.NULLABLE)
        def other = new ChildScopeSpec(elementOut, Nullability.NON_NULL, elementIn, Nullability.NULLABLE)

        when:
        def equal = scope == same
        def unequal = scope != other

        then:
        0 * _

        expect:
        equal
        unequal
        scope.hashCode() == same.hashCode()
        scope.toString().contains('NULLABLE')
    }
}
