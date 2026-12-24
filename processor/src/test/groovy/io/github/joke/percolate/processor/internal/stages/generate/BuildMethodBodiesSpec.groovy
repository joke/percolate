package io.github.joke.percolate.processor.internal.stages.generate

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.lib.javapoet.ArrayTypeName
import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.HelperStyle
import io.github.joke.percolate.processor.MemberVisibility
import io.github.joke.percolate.processor.NullnessOptions
import io.github.joke.percolate.processor.ProcessorOptions
import io.github.joke.percolate.processor.internal.graph.AccessPath
import io.github.joke.percolate.processor.internal.graph.AddOperation
import io.github.joke.percolate.processor.internal.graph.AddValue
import io.github.joke.percolate.processor.internal.graph.ChildScope
import io.github.joke.percolate.processor.internal.graph.ChildScopeDecl
import io.github.joke.percolate.processor.internal.graph.ElementLocation
import io.github.joke.percolate.processor.internal.graph.ExtractedPlan
import io.github.joke.percolate.processor.internal.graph.InputDecl
import io.github.joke.percolate.processor.internal.graph.Location
import io.github.joke.percolate.processor.internal.graph.MapperGraph
import io.github.joke.percolate.processor.internal.graph.MethodScope
import io.github.joke.percolate.processor.internal.graph.Operation
import io.github.joke.percolate.processor.internal.graph.PortBinding
import io.github.joke.percolate.processor.internal.graph.Scope
import io.github.joke.percolate.processor.internal.graph.SourceLocation
import io.github.joke.percolate.processor.internal.graph.TargetLocation
import io.github.joke.percolate.processor.internal.graph.TargetPath
import io.github.joke.percolate.processor.internal.graph.Value
import io.github.joke.percolate.processor.model.MapperShape
import io.github.joke.percolate.processor.test.FakeElements
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.BodyCodegen
import io.github.joke.percolate.spi.BodyRenderContext
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.MethodCandidate
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.Receiver
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.ScopeCodegen
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.SourceVersion
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/**
 * {@link BuildMethodBodies} seam, unit-tested directly: {@code build}/{@code renderMethod} are pure wiring,
 * exercised over mocked collaborators (design {@code decompose-engine-stages}, Phase 3 — the codegen exemplar).
 * Method bodies are emitted untagged here; whole-method docTag bracketing now lives on the {@code MethodSpec}
 * builder in {@link AssembleMapperType} (change {@code doc-tag-whole-methods}). {@link BuildMethodBodies.Walk}'s
 * own assembly logic is covered by {@link WalkSpec}.
 */
@Tag('unit')
class BuildMethodBodiesSpec extends Specification {

    ResolvedMethod method = FakeElements.resolved(FakeElements.method('map', Mock(TypeMirror)))
    ResolveCtx resolveCtx = Mock()

    def 'build returns no bodies when the shape is absent'() {
        def ctx = new MapperContext(Mock(TypeElement))
        ctx.plan = Mock(ExtractedPlan)

        when:
        def result = engine().build(ctx)

        then:
        0 * _

        expect:
        result.bodies.empty
    }

    def 'build returns no bodies when the plan is absent'() {
        def ctx = new MapperContext(Mock(TypeElement))
        ctx.shape = new MapperShape(Mock(TypeElement), [method])
        ctx.resolveCtx = resolveCtx

        when:
        def result = engine().build(ctx)

        then:
        0 * _

        expect:
        result.bodies.empty
    }

    def 'build returns no bodies when the resolveCtx is absent'() {
        def ctx = new MapperContext(Mock(TypeElement))
        ctx.shape = new MapperShape(Mock(TypeElement), [method])
        ctx.plan = Mock(ExtractedPlan)

        when:
        def result = engine().build(ctx)

        then:
        0 * _

        expect:
        result.bodies.empty
    }

    def 'build renders one body per abstract method when shape, graph, and resolveCtx are all present'() {
        def graph = new MapperGraph()
        def scope = new MethodScope(method)
        def root = graph.apply(new AddValue(scope, new TargetLocation(TargetPath.of('')), TypeUse.nonNull(Mock(TypeMirror))))
        graph.markReturnRoot(root)
        graph.apply(new AddOperation('supply', { inputs -> CodeBlock.of('x') } as OperationCodegen, 1, false, [],
                new AddValue(scope, new TargetLocation(TargetPath.of('')), TypeUse.nonNull(Mock(TypeMirror))),
                Optional.empty(), [] as Set, [], Optional.empty()))
        def ctx = new MapperContext(Mock(TypeElement))
        ctx.shape = new MapperShape(Mock(TypeElement), [method])
        ctx.plan = ExtractedPlan.extract(graph)
        ctx.resolveCtx = resolveCtx

        when:
        def result = engine().build(ctx)

        then:
        0 * _

        expect:
        result.bodies.size() == 1
        result.bodies[0].method.is(method)
        result.bodies[0].body.toString() == 'return x;\n'
        result.members.empty
    }

    // Two operations of one plan that map the same element share its scope, but each one renders its own lambda. Both
    // lambdas read the same local of that scope, thus each one must declare it with a name of its own.
    def 'two chosen operations that use one element scope render two lambdas, each with its own variables'() {
        def graph = new MapperGraph()
        def element = FakeType.declared('Person')
        def namesType = FakeType.declared('Names')
        def viewsType = FakeType.declared('Views')
        def idType = FakeType.declared('Id')
        def scope = new MethodScope(method)
        def list = value(scope, new SourceLocation(AccessPath.of('in')), FakeType.declared('List'))
        def names = value(scope, step(), namesType)
        def views = value(scope, step(), viewsType)
        def pair = value(scope, new TargetLocation(TargetPath.of('')), FakeType.declared('Pair'))
        def operations = [
                mapping(graph, 'names', list, names, element, FakeType.declared('Name')),
                mapping(graph, 'views', list, views, element, FakeType.declared('View'))]
        def results = operations.collect { graph.elementResultOf(it).get() }
        def person = value(results[0].scope, new ElementLocation(), element)
        def id = value(results[0].scope, new SourceLocation(new AccessPath(['person', 'id'])), idType)
        operation(graph, 'id', [person], id) { "${it[0]}.id()" }
        operation(graph, 'name', [id, id], asDelta(results[0])) { "new Name(${it.join(', ')})" }
        operation(graph, 'view', [id, id], asDelta(results[1])) { "new View(${it.join(', ')})" }
        operation(graph, 'pair', [names, views], pair) { "new Pair(${it.join(', ')})" }
        graph.markReturnRoot(graph.apply(pair))
        def ctx = new MapperContext(Mock(TypeElement))
        ctx.shape = new MapperShape(Mock(TypeElement), [method])
        ctx.plan = ExtractedPlan.extract(graph)
        ctx.resolveCtx = resolveCtx

        when:
        def result = engine(true).build(ctx)

        then:
        2 * resolveCtx.isArray(element) >> false
        1 * resolveCtx.isArray(namesType) >> false
        1 * resolveCtx.isArray(viewsType) >> false
        4 * resolveCtx.isArray(idType) >> false
        0 * _

        expect:
        results[0].scope.is(results[1].scope)
        result.bodies[0].body.toString() == '''\
            var value = in.names(person -> {
              var id = person.id();
              return new Name(id, id);
            });
            var value_ = in.views(person_ -> {
              var id_ = person_.id();
              return new View(id_, id_);
            });
            return new Pair(value, value_);
            '''.stripIndent()
    }

    // ---- helpers ----------------------------------------------------------------------------------------------

    private static TargetLocation step() {
        new TargetLocation(TargetPath.of('')).asStep()
    }

    private static AddValue value(final Scope scope, final Location location, final TypeMirror type) {
        new AddValue(scope, location, TypeUse.nonNull(type))
    }

    private static AddValue asDelta(final Value value) {
        new AddValue(value.scope, value.loc, value.use)
    }

    private static Operation mapping(
            final MapperGraph graph, final String name, final AddValue source, final AddValue output,
            final TypeMirror element, final TypeMirror result) {
        def codegen = { operand, var, body -> CodeBlock.of('$L.$L($N -> $L)', operand, name, var, body) } as ScopeCodegen
        def child = new ChildScopeDecl(TypeUse.nonNull(element), TypeUse.nonNull(result), false)
        graph.apply(new AddOperation(name, codegen, 1, false, [port('source', source)], output,
                Optional.of(child), [] as Set, [], Optional.empty()))
    }

    private static Operation operation(
            final MapperGraph graph, final String name, final List<AddValue> sources, final AddValue output,
            final Closure<String> render) {
        def ports = sources.withIndex().collect { source, index -> port("p$index", source) }
        def codegen = { IncomingValues inputs ->
            CodeBlock.of('$L', render(sources.indices.collect { inputs.byGroupPosition(it).toString() }))
        } as OperationCodegen
        graph.apply(new AddOperation(name, codegen, 1, false, ports, output, Optional.empty(), [] as Set, [],
                Optional.empty()))
    }

    private static PortBinding port(final String name, final AddValue source) {
        new PortBinding(new Port(name, TypeUse.nonNull(source.use.type)), source)
    }

    private static BuildMethodBodies engine(final boolean localsVar = false) {
        def options = ProcessorOptions.builder()
                .debugGraphs(false)
                .nullness(new NullnessOptions([] as Set, [] as Set, Nullability.NON_NULL, false))
                .localsFinal(false)
                .localsVar(localsVar)
                .parametersFinal(false)
                .methodsFinal(false)
                .classesFinal(false)
                .docTags(false)
                .raw([:])
                .build()
        new BuildMethodBodies(options, SourceVersion.RELEASE_11, new HoistPlanFactory(),
                new MemberPlanFactory(new HoistPlanFactory(), new HelperStyle(MemberVisibility.PRIVATE, true)), new BodyRenderContextFactory())
    }
}

/**
 * {@link BuildMethodBodies.Walk} unit-tested by mocking {@link MapperGraph}/{@link ExtractedPlan}/{@link HoistPlan}/
 * {@link TypeNameRenderer} — the pure assembly logic behind one method body, isolated from the irreducible
 * compiler-backed {@code TypeName.get(mirror)} leaf (design D7 of change {@code decompose-engine-stages}). Methods
 * that recurse into siblings ({@code renderInline}) are isolated with a {@code Spy}, per the {@code Grounding}
 * precedent (design D5): the recursion is genuinely self-referential over the plan's structure, not a separable
 * collaborator.
 */
@Tag('unit')
class WalkSpec extends Specification {

    MapperGraph graph = Mock()
    ExtractedPlan plan = Mock()
    HoistPlan hoist = Mock()
    MemberPlan memberPlan = Mock()
    LocalStyle style = new LocalStyle(false, false)
    TypeNameRenderer typeNameRenderer = Mock()
    ResolveCtx resolveCtx = Mock()
    SourceVersion sourceVersion = SourceVersion.RELEASE_11

    // ---- renderLeaf: a bare leaf renders its bound lambda var or its source segment name -------------------------

    def 'renderLeaf renders a source-path leaf by its first segment name'() {
        def walk = walk()
        Value value = Mock()

        when:
        def result = walk.renderLeaf(value)

        then: 'getLoc is read three times — the element check, the instanceof check and the cast'
        3 * value.loc >> new SourceLocation(AccessPath.of('in'))
        0 * _

        expect:
        result.toString() == 'in'
    }

    def 'an element leaf of an enclosing child renders the lambda variable of that child'() {
        def walk = walk()
        ChildScope inner = Mock()
        ChildScope outer = Mock()
        InputDecl innerInput = Mock()
        InputDecl outerInput = Mock()
        def element = new ElementLocation('u')
        walk.lambdaVars.put(outer, CodeBlock.of('user'))

        when:
        def result = walk.lambdaVariable(inner, element)

        then:
        1 * inner.elementInput >> innerInput
        1 * innerInput.location >> new ElementLocation('<element>')
        1 * inner.parent() >> Optional.of(outer)
        1 * outer.elementInput >> outerInput
        1 * outerInput.location >> element
        0 * _

        expect:
        result.toString() == 'user'
    }

    def 'renderLeaf fails fast for an unproducible leaf with neither a bound lambda var nor a source segment'() {
        def walk = walk()
        Value value = Mock()
        Location loc = Mock()

        when:
        walk.renderLeaf(value)

        then:
        2 * value.loc >> loc
        1 * value.id() >> 'v1'
        def error = thrown(IllegalStateException)
        0 * _

        expect:
        error.message.contains('v1')
    }

    def 'renderLeaf fails fast for a SourceLocation with no segments'() {
        def walk = walk()
        Value value = Mock()

        when:
        walk.renderLeaf(value)

        then: 'a SourceLocation with an empty path falls through to the same failure as an unrecognised Location'
        3 * value.loc >> new SourceLocation(new AccessPath([]))
        1 * value.id() >> 'v1'
        def error = thrown(IllegalStateException)
        0 * _

        expect:
        error.message.contains('v1')
    }

    // ---- localType: the sole compiler-backed leaf, delegated verbatim to TypeNameRenderer -------------------------

    def 'localType renders a typed Value\'s type through the injected TypeNameRenderer'() {
        def walk = walk()
        Value value = Mock()
        TypeMirror type = Mock()
        def rendered = ClassName.get('java.lang', 'String')

        when:
        def result = walk.localType(value)

        then:
        1 * value.use >> TypeUse.nonNull(type)
        1 * typeNameRenderer.render(type) >> rendered
        0 * _

        expect:
        result.is(rendered)
    }

    // ---- typeToken: var when configured, otherwise the rendered type ---------------------------------------------

    def 'typeToken renders var when the useVar style is set, touching no TypeNameRenderer'() {
        def walk = walk(new LocalStyle(false, true))
        Value value = Mock()

        when:
        def token = walk.typeToken(value)

        then:
        0 * _

        expect:
        token.toString() == 'var'
    }

    def 'typeToken renders the local type when useVar is not set'() {
        def walk = walk()
        Value value = Mock()
        TypeMirror type = Mock()

        when:
        def result = walk.typeToken(value)

        then:
        1 * value.use >> TypeUse.nonNull(type)
        1 * typeNameRenderer.render(type) >> ClassName.get('java.lang', 'String')
        0 * _

        expect:
        result.toString() == 'java.lang.String'
    }

    // ---- emitLocal: one hoisted declaration statement, isolated via Spy from renderInline/typeToken ----------------

    def 'emitLocal emits a final local when the style requires final'() {
        BuildMethodBodies.Walk walk = Spy(constructorArgs: [graph, plan, hoist, memberPlan, new LocalStyle(true, false), typeNameRenderer, resolveCtx, sourceVersion,
                new BodyRenderContextFactory()])
        Value value = Mock()
        def builder = CodeBlock.builder()

        when:
        walk.emitLocal(builder, value)

        then:
        1 * hoist.declare(value) >> 'm'
        1 * walk.renderInline(value) >> CodeBlock.of('in')
        1 * walk.typeToken(value) >> CodeBlock.of('String')
        1 * walk._
        0 * _

        expect:
        builder.build().toString() == 'final String m = in;\n'
    }

    def 'emitLocal emits a non-final local when the style does not require final'() {
        BuildMethodBodies.Walk walk = Spy(constructorArgs: [graph, plan, hoist, memberPlan, new LocalStyle(false, false), typeNameRenderer, resolveCtx, sourceVersion,
                new BodyRenderContextFactory()])
        Value value = Mock()
        def builder = CodeBlock.builder()

        when:
        walk.emitLocal(builder, value)

        then:
        1 * hoist.declare(value) >> 'm'
        1 * walk.renderInline(value) >> CodeBlock.of('in')
        1 * walk.typeToken(value) >> CodeBlock.of('String')
        1 * walk._
        0 * _

        expect:
        builder.build().toString() == 'String m = in;\n'
    }

    // ---- renderPlain: an operand per port, positional and by name, isolated via Spy --------------------------------

    def 'renderPlain renders an operand for each port, positional and by name, in port order'() {
        def walk = spyWalk()
        Operation operation = Mock()
        def port0 = new Port('a', TypeUse.nonNull(Mock(TypeMirror)))
        def port1 = new Port('b', TypeUse.nonNull(Mock(TypeMirror)))
        Value source0 = Mock()
        Value source1 = Mock()
        OperationCodegen codegen = Mock()
        def rendered = CodeBlock.of('f(x, y)')

        when:
        def result = walk.renderPlain(operation)

        then:
        1 * operation.ports >> [port0, port1]
        1 * graph.portSource(operation, 'a') >> Optional.of(source0)
        1 * graph.portSource(operation, 'b') >> Optional.of(source1)
        1 * walk.renderArgument(operation, port0, source0) >> CodeBlock.of('x')
        1 * walk.renderArgument(operation, port1, source1) >> CodeBlock.of('y')
        1 * operation.memberRequests >> []
        1 * operation.codegen >> codegen
        1 * codegen.render { IncomingValues values ->
            verifyAll(values) {
                byGroupPosition(0).toString() == 'x'
                byGroupPosition(1).toString() == 'y'
            }
        } >> rendered
        1 * walk._
        0 * _

        expect:
        result.is(rendered)
    }

    def 'renderPlain resolves a member reference for a strategy-requested member, by dedup key'() {
        def walk = spyWalk()
        Operation operation = Mock()
        OperationCodegen codegen = Mock()
        def memberRequest = io.github.joke.percolate.spi.MemberRequest.field(
                ClassName.get('java.time.format', 'DateTimeFormatter'), CodeBlock.of('null'), 'fmt-yyyy-MM-dd')
        def rendered = CodeBlock.of('FMT.format(x)')

        when:
        def result = walk.renderPlain(operation)

        then:
        1 * operation.ports >> []
        1 * operation.memberRequests >> [memberRequest]
        1 * memberPlan.reference('fmt-yyyy-MM-dd') >> CodeBlock.of('FMT')
        1 * operation.codegen >> codegen
        1 * codegen.render { it.member('fmt-yyyy-MM-dd').toString() == 'FMT' } >> rendered
        1 * walk._
        0 * _

        expect:
        result.is(rendered)
    }

    def 'renderPlain fails fast when a port has no source'() {
        def walk = spyWalk()
        Operation operation = Mock()
        def port = new Port('a', TypeUse.nonNull(Mock(TypeMirror)))

        when:
        walk.renderPlain(operation)

        then:
        1 * operation.ports >> [port]
        1 * graph.portSource(operation, 'a') >> Optional.empty()
        1 * walk._
        def error = thrown(IllegalStateException)
        0 * _

        expect:
        error.message.contains('a')
    }

    // ---- renderContainerMapping: not spied — a real integration check that the element root binds to its lambda --

    def 'renderContainerMapping binds an element leaf of its child to its lambda var, readable as a leaf in the child body'() {
        def walk = walk()
        Operation operation = Mock()
        def sourcePort = new Port('src', TypeUse.nonNull(Mock(TypeMirror)))
        Value sourceValue = Mock()
        ChildScope child = Mock()
        InputDecl elementInput = Mock()
        TypeMirror elementType = Mock()
        Value elementRoot = Mock()
        ScopeCodegen codegen = Mock()
        def rendered = CodeBlock.of('in.map(element -> element)')

        when:
        def result = walk.renderContainerMapping(operation, elementRoot)

        then:
        1 * operation.ports >> [sourcePort]
        1 * graph.portSource(operation, 'src') >> Optional.of(sourceValue)
        1 * hoist.isHoisted(sourceValue) >> true
        1 * hoist.reference(sourceValue) >> CodeBlock.of('in')
        2 * child.elementInput >> elementInput
        1 * elementInput.use >> TypeUse.nonNull(elementType)
        1 * hoist.lambdaName(elementType) >> 'element'
        1 * elementInput.location >> new ElementLocation()
        2 * elementRoot.loc >> new ElementLocation()
        2 * elementRoot.scope >> child
        4 * plan.chosenProducer(elementRoot) >> Optional.empty()
        1 * elementRoot.use >> TypeUse.nonNull(elementType)
        1 * operation.codegen >> codegen
        1 * codegen.weave(CodeBlock.of('in'), 'element', CodeBlock.of('$N', 'element')) >> rendered
        0 * _

        expect:
        result.is(rendered)
    }

    // ---- renderOperand: a variable reference when hoisted, otherwise the inline expression, isolated via Spy ------

    def 'renderOperand references a hoisted Value by name, without rendering it inline'() {
        def walk = spyWalk()
        Value value = Mock()
        def ref = CodeBlock.of('m')

        when:
        def result = walk.renderOperand(value)

        then:
        1 * hoist.isHoisted(value) >> true
        1 * hoist.reference(value) >> ref
        1 * walk._
        0 * _

        expect:
        result.is(ref)
    }

    def 'renderOperand renders an un-hoisted Value inline'() {
        def walk = spyWalk()
        Value value = Mock()
        def inline = CodeBlock.of('x')

        when:
        def result = walk.renderOperand(value)

        then:
        1 * hoist.isHoisted(value) >> false
        1 * walk.renderInline(value) >> inline
        1 * walk._
        0 * _

        expect:
        result.is(inline)
    }

    // ---- renderInline: leaf, plain producer, or container-mapping dispatch, isolated via Spy -----------------------

    def 'renderInline renders an unproduced Value as a leaf'() {
        def walk = spyWalk()
        Value value = Mock()
        def leaf = CodeBlock.of('in')

        when:
        def result = walk.renderInline(value)

        then:
        1 * plan.chosenProducer(value) >> Optional.empty()
        1 * walk.renderLeaf(value) >> leaf
        1 * walk._
        0 * _

        expect:
        result.is(leaf)
    }

    def 'renderInline dispatches a plain producer to renderPlain'() {
        def walk = spyWalk()
        Value value = Mock()
        Operation operation = Mock()
        def rendered = CodeBlock.of('x')

        when:
        def result = walk.renderInline(value)

        then:
        1 * plan.chosenProducer(value) >> Optional.of(operation)
        1 * graph.elementResultOf(operation) >> Optional.empty()
        1 * walk.renderPlain(operation) >> rendered
        1 * walk._
        0 * _

        expect:
        result.is(rendered)
    }

    def 'renderInline dispatches an element mapping to renderContainerMapping'() {
        def walk = spyWalk()
        Value value = Mock()
        Operation operation = Mock()
        Value elementResult = Mock()
        def rendered = CodeBlock.of('x.map(y -> y)')

        when:
        def result = walk.renderInline(value)

        then:
        1 * plan.chosenProducer(value) >> Optional.of(operation)
        1 * graph.elementResultOf(operation) >> Optional.of(elementResult)
        1 * walk.renderContainerMapping(operation, elementResult) >> rendered
        1 * walk._
        0 * _

        expect:
        result.is(rendered)
    }

    // ---- renderMethodBody / renderScopeBody: hoist the locals, then return the inline root, via Spy -----------------

    def 'renderMethodBody emits no locals and returns the inline root expression when nothing hoists'() {
        def walk = spyWalk()
        Value root = Mock()

        when:
        def result = walk.renderMethodBody(root)

        then:
        1 * walk.renderIfBodyCodegen(root) >> Optional.empty()
        1 * walk.hoistedInScope(root) >> []
        1 * walk.renderInline(root) >> CodeBlock.of('x')
        1 * walk._
        0 * _

        expect:
        result.toString() == 'return x;\n'
    }

    def 'renderMethodBody emits one local statement per hoisted Value before the return'() {
        def walk = spyWalk()
        Value root = Mock()
        Value hoisted = Mock()

        when:
        def result = walk.renderMethodBody(root)

        then:
        1 * walk.renderIfBodyCodegen(root) >> Optional.empty()
        1 * walk.hoistedInScope(root) >> [hoisted]
        1 * walk.emitLocal({ it != null }, hoisted) >> { CodeBlock.Builder builder, Value v -> builder.addStatement('var m = in') }
        1 * walk.renderInline(root) >> CodeBlock.of('m')
        1 * walk._
        0 * _

        expect:
        result.toString() == 'var m = in;\nreturn m;\n'
    }

    def 'renderMethodBody renders a BodyCodegen return-root producer verbatim, with no return wrap and no hoisting'() {
        def walk = spyWalk()
        Value root = Mock()
        Operation operation = Mock()
        Port port = new Port('value', TypeUse.nonNull(Mock(TypeMirror)))
        Value source = Mock()
        TypeMirror sourceType = Mock()
        BodyCodegen codegen = Mock()
        def rendered = CodeBlock.of('switch (x) {\n  default -> null;\n}\n')

        when:
        def result = walk.renderMethodBody(root)

        then:
        1 * walk.renderIfBodyCodegen(root)
        1 * plan.chosenProducer(root) >> Optional.of(operation)
        1 * operation.codegen >> codegen
        1 * operation.ports >> [port]
        1 * graph.portSource(operation, 'value') >> Optional.of(source)
        1 * walk.renderOperand(source) >> CodeBlock.of('x')
        1 * source.use >> TypeUse.nonNull(sourceType)
        1 * operation.memberRequests >> []
        1 * codegen.render { BodyRenderContext context ->
            verifyAll(context) {
                portType('value').is(sourceType)
                resolveCtx().is(resolveCtx)
                sourceVersion() == sourceVersion
                single().toString() == 'x'
            }
        } >> rendered
        1 * walk._
        0 * _

        expect:
        result.is(rendered)
    }

    def 'renderScopeBody stays an inline expression when the child scope hoists nothing'() {
        def walk = spyWalk()
        Value root = Mock()
        def inline = CodeBlock.of('x')

        when:
        def result = walk.renderScopeBody(root)

        then:
        1 * walk.renderIfBodyCodegen(root) >> Optional.empty()
        1 * walk.hoistedInScope(root) >> []
        1 * walk.renderResult(root) >> inline
        1 * walk._
        0 * _

        expect:
        result.is(inline)
    }

    def 'renderScopeBody renders a block with locals then a return when the child scope hoists something'() {
        def walk = spyWalk()
        Value root = Mock()
        Value hoisted = Mock()

        when:
        def result = walk.renderScopeBody(root)

        then:
        1 * walk.renderIfBodyCodegen(root) >> Optional.empty()
        1 * walk.hoistedInScope(root) >> [hoisted]
        1 * walk.emitLocal({ it != null }, hoisted) >> { CodeBlock.Builder builder, Value v -> builder.addStatement('var m = in') }
        1 * walk.renderResult(root) >> CodeBlock.of('m')
        1 * walk.block { it != null }
        1 * walk._
        0 * _

        expect:
        inStatement(result) == '{\n  var m = in;\n  return m;\n}'
    }

    def 'renderScopeBody renders a full body of the chosen producer as a block'() {
        def walk = spyWalk()
        Value root = Mock()

        when:
        def result = walk.renderScopeBody(root)

        then:
        1 * walk.renderIfBodyCodegen(root) >> Optional.of(CodeBlock.of('return x;\n'))
        1 * walk.block { it != null }
        1 * walk._
        0 * _

        expect:
        inStatement(result) == '{\n  return x;\n}'
    }

    // ---- renderResult / renderArgument: a cast where the compiler cannot find the type of a supertype ---------------

    def 'renderResult casts the result of a lambda only if it has a subtype: #expected'() {
        def walk = spyWalk()
        Value root = Mock()

        when:
        def result = walk.renderResult(root)

        then:
        1 * walk.renderInline(root) >> CodeBlock.of('x')
        1 * walk.hasSubtype(root) >> subtype
        (subtype ? 1 : 0) * walk.localType(root) >> ClassName.get(Number)
        1 * walk._
        0 * _

        expect:
        result.toString() == expected

        where:
        subtype | expected
        true    | '(java.lang.Number) x'
        false   | 'x'
    }

    def 'hasSubtype compares the result type of a method: #expected'() {
        def walk = spyWalk()
        Value root = Mock()
        Operation producer = Mock()
        TypeMirror type = Mock()
        TypeMirror returnType = Mock()
        def candidate = new MethodCandidate(
                new ResolvedMethod(Mock(ExecutableElement), returnType, [], []), Mock(Receiver))

        when:
        def result = walk.hasSubtype(root)

        then:
        1 * root.use >> TypeUse.nonNull(type)
        1 * plan.chosenProducer(root) >> Optional.of(producer)
        1 * producer.callTarget >> Optional.of(candidate)
        1 * resolveCtx.isPrimitive(returnType) >> primitive
        (primitive ? 0 : 1) * resolveCtx.isSameType(returnType, type) >> same
        1 * walk._
        0 * _

        expect:
        result == expected

        where:
        primitive | same  | expected
        false     | false | true
        false     | true  | false
        true      | false | false
    }

    def 'hasSubtype compares the source that an operation passes on'() {
        def walk = spyWalk()
        Value root = Mock()
        Operation producer = Mock()
        TypeMirror type = Mock()
        TypeMirror sourceType = Mock()

        when:
        def result = walk.hasSubtype(root)

        then:
        1 * root.use >> TypeUse.nonNull(type)
        1 * plan.chosenProducer(root) >> Optional.of(producer)
        1 * producer.callTarget >> Optional.empty()
        1 * walk.passedOn(producer, type) >> Optional.of(sourceType)
        1 * resolveCtx.isPrimitive(sourceType) >> false
        1 * resolveCtx.isSameType(sourceType, type) >> false
        1 * walk._
        0 * _

        expect:
        result
    }

    def 'hasSubtype is false for a leaf'() {
        def walk = spyWalk()
        Value root = Mock()

        when:
        def result = walk.hasSubtype(root)

        then:
        1 * root.use >> TypeUse.nonNull(Mock(TypeMirror))
        1 * plan.chosenProducer(root) >> Optional.empty()
        1 * walk._
        0 * _

        expect:
        !result
    }

    def 'passedOn is the type of the source if the only port has the type of the result: #found'() {
        def walk = spyWalk()
        Operation producer = Mock()
        TypeMirror type = Mock()
        TypeMirror sourceType = Mock()
        Value source = Mock()
        def port = new Port('value', TypeUse.nonNull(Mock(TypeMirror)))

        when:
        def result = walk.passedOn(producer, type)

        then:
        2 * producer.ports >> [port]
        1 * resolveCtx.isArray(type) >> array
        (array ? 0 : 1) * resolveCtx.isSameType(port.use.type, type) >> same
        (found ? 1 : 0) * graph.portSource(producer, 'value') >> Optional.of(source)
        (found ? 1 : 0) * source.use >> TypeUse.nonNull(sourceType)
        1 * walk._
        0 * _

        expect:
        result == (found ? Optional.of(sourceType) : Optional.empty())

        where:
        array | same  | found
        false | true  | true
        false | false | false
        true  | true  | false
    }

    def 'passedOn is empty for an operation with more than one port'() {
        def walk = spyWalk()
        Operation producer = Mock()
        def ports = [new Port('a', TypeUse.nonNull(Mock(TypeMirror))), new Port('b', TypeUse.nonNull(Mock(TypeMirror)))]

        when:
        def result = walk.passedOn(producer, Mock(TypeMirror))

        then:
        3 * producer.ports >> ports
        1 * walk._
        0 * _

        expect:
        result.empty
    }

    def 'renderArgument casts an array of a subtype, but not for a method of the author: #expected'() {
        def walk = spyWalk()
        Operation operation = Mock()
        Value source = Mock()
        TypeMirror type = Mock()
        TypeMirror sourceType = Mock()
        def port = new Port('value', TypeUse.nonNull(type))

        when:
        def result = walk.renderArgument(operation, port, source)

        then:
        1 * walk.renderOperand(source) >> CodeBlock.of('x')
        1 * operation.callTarget >> Optional.ofNullable(target)
        (target ? 0 : 1) * resolveCtx.isArray(type) >> array
        (array && !target ? 1 : 0) * source.use >> TypeUse.nonNull(sourceType)
        (array && !target ? 1 : 0) * resolveCtx.isSameType(sourceType, type) >> same
        (expected == 'x' ? 0 : 1) * typeNameRenderer.render(type) >> ArrayTypeName.of(Number)
        1 * walk._
        0 * _

        expect:
        result.toString() == expected

        where:
        target                                             | array | same  | expected
        null                                               | true  | false | '(java.lang.Number[]) x'
        null                                               | true  | true  | 'x'
        null                                               | false | false | 'x'
        new MethodCandidate(Mock(ResolvedMethod), Mock(Receiver)) | true  | false | 'x'
    }

    // ---- collectHoisted / hoistedInScope: post-order traversal over the plan's port sources -----------------------

    def 'hoistedInScope collects a hoisted producer\'s ports before itself, excluding the root'() {
        def walk = walk()
        Value root = Mock()
        Value child = Mock()
        Value leaf = Mock()
        Operation rootProducer = Mock()
        Operation childProducer = Mock()

        when:
        def result = walk.hoistedInScope(root)

        then:
        1 * plan.chosenProducer(root) >> Optional.of(rootProducer)
        1 * graph.portSourcesOf(rootProducer) >> Stream.of(child)
        1 * plan.chosenProducer(child) >> Optional.of(childProducer)
        1 * graph.portSourcesOf(childProducer) >> Stream.of(leaf)
        1 * plan.chosenProducer(leaf) >> Optional.empty()
        1 * hoist.isHoisted(child) >> true
        0 * _

        expect: 'the root is excluded even when hoisted (isHoisted is never even asked for it); the leaf has no producer'
        result == [child]
    }

    def 'hoistedInScope visits a Value shared by two consumers only once'() {
        def walk = walk()
        Value root = Mock()
        Value shared = Mock()
        Operation rootProducer = Mock()

        when:
        def result = walk.hoistedInScope(root)

        then:
        1 * plan.chosenProducer(root) >> Optional.of(rootProducer)
        1 * graph.portSourcesOf(rootProducer) >> Stream.of(shared, shared)
        1 * plan.chosenProducer(shared) >> Optional.empty()
        0 * _

        expect: 'shared has no chosen producer, so it is a base case and is never added, regardless of hoist status'
        result == []
    }

    // ---- helpers ----------------------------------------------------------------------------------------------

    // A block lambda body suspends the statement around it, so it renders only inside one.
    private static String inStatement(final CodeBlock block) {
        CodeBlock.of('$[$L$]', block).toString()
    }

    private BuildMethodBodies.Walk walk(final LocalStyle localStyle = style) {
        new BuildMethodBodies.Walk(graph, plan, hoist, memberPlan, localStyle, typeNameRenderer, resolveCtx,
                sourceVersion, new BodyRenderContextFactory())
    }

    private BuildMethodBodies.Walk spyWalk() {
        Spy(BuildMethodBodies.Walk, constructorArgs: [graph, plan, hoist, memberPlan, style, typeNameRenderer, resolveCtx,
                sourceVersion, new BodyRenderContextFactory()])
    }
}
