package io.github.joke.percolate.spi

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.test.FakeResolveCtx
import io.github.joke.percolate.spi.test.FakeType
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

import static io.github.joke.percolate.spi.test.FakeType.use

/**
 * Exercises the single {@link Container} base through a sequence-shaped and a wrapper-shaped test subclass. The base is
 * fully <b>target-driven</b> (design D1/D8): every operation is keyed on the demanded target alone — no candidate is
 * read. Container kind is <b>emergent from which operations are supplied</b>: a sequence supplies {@code collect}; a
 * presence wrapper does not (supplying {@code wrap}/{@code unwrap}/{@code mapPresence} instead). The per-element
 * transform over the intermediate lives in the generic stream strategy, so no plain operation here carries a child
 * scope — only a wrapper's same-kind {@code mapPresence}, emitted as a type-variable functor lift.
 *
 * <p>Unit-tested mock-only over the {@link ResolveCtx} type-query seam (change {@code type-query-seam}): a
 * {@link FakeResolveCtx} answers every seam question structurally over {@link FakeType} — no javac, no shared
 * static substrate, parallel-safe by construction (no {@code @Isolated}). The private assembly helpers
 * ({@link Container#produceMyKind}/{@link Container#iterateInto}/{@link Container#unwrapInto}/
 * {@link Container#isIntermediate}/{@link Container#intermediateElement}/{@link Container#intermediateOf}/
 * {@link Container#unary}) are widened to {@code protected} test seams (change {@code clean-up-test-coverage-tooling})
 * and exercised directly, alongside the public {@link Container#expand}/{@link Container#project} entry points.
 */
@Tag('unit')
class ContainerSpec extends Specification {

    TypeElement listElement = standIn(TypeElement, [asType: { -> FakeType.declared(listElement) }])
    TypeElement optionalElement = standIn(TypeElement, [asType: { -> FakeType.declared(optionalElement) }])
    TypeElement streamElement = standIn(TypeElement, [asType: { -> FakeType.declared(streamElement) }])
    TypeElement setElement = standIn(TypeElement, [:])
    TypeElement stringElement = standIn(TypeElement, [:])
    TypeElement integerElement = standIn(TypeElement, [:])

    FakeResolveCtx ctx = new FakeResolveCtx().tap {
        named('java.util.List', listElement)
        named('java.util.Optional', optionalElement)
        named('java.util.stream.Stream', streamElement)
    }

    TypeMirror STRING = FakeType.declared(stringElement)
    TypeMirror INTEGER = FakeType.declared(integerElement)
    TypeMirror listOfString = FakeType.declared(listElement, STRING)
    TypeMirror listOfInteger = FakeType.declared(listElement, INTEGER)
    TypeMirror setOfString = FakeType.declared(setElement, STRING)
    TypeMirror optionalOfString = FakeType.declared(optionalElement, STRING)
    TypeMirror streamOfString = FakeType.declared(streamElement, STRING)

    // ---- kind is emergent ----------------------------------------------------------------------------------

    def 'a container supplying collect is a sequence; one omitting it is a presence wrapper'() {
        when:
        def seqCollects = new TestSeq().collect(use(listOfString), ctx).present
        def wrapperLacksCollect = !new TestWrapper().collect(use(optionalOfString), ctx).present
        def wrapperMapsPresence = new TestWrapper().mapPresence().present
        def seqLacksMapPresence = !new TestSeq().mapPresence().present

        then:
        0 * _

        expect:
        verifyAll {
            seqCollects
            wrapperLacksCollect
            wrapperMapsPresence
            seqLacksMapPresence
        }
    }

    // ---- sequence (collect present) ------------------------------------------------------------------------

    def 'a sequence iterates into its Stream<E> intermediate, plain, no child scope'() {
        when:
        def specs = new TestSeq().expand(demand(streamOfString), ctx)*.spec

        then:
        0 * _

        expect:
        specs.size() == 1
        def iterate = specs[0]
        iterate.childScope.empty
        iterate.codegen instanceof OperationCodegen
        iterate.weight == Weights.CONTAINER
        ctx.isSameType(iterate.ports[0].use.type, listOfString)
        ctx.isSameType(iterate.output.type, streamOfString)
        !iterate.partial
    }

    def 'a sequence target collects a Stream<E> and wraps a scalar, both plain'() {
        when:
        def specs = new TestSeq().expand(demand(listOfString, Nullability.NULLABLE), ctx)*.spec

        then:
        0 * _

        expect: 'a plain collect Stream<String> -> List<String>'
        def collect = specs.find { ctx.isSameType(it.ports[0].use.type, streamOfString) }
        collect != null
        collect.childScope.empty
        collect.codegen instanceof OperationCodegen
        ctx.isSameType(collect.output.type, listOfString)
        specs.every { it.output.nullness == Nullability.NON_NULL }

        and: 'a plain single-element wrap String -> List<String>, its port NON_NULL by default (List.of rejects null)'
        def wrap = specs.find { ctx.isSameType(it.ports[0].use.type, STRING) }
        wrap != null
        wrap.childScope.empty
        ctx.isSameType(wrap.output.type, listOfString)
        wrap.ports[0].use.nullness == Nullability.NON_NULL

        and: 'nothing carries a child scope (no fused element mapping)'
        specs.every { it.childScope.empty }
    }

    def 'a same-kind List<B> target never emits an iterate (reshaping is left to the stream chain)'() {
        when:
        def specs = new TestSeq().expand(demand(listOfInteger), ctx)*.spec

        then:
        0 * _

        expect:
        specs.every { !Containers.isStream(it.output.type, ctx) }
        specs.every { it.childScope.empty }
    }

    def 'a sequence with no single-element factory collects but does not wrap'() {
        when:
        def specs = new TestSeq(wrappable: false).expand(demand(listOfString), ctx)*.spec

        then:
        0 * _

        expect:
        specs.size() == 1
        ctx.isSameType(specs[0].ports[0].use.type, streamOfString)
        ctx.isSameType(specs[0].output.type, listOfString)
    }

    def 'a sequence declines a target that is neither its kind nor its intermediate'() {
        when:
        def offers = new TestSeq().expand(demand(setOfString), ctx).toList()

        then:
        0 * _

        expect:
        offers.empty
    }

    // ---- presence wrapper (collect absent) ----------------------------------------------------------------

    def 'a wrapper wraps a scalar and maps presence in its own kind, as a functor lift'() {
        when:
        def specs = new TestWrapper().expand(demand(optionalOfString), ctx)*.spec

        then:
        0 * _

        expect: 'a plain wrap String -> Optional<String>, no child scope, port NON_NULL by default'
        def wrap = specs.find { it.childScope.empty && ctx.isSameType(it.ports[0].use.type, STRING) }
        wrap != null
        wrap.codegen instanceof OperationCodegen
        ctx.isSameType(wrap.output.type, optionalOfString)
        wrap.ports[0].use.nullness == Nullability.NON_NULL

        and: 'a scope-owning functor-lift mapPresence Optional<A> -> Optional<String> over a type-variable port'
        def mapping = specs.find { it.childScope.present }
        mapping != null
        mapping.codegen instanceof ScopeCodegen
        mapping.ports[0].template == PortType.app(optionalElement, [PortType.variable(0)])
        def child = mapping.childScope.get()
        child.elementInTemplate == PortType.variable(0)
        ctx.isSameType(child.elementOut.type, STRING)
        ctx.isSameType(mapping.output.type, optionalOfString)
        !mapping.partial
    }

    def 'a wrapper iterates a 0-or-1 Stream<E> from its own kind and supplies no collect'() {
        when:
        def specs = new TestWrapper().expand(demand(streamOfString), ctx)*.spec

        then:
        0 * _

        expect: 'the iterate produces Stream<String> from Optional<String> (the wrapper of the stream element)'
        def iterate = specs.find { ctx.isSameType(it.ports[0].use.type, optionalOfString) }
        iterate != null
        iterate.childScope.empty
        iterate.codegen instanceof OperationCodegen
        ctx.isSameType(iterate.output.type, streamOfString)
        !iterate.partial
        specs.every { !it.childScope.present }
    }

    def 'a wrapper may declare its wrap element port nullable, e.g. Optional.ofNullable'() {
        when:
        def specs = new TestWrapper(wrapNullable: true).expand(demand(optionalOfString), ctx)*.spec

        then:
        0 * _

        expect:
        def wrap = specs.find { it.childScope.empty && ctx.isSameType(it.ports[0].use.type, STRING) }
        wrap != null
        wrap.ports[0].use.nullness == Nullability.NULLABLE
    }

    def 'a wrapper unwraps a nullable scalar target, plain and total'() {
        when:
        def specs = new TestWrapper().expand(demand(STRING, Nullability.NULLABLE), ctx)*.spec

        then:
        0 * _

        expect:
        specs.size() == 1
        def unwrap = specs[0]
        unwrap.childScope.empty
        unwrap.codegen instanceof OperationCodegen
        !unwrap.partial
        ctx.isSameType(unwrap.ports[0].use.type, optionalOfString)
        ctx.isSameType(unwrap.output.type, STRING)
        unwrap.output.nullness == Nullability.NULLABLE
    }

    def 'a presence map demands its target element with the nullness that the wrap accepts'() {
        when:
        def specs = new TestWrapper(wrapNullable: wrapNullable).expand(demand(optionalOfString), ctx)*.spec

        then:
        0 * _

        expect:
        specs.find { it.childScope.present }.childScope.get().elementOut.nullness == expected

        where:
        wrapNullable | expected
        true         | Nullability.NULLABLE
        false        | Nullability.NON_NULL
    }

    // ---- project (source-facing half of element mapping) --------------------------------------------------

    def 'a container that can be opened projects its own kind to its intermediate'() {
        when:
        def projected = new TestSeq().project(use(listOfString), ctx).toList()

        then:
        0 * _

        expect:
        projected.size() == 1
        ctx.isSameType(projected[0].type, streamOfString)
    }

    def 'a container declines projecting a source of a different kind'() {
        when:
        def projections = new TestSeq().project(use(optionalOfString), ctx).toList()

        then:
        0 * _

        expect:
        projections.empty
    }

    def 'a container that cannot be opened (no iterate) never projects'() {
        when:
        def projections = new TestBare().project(use(listOfString), ctx).toList()

        then:
        0 * _

        expect:
        projections.empty
    }

    // ---- produceMyKind (widened test seam) -----------------------------------------------------------------

    def 'produceMyKind emits collect and wrap for a sequence (no mapPresence supplied)'() {
        def specs = Stream.<OperationSpec> builder()

        when:
        new TestSeq().produceMyKind(demand(listOfString), use(listOfString), ctx, specs)
        def result = specs.build().toList()

        then:
        0 * _

        expect:
        result*.label as Set == ['collect', 'wrap'] as Set
        def collect = result.find { it.label == 'collect' }
        collect.weight == Weights.CONTAINER
        collect.codegen instanceof OperationCodegen
        collect.childScope.empty
        !collect.partial
        ctx.isSameType(collect.ports[0].use.type, streamOfString)
        collect.ports[0].use.nullness == Nullability.NON_NULL
        ctx.isSameType(collect.output.type, listOfString)
        collect.output.nullness == Nullability.NON_NULL
        def wrap = result.find { it.label == 'wrap' }
        wrap.weight == Weights.CONTAINER
        ctx.isSameType(wrap.ports[0].use.type, STRING)
        ctx.isSameType(wrap.output.type, listOfString)
    }

    def 'produceMyKind emits wrap and map for a wrapper (no collect supplied)'() {
        def specs = Stream.<OperationSpec> builder()

        when:
        new TestWrapper().produceMyKind(demand(optionalOfString), use(optionalOfString), ctx, specs)
        def result = specs.build().toList()

        then:
        0 * _

        expect:
        result*.label as Set == ['wrap', 'map'] as Set
        def map = result.find { it.label == 'map' }
        map.weight == Weights.CONTAINER
        map.codegen instanceof ScopeCodegen
        map.ports[0].name == 'source'
        ctx.isSameType(map.ports[0].use.type, FakeType.declared(optionalElement))
        map.ports[0].template == PortType.app(optionalElement, [PortType.variable(0)])
        map.childScope.present
        def child = map.childScope.get()
        child.elementInTemplate == PortType.variable(0)
        ctx.isSameType(child.elementOut.type, STRING)
        !map.partial
    }

    def 'produceMyKind omits map when mapPresence is supplied but the kind has no erasure'() {
        def specs = Stream.<OperationSpec> builder()

        when:
        new TestWrapper(hasKindErasure: false).produceMyKind(demand(optionalOfString), use(optionalOfString), ctx, specs)
        def result = specs.build().toList()

        then:
        0 * _

        expect:
        result.size() == 1
        result[0].label == 'wrap'
    }

    def 'produceMyKind omits collect when the element cannot form the intermediate'() {
        def specs = Stream.<OperationSpec> builder()
        def listOfInt = FakeType.declared(listElement, FakeType.marker(TypeKind.INT))

        when:
        new TestSeq().produceMyKind(demand(listOfInt), use(listOfInt), ctx, specs)
        def result = specs.build().toList()

        then:
        0 * _

        expect:
        result.size() == 1
        result[0].label == 'wrap'
    }

    def 'produceMyKind emits nothing when neither collect, wrap, nor mapPresence is supplied'() {
        def specs = Stream.<OperationSpec> builder()

        when:
        new TestBare().produceMyKind(demand(listOfString), use(listOfString), ctx, specs)

        then:
        0 * _

        expect:
        specs.build().toList().empty
    }

    def 'a value becomes no element if this hides its own elements'() {
        ctx.assignable(streamOfString, STRING)
        ctx.named('java.lang.Iterable', setElement)

        when:
        def specs = new TestSeq().expand(demand(listOfString, Nullability.NON_NULL, use(streamOfString)), ctx)*.spec

        then:
        0 * _

        expect:
        specs*.label == ['collect']
    }

    def 'a wrap of a subtype weighs one step more'() {
        def subtype = FakeType.marker(TypeKind.OTHER)
        ctx.assignable(subtype, STRING)
        ctx.named('java.lang.Iterable', setElement)
        ctx.named('java.util.Map', setElement)

        when:
        def specs = new TestSeq().expand(demand(listOfString, Nullability.NON_NULL, use(subtype)), ctx)*.spec

        then:
        0 * _

        expect:
        specs.find { it.label == 'wrap' }.weight == Weights.CONTAINER + Weights.STEP
    }

    def 'a raw container has no element, so it is neither made nor projected'() {
        def rawList = FakeType.declared(listElement)

        when:
        def offers = new TestSeq().expand(demand(rawList), ctx).toList()
        def projections = new TestSeq().project(use(rawList), ctx).toList()

        then:
        0 * _

        expect:
        offers.empty
        projections.empty
    }

    def 'a container projects a source of a subtype as its own kind'() {
        ResolveCtx mockCtx = Mock()
        def source = use(setOfString)
        def container = use(listOfString)

        when:
        def described = new TestSeq().asMyKind(source, mockCtx)

        then:
        1 * mockCtx.isList(source.type) >> false
        1 * mockCtx.typeElementNamed('java.util.List') >> listElement
        1 * mockCtx.asSuper(source, listElement) >> Optional.of(container)
        0 * _

        expect:
        described.get().is(container)
    }

    // ---- iterateInto (widened test seam) -------------------------------------------------------------------

    def 'iterateInto emits an iterate op from this kind when the intermediate element forms a source'() {
        def specs = Stream.<OperationSpec> builder()

        when:
        new TestSeq().iterateInto(use(streamOfString), ctx, specs)
        def result = specs.build().toList()

        then:
        0 * _

        expect:
        result.size() == 1
        result[0].label == 'iterate'
        result[0].codegen instanceof OperationCodegen
        result[0].childScope.empty
        !result[0].partial
        ctx.isSameType(result[0].ports[0].use.type, listOfString)
        result[0].ports[0].use.nullness == Nullability.NON_NULL
        ctx.isSameType(result[0].output.type, streamOfString)
    }

    def 'iterateInto emits nothing when iterate is not supplied'() {
        def specs = Stream.<OperationSpec> builder()

        when:
        new TestBare().iterateInto(use(streamOfString), ctx, specs)

        then:
        0 * _

        expect:
        specs.build().toList().empty
    }

    def 'iterateInto emits nothing when the intermediate element cannot form this kind'() {
        def specs = Stream.<OperationSpec> builder()
        def streamOfInt = FakeType.declared(streamElement, FakeType.marker(TypeKind.INT))

        when:
        new TestSeq().iterateInto(use(streamOfInt), ctx, specs)

        then:
        0 * _

        expect:
        specs.build().toList().empty
    }

    // ---- unwrapInto (widened test seam) --------------------------------------------------------------------

    def 'unwrapInto emits a total unwrap op reusing an in-scope wrapper source'() {
        def specs = Stream.<OperationSpec> builder()

        when:
        new TestWrapper().unwrapInto(use(STRING, Nullability.NULLABLE), ctx, specs)
        def result = specs.build().toList()

        then:
        0 * _

        expect:
        result.size() == 1
        result[0].label == 'unwrap'
        !result[0].partial
        result[0].childScope.empty
        result[0].weight == Weights.CONTAINER + 2 * Weights.TIE_BREAK
        ctx.isSameType(result[0].ports[0].use.type, optionalOfString)
        result[0].ports[0].use.argument(0).nullness == Nullability.NON_NULL
        result[0].ports[0].selector == Port.Selector.BY_TYPE
        result[0].ports[0].onMiss == Port.OnMiss.DECLINE
        ctx.isSameType(result[0].output.type, STRING)
        result[0].output.nullness == Nullability.NULLABLE

        and: 'the snippet renders over the single incoming wrapper'
        CodeBlock.of('$L\n', result[0].codegen.render(singleInput(CodeBlock.of('$N', 'box'))))
                .toString() == 'box.orElse(null)\n'
    }

    def 'unwrapInto of a #nullness target has #size specs, because the result can be null'() {
        def specs = Stream.<OperationSpec> builder()

        when:
        new TestWrapper().unwrapInto(use(STRING, nullness), ctx, specs)
        def result = specs.build().toList()

        then:
        0 * _

        expect:
        result.size() == size
        result.every { it.output.nullness == Nullability.NULLABLE }

        where:
        nullness             | size
        Nullability.NON_NULL | 0
        Nullability.NULLABLE | 1
    }

    def 'unwrapInto emits nothing when unwrap is not supplied'() {
        def specs = Stream.<OperationSpec> builder()

        when:
        new TestSeq().unwrapInto(use(STRING, Nullability.NULLABLE), ctx, specs)

        then:
        0 * _

        expect:
        specs.build().toList().empty
    }

    def 'unwrapInto emits nothing when the target cannot form this kind of wrapper'() {
        def specs = Stream.<OperationSpec> builder()
        def intType = FakeType.marker(TypeKind.INT)

        when:
        new TestWrapper().unwrapInto(use(intType, Nullability.NULLABLE), ctx, specs)

        then:
        0 * _

        expect:
        specs.build().toList().empty
    }

    // ---- isIntermediate / intermediateElement / intermediateOf / unary (widened test seams) -----------------

    def 'isIntermediate is true only for a declared type erasure-equal to the intermediateErasure'() {
        when:
        def streamIsIntermediate = new TestSeq().isIntermediate(streamOfString, ctx)
        def listIsIntermediate = new TestSeq().isIntermediate(listOfString, ctx)
        def intIsIntermediate = new TestSeq().isIntermediate(FakeType.marker(TypeKind.INT), ctx)

        then:
        0 * _

        expect:
        verifyAll {
            streamIsIntermediate
            !listIsIntermediate
            !intIsIntermediate
        }
    }

    // Mock-only, because the guard and the two erasures are exactly what a structural fake cannot distinguish: the
    // refusal must happen before anything is erased, and both operands must reach isSameType already erased.
    def 'isIntermediate refuses a non-declared type without erasing anything'() {
        ResolveCtx mockCtx = Mock()
        TypeMirror type = Mock()

        when:
        def result = new TestSeq().isIntermediate(type, mockCtx)

        then:
        1 * mockCtx.isDeclared(type) >> false
        0 * _

        expect:
        !result
    }

    def 'isIntermediate compares the erasure of the type against the erasure of the intermediate'() {
        ResolveCtx mockCtx = Mock()
        TypeMirror type = Mock()
        TypeMirror erasedType = Mock()
        TypeElement intermediate = Mock()
        TypeMirror intermediateType = Mock()
        TypeMirror erasedIntermediate = Mock()

        when:
        def result = new TestSeq().isIntermediate(type, mockCtx)

        then:
        1 * mockCtx.isDeclared(type) >> true
        1 * mockCtx.typeElementNamed('java.util.stream.Stream') >> intermediate
        1 * intermediate.asType() >> intermediateType
        1 * mockCtx.erasure(type) >> erasedType
        1 * mockCtx.erasure(intermediateType) >> erasedIntermediate
        1 * mockCtx.isSameType(erasedType, erasedIntermediate) >> same
        0 * _

        expect:
        result == same

        where:
        same << [true, false]
    }

    def 'intermediateElement reads the first type argument of the intermediate'() {
        when:
        def element = new TestSeq().intermediateElement(use(streamOfString))

        then:
        0 * _

        expect:
        ctx.isSameType(element.type, STRING)
    }

    def 'intermediateOf forms the intermediate erasure over a reference element'() {
        when:
        def intermediate = new TestSeq().intermediateOf(use(STRING), ctx)

        then:
        0 * _

        expect:
        ctx.isSameType(intermediate.get().type, streamOfString)
    }

    def 'intermediateOf is empty for a non-reference element'() {
        when:
        def intermediate = new TestSeq().intermediateOf(use(FakeType.marker(TypeKind.INT)), ctx)

        then:
        0 * _

        expect:
        !intermediate.present
    }

    def 'unary renders the snippet over the single incoming value'() {
        def operand = CodeBlock.of('$L', 'operand')
        def rendered = CodeBlock.of('$L', 'rendered')
        def wrong = CodeBlock.of('$L', 'wrong')
        Container.UnarySnippet snippet = { CodeBlock value -> value == operand ? rendered : wrong } as Container.UnarySnippet
        IncomingValues inputs = Mock()

        when:
        def result = new TestSeq().unary(snippet).render(inputs)

        then:
        1 * inputs.single() >> operand
        0 * _

        expect:
        result.toString() == rendered.toString()
    }

    // ---- containerOf (already-protected test seam) ----------------------------------------------------------

    def 'containerOf builds this kind over a reference element when a kindErasure exists'() {
        when:
        def container = new TestSeq().containerOf(use(STRING), ctx)

        then:
        0 * _

        expect:
        ctx.isSameType(container.get().type, listOfString)
    }

    def 'containerOf is empty for a non-reference element'() {
        when:
        def container = new TestSeq().containerOf(use(FakeType.marker(TypeKind.INT)), ctx)

        then:
        0 * _

        expect:
        !container.present
    }

    def 'containerOf is empty when the kind has no erasure'() {
        when:
        def container = new TestSeq(hasKindErasure: false).containerOf(use(STRING), ctx)

        then:
        0 * _

        expect:
        !container.present
    }

    /** A single-port {@link IncomingValues} for driving an {@link OperationCodegen}'s render directly. */
    private static IncomingValues singleInput(final CodeBlock value) {
        [single: { -> value }] as IncomingValues
    }

    private static ProduceDemand demand(final TypeMirror target, final Nullability nullness = Nullability.NON_NULL,
                                        final TypeUse source = null) {
        [
                target          : { use(target, nullness) },
                source          : { Optional.ofNullable(source) },
                directive       : { Optional.empty() },
                declaredChildren: { [] as Set },
                declaredTarget  : { Optional.empty() },
                isElement       : { false },
        ] as ProduceDemand
    }

    /** A List-shaped sequence: matches List, element is its first type argument, optionally has a List.of wrap. */
    static class TestSeq extends Container {

        boolean wrappable = true
        boolean hasKindErasure = true

        @Override
        Optional<UnarySnippet> iterate() {
            Optional.of({ container -> CodeBlock.of('$L.stream()', container) } as UnarySnippet)
        }

        @Override
        Optional<UnarySnippet> collect(final TypeUse target, final ResolveCtx c) {
            Optional.of({ stream -> CodeBlock.of('$L.toList()', stream) } as UnarySnippet)
        }

        @Override
        Optional<UnarySnippet> wrap() {
            wrappable
                    ? Optional.of({ scalar -> CodeBlock.of('$T.of($L)', List, scalar) } as UnarySnippet)
                    : Optional.empty()
        }

        @Override
        protected boolean matches(final TypeMirror type, final ResolveCtx c) {
            Containers.isList(type, c)
        }

        @Override
        protected TypeUse element(final TypeUse type, final ResolveCtx c) {
            type.argument(0)
        }

        @Override
        protected Optional<TypeElement> kindErasure(final ResolveCtx c) {
            hasKindErasure ? Optional.ofNullable(c.typeElementNamed('java.util.List')) : Optional.empty()
        }

        @Override
        protected TypeElement intermediateErasure(final ResolveCtx c) {
            c.typeElementNamed('java.util.stream.Stream')
        }
    }

    /** An Optional-shaped presence wrapper: matches Optional, element is its first type argument, no collect. */
    static class TestWrapper extends Container {

        boolean wrapNullable = false
        boolean hasKindErasure = true

        @Override
        Optional<UnarySnippet> iterate() {
            Optional.of({ container -> CodeBlock.of('$L.stream()', container) } as UnarySnippet)
        }

        @Override
        Optional<UnarySnippet> wrap() {
            Optional.of({ scalar -> CodeBlock.of('$T.ofNullable($L)', Optional, scalar) } as UnarySnippet)
        }

        @Override
        Optional<UnarySnippet> unwrap() {
            Optional.of({ wrapper -> CodeBlock.of('$L.orElse(null)', wrapper) } as UnarySnippet)
        }

        @Override
        Optional<ScopeCodegen> mapPresence() {
            Optional.of({ operand, var, body -> CodeBlock.of('$L.map($N -> $L)', operand, var, body) } as ScopeCodegen)
        }

        @Override
        protected boolean matches(final TypeMirror type, final ResolveCtx c) {
            Containers.isOptional(type, c)
        }

        @Override
        protected TypeUse element(final TypeUse type, final ResolveCtx c) {
            type.argument(0)
        }

        @Override
        protected Nullability wrapNullness() {
            wrapNullable ? Nullability.NULLABLE : Nullability.NON_NULL
        }

        @Override
        protected Optional<TypeElement> kindErasure(final ResolveCtx c) {
            hasKindErasure ? Optional.ofNullable(c.typeElementNamed('java.util.Optional')) : Optional.empty()
        }

        @Override
        protected TypeElement intermediateErasure(final ResolveCtx c) {
            c.typeElementNamed('java.util.stream.Stream')
        }
    }

    /** A minimal container supplying none of the optional snippets — every optional operation stays absent. */
    static class TestBare extends Container {

        @Override
        protected boolean matches(final TypeMirror type, final ResolveCtx c) {
            Containers.isList(type, c)
        }

        @Override
        protected TypeUse element(final TypeUse type, final ResolveCtx c) {
            type.argument(0)
        }

        @Override
        protected Optional<TypeElement> kindErasure(final ResolveCtx c) {
            Optional.ofNullable(c.typeElementNamed('java.util.List'))
        }

        @Override
        protected TypeElement intermediateErasure(final ResolveCtx c) {
            c.typeElementNamed('java.util.stream.Stream')
        }
    }

    /** A coerced stand-in: only the members listed are answered; the fake seam compares these by identity. */
    private static <T> T standIn(final Class<T> type, final Map<String, Closure> members) {
        members.asType(type)
    }
}
