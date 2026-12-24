package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.processor.internal.graph.AccessPath
import io.github.joke.percolate.processor.internal.graph.AddValue
import io.github.joke.percolate.processor.internal.graph.ChildScope
import io.github.joke.percolate.processor.internal.graph.InputDecl
import io.github.joke.percolate.processor.internal.graph.Location
import io.github.joke.percolate.processor.internal.graph.MapperGraph
import io.github.joke.percolate.processor.internal.graph.Operation
import io.github.joke.percolate.processor.internal.graph.PortBinding
import io.github.joke.percolate.processor.internal.graph.Scope
import io.github.joke.percolate.processor.internal.graph.SourceLocation
import io.github.joke.percolate.processor.internal.graph.Value
import io.github.joke.percolate.processor.internal.graph.Visibility
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.Directive
import io.github.joke.percolate.spi.ExpansionStrategy
import io.github.joke.percolate.spi.Offer
import io.github.joke.percolate.spi.OperationSpec
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subject
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/**
 * {@link SourcePathDescender} unit-tested mock-only: {@code materialiseRoot} and {@code descend} directly (no
 * sibling calls), {@code leaves}, {@code descendAll} and {@code descendSegment} via a {@code Spy} isolating their sibling
 * delegation (design D1/D2 of change {@code forward-target-bound-accessor-descent}, decomposed by
 * {@code decompose-engine-stages}).
 */
@Tag('unit')
class SourcePathDescenderSpec extends Specification {

    List<ExpansionStrategy> strategies = []
    ResolveCtx resolveCtx = Mock()
    MapperGraph graph = Mock()
    Applier applier = Mock()
    OperationLander operationLander = Mock()

    // ---- element: the source of a null-safe mapping -------------------------------------------

    def 'element materialises the element input of the child'() {
        def descender = new SourcePathDescender(
                strategies, resolveCtx, graph, applier, operationLander, new SpecDeduplicator())
        ChildScope child = Mock()
        TypeMirror type = Mock()
        Location location = Mock()
        Value landed = Mock()

        when:
        def result = descender.element(child)

        then:
        1 * child.elementInput >> new InputDecl(location, TypeUse.nonNull(type), 'u', Visibility.LOCAL)
        1 * applier.apply(graph, new AddValue(child, location, TypeUse.nonNull(type))) >> landed
        0 * _

        expect:
        result.is(landed)
    }

    // ---- leaves: forward descent from the scope-input root, isolated via Spy from its siblings ------------

    def 'leaves with no segments has no source, touching no collaborator'() {
        def descender = spyDescender()
        Scope scope = Mock()

        when:
        def result = descender.leaves(scope, [], Optional.empty())

        then:
        1 * descender._
        0 * _

        expect:
        result.empty
    }

    def 'leaves with a single segment returns just the materialised root'() {
        def descender = spyDescender()
        Scope scope = Mock()
        Value root = Mock()

        when:
        def result = descender.leaves(scope, ['person'], Optional.empty())

        then:
        1 * descender.materialiseRoot(scope, 'person') >> Optional.of(root)
        1 * descender._
        0 * _

        expect:
        result == [root]
    }

    def 'leaves is empty when the root does not materialise'() {
        def descender = spyDescender()
        Scope scope = Mock()
        Optional<Directive> directive = Optional.empty()

        when:
        def result = descender.leaves(scope, ['ghost', 'firstName'], directive)

        then:
        1 * descender.materialiseRoot(scope, 'ghost') >> Optional.empty()
        1 * descender.descendAll(scope, [], ['ghost', 'firstName'], directive)
        1 * descender._
        0 * _

        expect:
        result.empty
    }

    def 'leaves descends each further segment from all Values of the previous one'() {
        def descender = spyDescender()
        Scope scope = Mock()
        Value root = Mock()
        Value getter = Mock()
        Value field = Mock()
        Value leaf = Mock()
        Optional<Directive> directive = Optional.empty()

        when:
        def result = descender.leaves(scope, ['p', 'a', 'b'], directive)

        then:
        1 * descender.materialiseRoot(scope, 'p') >> Optional.of(root)
        1 * descender.descendAll(scope, [root], ['p', 'a'], directive) >> [getter, field]
        1 * descender.descendAll(scope, [getter, field], ['p', 'a', 'b'], directive) >> [leaf]
        1 * descender._
        0 * _

        expect:
        result == [leaf]
    }

    def 'descendAll joins the Values of all parents and drops duplicates'() {
        def descender = spyDescender()
        Scope scope = Mock()
        Value parent0 = Mock()
        Value parent1 = Mock()
        Value shared = Mock()
        Value other = Mock()
        Optional<Directive> directive = Optional.empty()

        when:
        def result = descender.descendAll(scope, [parent0, parent1], ['p', 'a'], directive)

        then:
        1 * descender.descendSegment(scope, parent0, ['p', 'a'], directive) >> Stream.of(shared)
        1 * descender.descendSegment(scope, parent1, ['p', 'a'], directive) >> Stream.of(shared, other)
        1 * descender._
        0 * _

        expect:
        result == [shared, other]
    }

    // ---- materialiseRoot: the scope-input LEAF for the path's first segment ---------------------------------------

    def 'materialiseRoot applies the matching input declaration as a Value'() {
        def descender = descender()
        Scope scope = Mock()
        InputDecl decl = Mock()
        Location loc = Mock()
        TypeMirror type = Mock()
        Value root = Mock()

        when:
        def result = descender.materialiseRoot(scope, 'person')

        then:
        1 * scope.inputDecls() >> Stream.of(decl)
        2 * decl.location >> loc
        1 * loc.slotName() >> 'person'
        1 * decl.use >> TypeUse.nonNull(type)
        1 * applier.apply(graph, new AddValue(scope, loc, TypeUse.nonNull(type))) >> root
        0 * _

        expect:
        result.get().is(root)
    }

    def 'materialiseRoot is empty when no input declares the segment'() {
        def descender = descender()
        Scope scope = Mock()
        InputDecl decl = Mock()
        Location loc = Mock()

        when:
        def result = descender.materialiseRoot(scope, 'ghost')

        then:
        1 * scope.inputDecls() >> Stream.of(decl)
        1 * decl.location >> loc
        1 * loc.slotName() >> 'person'
        0 * _

        expect:
        result.empty
    }

    // ---- descendSegment: lands every accessor for the segment, isolated via Spy from its siblings ---------------

    def 'descendSegment lands each different accessor and returns the Value of each'() {
        def descender = spyDescender()
        Scope scope = Mock()
        Value parent = Mock()
        def parentUse = TypeUse.nonNull(Mock(TypeMirror))
        def getterUse = TypeUse.nullable(Mock(TypeMirror))
        def fieldUse = TypeUse.nonNull(Mock(TypeMirror))
        Codegen codegen = Mock()
        def port = new Port('self', parentUse)
        def getter = OperationSpec.of('getX', codegen, 1, [port], getterUse)
        def duplicate = OperationSpec.of('getX', codegen, 1, [port], getterUse)
        def field = OperationSpec.of('x', codegen, 3, [port], fieldUse)
        def childLoc = new SourceLocation(new AccessPath(['person', 'x']))
        Value getterValue = Mock()
        Value fieldValue = Mock()
        Optional<Directive> directive = Optional.empty()

        when:
        def result = descender.descendSegment(scope, parent, ['person', 'x'], directive).toList()

        then:
        1 * parent.use >> parentUse
        1 * descender.descend({ demand ->
            verifyAll(demand) {
                demand.parent() == parentUse
                segment() == 'x'
            }
        }, resolveCtx) >> [getter, duplicate, field]
        1 * descender.land(getter, parent, new AddValue(scope, childLoc, getterUse)) >> Optional.of(getterValue)
        1 * descender.land(field, parent, new AddValue(scope, childLoc, fieldUse)) >> Optional.of(fieldValue)
        1 * descender._
        0 * _

        expect:
        result == [getterValue, fieldValue]
    }

    def 'land binds the parent to the port of the accessor and returns the produced Value'() {
        def descender = descender()
        Value parent = Mock()
        def port = new Port('self', TypeUse.nonNull(Mock(TypeMirror)))
        def accessor = OperationSpec.of('getX', Mock(Codegen), 1, [port], TypeUse.nonNull(Mock(TypeMirror)))
        def output = new AddValue(Mock(Scope), Mock(Location), accessor.output)
        def reused = new AddValue(Mock(Scope), Mock(Location), port.use)
        Operation operation = Mock()
        Value source = Mock()

        when:
        def result = descender.land(accessor, parent, output)

        then:
        1 * operationLander.reuse(parent) >> reused
        1 * operationLander.landOperation(accessor, [new PortBinding(port, reused)], output) >> operation
        1 * graph.outputOf(operation) >> Optional.of(source)
        0 * _

        expect:
        result.get().is(source)
    }

    // ---- descend: queries every strategy for one accessor demand, no sibling call ----------------------------------

    def 'descend queries every strategy for one accessor demand and unwraps every production'() {
        ExpansionStrategy strategy0 = Mock()
        ExpansionStrategy strategy1 = Mock()
        def descender = new SourcePathDescender([strategy0, strategy1], resolveCtx, graph, applier, operationLander, new SpecDeduplicator())
        DescendView demand = Mock()
        Codegen codegen = Mock()
        TypeMirror type = Mock()
        def spec0 = OperationSpec.of('a', codegen, 1, [], TypeUse.nonNull(type))
        def spec1 = OperationSpec.of('b', codegen, 1, [], TypeUse.nonNull(type))

        when:
        def result = descender.descend(demand, resolveCtx)

        then:
        1 * strategy0.descend(demand, resolveCtx) >> Stream.of(Offer.of(spec0))
        1 * strategy1.descend(demand, resolveCtx) >> Stream.of(Offer.of(spec1))
        0 * _

        expect:
        result == [spec0, spec1]
    }

    def 'descend drops a refusal (no accessor refuses today, but a decline stays silence, not a diagnostic)'() {
        ExpansionStrategy strategy0 = Mock()
        ExpansionStrategy strategy1 = Mock()
        def descender = new SourcePathDescender([strategy0, strategy1], resolveCtx, graph, applier, operationLander, new SpecDeduplicator())
        DescendView demand = Mock()
        Codegen codegen = Mock()
        TypeMirror type = Mock()
        Subject subject = Mock()
        def spec0 = OperationSpec.of('a', codegen, 1, [], TypeUse.nonNull(type))

        when:
        def result = descender.descend(demand, resolveCtx)

        then:
        1 * strategy0.descend(demand, resolveCtx) >> Stream.of(Offer.of(spec0))
        1 * strategy1.descend(demand, resolveCtx) >> Stream.of(Offer.refusal(subject, 'nope'))
        0 * _

        expect:
        result == [spec0]
    }

    // ---- helpers ----------------------------------------------------------------------------------------------

    private SourcePathDescender descender() {
        new SourcePathDescender(strategies, resolveCtx, graph, applier, operationLander, new SpecDeduplicator())
    }

    private SourcePathDescender spyDescender() {
        Spy(SourcePathDescender, constructorArgs:
                [strategies, resolveCtx, graph, applier, operationLander, new SpecDeduplicator()])
    }
}
