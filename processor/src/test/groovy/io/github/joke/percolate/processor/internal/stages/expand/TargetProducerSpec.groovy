package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.Refusal
import io.github.joke.percolate.processor.internal.graph.Scope
import io.github.joke.percolate.processor.internal.graph.TargetLocation
import io.github.joke.percolate.processor.internal.graph.TargetNames
import io.github.joke.percolate.processor.internal.graph.TargetPath
import io.github.joke.percolate.processor.internal.graph.Value
import io.github.joke.percolate.processor.model.Bind
import io.github.joke.percolate.processor.model.GoalSpec
import io.github.joke.percolate.processor.model.GoalSpecFactory
import io.github.joke.percolate.processor.nullability.NullabilityResolver
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.DeclaredSource
import io.github.joke.percolate.spi.ExpansionStrategy
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Offer
import io.github.joke.percolate.spi.OperationSpec
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subject
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/**
 * {@link TargetProducer} unit-tested mock-only: enumerates the grounded specs a FREE target demand admits (design
 * D6/D9 of change {@code target-driven-engine}, decomposed out of {@code ExpandStage.Driver.expandFree} by
 * {@code decompose-engine-stages}).
 */
@Tag('unit')
class TargetProducerSpec extends Specification {

    ExpansionStrategy strategy = Mock()
    SourceCandidates sourceCandidates = Mock()
    Grounding grounding = Mock()
    ResolveCtx resolveCtx = Mock()
    NullabilityResolver resolver = Mock()
    TargetNames targetNames = Mock()
    Codegen codegen = Mock()
    TypeMirror valueType = Mock()
    Value pinned = Mock()

    // ---- produce: demand construction, strategy query, grounding, dedup ------------------------------------------

    def 'produce queries the strategies, grounds each spec, and deduplicates'() {
        Scope scope = Mock()
        def loc = new TargetLocation(TargetPath.of('address'))
        Value value = Mock()
        def producer = new TargetProducer([strategy], [(scope): GoalSpec.empty()], sourceCandidates, grounding,
                resolveCtx, resolver, new SpecDeduplicator(), targetNames)
        def spec0 = OperationSpec.of('a', codegen, 1, [], valueType, Nullability.NON_NULL)
        def spec1 = OperationSpec.of('b', codegen, 1, [], valueType, Nullability.NON_NULL)
        def source = new DeclaredSource(Mock(TypeMirror), Nullability.NULLABLE)

        when:
        def result = producer.produce(value, pinned)

        then:
        1 * value.scope >> scope
        1 * scope.bindingScope() >> scope
        1 * value.loc >> loc
        1 * value.type() >> valueType
        1 * value.nullness() >> Nullability.NON_NULL
        1 * strategy.expand({ demand ->
            verifyAll(demand) {
                targetType() == valueType
                targetNullness() == Nullability.NON_NULL
                it.source().get().is(source)
                !directive().present
                declaredChildren().empty
                declaredTarget().get() == "the target 'address'"
            }
        }, resolveCtx) >> Stream.of(Offer.of(spec0))
        1 * sourceCandidates.declaredSource(value, pinned) >> Optional.of(source)
        1 * targetNames.declaredTarget(value) >> Optional.of("the target 'address'")
        1 * grounding.ground(spec0, [source.type]) { it.empty } >> Stream.of(spec0, spec1)
        0 * _

        expect:
        result == [spec0, spec1]
    }

    def 'produce records each refusal grounding collects as inadmissible on the demanded value'() {
        Scope scope = Mock()
        def loc = new TargetLocation(TargetPath.of('address'))
        Value value = Mock()
        Subject subject = Mock()
        def producer = new TargetProducer([strategy], [(scope): GoalSpec.empty()], sourceCandidates, grounding,
                resolveCtx, resolver, new SpecDeduplicator(), targetNames)
        def spec0 = OperationSpec.of('a', codegen, 1, [], valueType, Nullability.NON_NULL)

        when:
        producer.produce(value, pinned)

        then:
        1 * value.scope >> scope
        1 * scope.bindingScope() >> scope
        1 * value.loc >> loc
        1 * value.type() >> valueType
        1 * value.nullness() >> Nullability.NON_NULL
        1 * strategy.expand({ it.targetType() == valueType }, resolveCtx) >> Stream.of(Offer.of(spec0))
        1 * sourceCandidates.declaredSource(value, pinned) >> Optional.empty()
        1 * targetNames.declaredTarget(value) >> Optional.of("the target 'address'")
        1 * grounding.ground(spec0, []) { it.empty } >> { args ->
            args[2].add(Offer.refusal(subject, 'nope'))
            Stream.empty()
        }
        1 * value.addInadmissible(new Refusal(subject, 'nope'))
        0 * _
    }

    def 'produce derives the demand\'s directive and declared children from the goal spec'() {
        Scope scope = Mock()
        def loc = new TargetLocation(TargetPath.of('address'))
        Value value = Mock()
        def goalSpecs = [(scope): new GoalSpecFactory().from(
                [bind('address', 'home.street'), bind('address.city', null)], [:], [:], [])]
        def producer = new TargetProducer([strategy], goalSpecs, sourceCandidates, grounding, resolveCtx, resolver, new SpecDeduplicator(), targetNames)

        when:
        producer.produce(value, pinned)

        then:
        1 * value.scope >> scope
        1 * scope.bindingScope() >> scope
        1 * value.loc >> loc
        1 * value.type() >> valueType
        1 * value.nullness() >> Nullability.NON_NULL
        1 * strategy.expand({ demand ->
            verifyAll(demand) {
                directive().present
                directive().get().sourcePath() == ['home', 'street']
                declaredChildren() == ['city'].toSet()
            }
        }, resolveCtx) >> Stream.empty()
        1 * sourceCandidates.declaredSource(value, pinned) >> Optional.empty()
        1 * targetNames.declaredTarget(value) >> Optional.of("the target 'address'")
        0 * _
    }

    def 'produce deduplicates grounded specs sharing a structural signature'() {
        Scope scope = Mock()
        def loc = new TargetLocation(TargetPath.of(''))
        Value value = Mock()
        def producer = new TargetProducer([strategy], [(scope): GoalSpec.empty()], sourceCandidates, grounding,
                resolveCtx, resolver, new SpecDeduplicator(), targetNames)
        def port = new Port('x', valueType, Nullability.NON_NULL)
        def spec = OperationSpec.of('dup', codegen, 1, [port], valueType, Nullability.NON_NULL)
        def sameSignature = OperationSpec.of('dup', codegen, 1, [port], valueType, Nullability.NON_NULL)

        when:
        def result = producer.produce(value, pinned)

        then:
        1 * value.scope >> scope
        1 * scope.bindingScope() >> scope
        1 * value.loc >> loc
        1 * value.type() >> valueType
        1 * value.nullness() >> Nullability.NON_NULL
        1 * strategy.expand({ it.targetType() == valueType }, resolveCtx) >> Stream.of(Offer.of(spec))
        1 * sourceCandidates.declaredSource(value, pinned) >> Optional.empty()
        1 * targetNames.declaredTarget(value) >> Optional.of("the target 'address'")
        1 * grounding.ground(spec, []) { it.empty } >> Stream.of(spec, sameSignature)
        0 * _

        expect:
        result == [spec]
    }

    // ---- pinnedSourcePath: the directive-pinned source segments at the value's target path ------------------------

    def 'constraintsFor returns the constraints a reader attached at the target path'() {
        def constraint = { candidate, boundPorts -> Optional.empty() }
        Scope scope = Mock()
        def loc = new TargetLocation(TargetPath.of('address'))
        Value value = Mock()
        def producer = new TargetProducer([strategy],
                [(scope): new GoalSpecFactory().from([], [:], ['address': [constraint]], [])],
                sourceCandidates, grounding, resolveCtx, resolver, new SpecDeduplicator(), targetNames)

        when:
        def constraints = producer.constraintsFor(value)

        then:
        1 * value.scope >> scope
        1 * scope.bindingScope() >> scope
        1 * value.loc >> loc
        0 * _

        expect:
        constraints == [constraint]
    }

    def 'pinnedSourcePath returns the split source segments of the binding at the target path'() {
        Scope scope = Mock()
        def loc = new TargetLocation(TargetPath.of('address'))
        Value value = Mock()
        def producer = new TargetProducer([strategy],
                [(scope): new GoalSpecFactory().from([bind('address', 'home.street')], [:], [:], [])],
                sourceCandidates, grounding, resolveCtx, resolver, new SpecDeduplicator(), targetNames)

        when:
        def path = producer.pinnedSourcePath(value)

        then:
        1 * value.scope >> scope
        1 * scope.bindingScope() >> scope
        1 * value.loc >> loc
        0 * _

        expect:
        path == ['home', 'street']
    }

    def 'pinnedSourcePath is empty when the binding has no source'() {
        Scope scope = Mock()
        def loc = new TargetLocation(TargetPath.of('address'))
        Value value = Mock()
        def producer = new TargetProducer([strategy],
                [(scope): new GoalSpecFactory().from([new Bind(['address'], [], Subjects.none())], [:], [:], [])],
                sourceCandidates, grounding, resolveCtx, resolver, new SpecDeduplicator(), targetNames)

        when:
        def path = producer.pinnedSourcePath(value)

        then:
        1 * value.scope >> scope
        1 * scope.bindingScope() >> scope
        1 * value.loc >> loc
        0 * _

        expect:
        path.empty
    }

    def 'pinnedSourcePath is empty when the value has no binding'() {
        Scope scope = Mock()
        def loc = new TargetLocation(TargetPath.of('ghost'))
        Value value = Mock()
        def producer = new TargetProducer([strategy], [(scope): GoalSpec.empty()], sourceCandidates, grounding,
                resolveCtx, resolver, new SpecDeduplicator(), targetNames)

        when:
        def path = producer.pinnedSourcePath(value)

        then:
        1 * value.scope >> scope
        1 * scope.bindingScope() >> scope
        1 * value.loc >> loc
        0 * _

        expect:
        path.empty
    }

    // ---- run: queries every strategy for one demand, returning every offer verbatim -------------------------------

    def 'run queries every strategy for one demand and collects every offer'() {
        ExpansionStrategy strategy0 = Mock()
        ExpansionStrategy strategy1 = Mock()
        def producer = new TargetProducer([strategy0, strategy1], [:], sourceCandidates, grounding, resolveCtx, resolver, new SpecDeduplicator(), targetNames)
        DemandView demand = Mock()
        def spec0 = OperationSpec.of('a', codegen, 1, [], valueType, Nullability.NON_NULL)
        Subject subject = Mock()

        when:
        def result = producer.run(demand, resolveCtx)

        then:
        1 * strategy0.expand(demand, resolveCtx) >> Stream.of(Offer.of(spec0))
        1 * strategy1.expand(demand, resolveCtx) >> Stream.of(Offer.refusal(subject, 'nope'))
        0 * _

        expect:
        result == [Offer.of(spec0), Offer.refusal(subject, 'nope')]
    }

    // ---- productionsOf: splits offers into productions, recording every refusal on value's inadmissible list ------

    def 'productionsOf collects productions and records each refusal as inadmissible on value'() {
        Value value = Mock()
        Subject subject = Mock()
        def spec0 = OperationSpec.of('a', codegen, 1, [], valueType, Nullability.NON_NULL)
        def spec1 = OperationSpec.of('b', codegen, 1, [], valueType, Nullability.NON_NULL)
        def offers = [Offer.of(spec0), Offer.refusal(subject, 'nope'), Offer.of(spec1)]

        when:
        def result = producer().productionsOf(offers, value)

        then:
        1 * value.addInadmissible(new Refusal(subject, 'nope'))
        0 * _

        expect:
        result == [spec0, spec1]
    }

    def 'productionsOf records nothing inadmissible when every offer is a production'() {
        Value value = Mock()
        def spec0 = OperationSpec.of('a', codegen, 1, [], valueType, Nullability.NON_NULL)

        when:
        def result = producer().productionsOf([Offer.of(spec0)], value)

        then:
        0 * _

        expect:
        result == [spec0]
    }

    private TargetProducer producer() {
        new TargetProducer([strategy], [:], sourceCandidates, grounding, resolveCtx, resolver, new SpecDeduplicator(), targetNames)
    }

    // ---- helpers ----------------------------------------------------------------------------------------------

    private Bind bind(final String target, final String source) {
        new Bind(target.split('\\.').toList(), source == null ? [] : source.split('\\.').toList(), Subjects.none())
    }
}
