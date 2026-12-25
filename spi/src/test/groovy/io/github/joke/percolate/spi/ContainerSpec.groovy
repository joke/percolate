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
 * The {@link Container} base through a sequence-shaped and a wrapper-shaped subclass: which rules it offers for a goal,
 * and how it views a source. Which kind a container is follows from the snippets that it supplies.
 */
@Tag('unit')
class ContainerSpec extends Specification {

    TypeElement listElement = standIn(TypeElement, [asType: { -> FakeType.declared(listElement) }])
    TypeElement optionalElement = standIn(TypeElement, [asType: { -> FakeType.declared(optionalElement) }])
    TypeElement streamElement = standIn(TypeElement, [asType: { -> FakeType.declared(streamElement) }])
    TypeElement setElement = standIn(TypeElement, [:])
    TypeElement stringElement = standIn(TypeElement, [:])

    FakeResolveCtx ctx = new FakeResolveCtx().tap {
        named('java.util.List', listElement)
        named('java.util.Optional', optionalElement)
        named('java.util.stream.Stream', streamElement)
    }

    TypeMirror string = FakeType.declared(stringElement)
    TypeMirror listOfString = FakeType.declared(listElement, string)
    TypeMirror setOfString = FakeType.declared(setElement, string)
    TypeMirror optionalOfString = FakeType.declared(optionalElement, string)
    TypeMirror streamOfString = FakeType.declared(streamElement, string)

    def 'a sequence iterates from its own kind into the intermediate'() {
        when:
        def rules = new TestSeq().rules(goal(use(streamOfString)), ctx).toList()

        then:
        0 * _

        expect:
        rules*.label == ['iterate']
        rules[0].weight == Weights.CONTAINER
        rules[0].premises == [Premise.from(use(listOfString))]
        ctx.isSameType(rules[0].premises[0].type.type, listOfString)
    }

    def 'a wrapper iterates from its own kind, with its own code'() {
        IncomingValues inputs = Mock()
        def rules = new TestWrapper().rules(goal(use(streamOfString)), ctx).toList()

        when:
        def rendered = rules[0].codegen.render(inputs)

        then:
        1 * inputs.single() >> CodeBlock.of('x')
        0 * _

        expect:
        rules*.label == ['iterate']
        rules[0].premises == [Premise.from(use(optionalOfString))]
        rendered.toString() == 'x.stream()'
    }

    def 'a sequence collects the intermediate and wraps one value'() {
        def sequence = new TestSeq()

        when:
        def rules = sequence.rules(goal(use(listOfString, Nullability.NULLABLE)), ctx).toList()

        then:
        0 * _

        expect:
        rules*.label == ['collect', 'wrap']
        rules*.weight == [Weights.CONTAINER, Weights.CONTAINER]
        rules[0].premises == [Premise.from(use(streamOfString))]
        ctx.isSameType(rules[0].premises[0].type.type, streamOfString)
        rules[1].premises == [Premise.from(use(string))]
        sequence.collected == use(listOfString)
        rules[1].premises[0].type.nullness == Nullability.NON_NULL
    }

    def 'the code of each rule renders its own snippet'() {
        IncomingValues inputs = Mock()
        def rules = new TestSeq().rules(goal(use(listOfString)), ctx).toList()

        when:
        def rendered = rules*.codegen*.render(inputs)*.toString()

        then:
        2 * inputs.single() >> CodeBlock.of('x')
        0 * _

        expect:
        rendered == ['x.toList()', 'java.util.List.of(x)']
    }

    def 'a container that does not open for a goal does not iterate'() {
        when:
        def rules = new TestSeq(open: false).rules(goal(use(streamOfString)), ctx).toList()

        then:
        0 * _

        expect:
        rules.empty
    }

    def 'each view of the source that is of the kind gives one mapping from its non-null form'() {
        def source = use(setOfString, Nullability.NULLABLE)
        def view = use(optionalOfString, Nullability.NULLABLE)
        ctx.views(source, source, view, view)

        when:
        def rules = new TestWrapper().rules(goal(use(optionalOfString), source), ctx).toList()

        then:
        0 * _

        expect:
        rules*.label == ['wrap', 'map']
        rules[1].premises == [Premise.from(use(optionalOfString)), Premise.each(use(string), use(string))]
    }

    def 'a container declines a target that is neither its kind nor its intermediate'() {
        when:
        def rules = new TestSeq().rules(goal(use(setOfString)), ctx).toList()

        then:
        0 * _

        expect:
        rules.empty
    }

    def 'a wrapper wraps one value and maps the content of a source of its kind'() {
        def source = use(optionalOfString)

        when:
        def rules = new TestWrapper().rules(goal(use(optionalOfString), source), ctx).toList()

        then:
        0 * _

        expect:
        rules*.label == ['wrap', 'map']
        rules[1].weight == Weights.CONTAINER
        rules[1].premises == [Premise.from(source), Premise.each(use(string), use(string))]
    }

    def 'a wrapper without a source of its kind maps nothing'() {
        when:
        def rules = new TestWrapper().rules(goal(use(optionalOfString), use(string)), ctx).toList()

        then:
        0 * _

        expect:
        rules*.label == ['wrap']
    }

    def 'the value that is wrapped has the nullness that the wrap accepts: #nullness'() {
        def source = use(optionalOfString)

        when:
        def rules = new TestWrapper(wrapNullable: wrapNullable).rules(goal(use(optionalOfString), source), ctx).toList()

        then:
        0 * _

        expect:
        rules[0].premises[0].type.nullness == nullness
        rules[1].premises[1].type.nullness == nullness

        where:
        wrapNullable | nullness
        true         | Nullability.NULLABLE
        false        | Nullability.NON_NULL
    }

    def 'a wrapper unwraps into a nullable target only, from its source as it is'() {
        when:
        def rules = new TestWrapper().rules(goal(use(string, nullness)), ctx).toList()

        then:
        0 * _

        expect:
        rules*.label == labels
        rules*.weight == labels.collect { Weights.CONTAINER + 2 * Weights.TIE_BREAK }
        rules*.premises == labels.collect { [Premise.source(use(optionalOfString))] }
        rules.every { ctx.isSameType(it.premises[0].type.type, optionalOfString) }
        rules.every { it.codegen instanceof OperationCodegen }

        where:
        nullness             | labels
        Nullability.NON_NULL | []
        Nullability.NULLABLE | ['unwrap']
    }

    def 'a value becomes no element if this hides its own elements'() {
        ctx.assignable(streamOfString, string)
        ctx.named('java.lang.Iterable', setElement)

        when:
        def rules = new TestSeq().rules(goal(use(listOfString), use(streamOfString)), ctx).toList()

        then:
        0 * _

        expect:
        rules*.label == ['collect']
    }

    def 'a wrap of a subtype weighs one step more'() {
        def subtype = FakeType.marker(TypeKind.OTHER)
        ctx.assignable(subtype, string)
        ctx.named('java.lang.Iterable', setElement)
        ctx.named('java.util.Map', setElement)

        when:
        def rules = new TestSeq().rules(goal(use(listOfString), use(subtype)), ctx).toList()

        then:
        0 * _

        expect:
        rules.find { it.label == 'wrap' }.weight == Weights.CONTAINER + Weights.STEP
    }

    def 'a raw container has no element, so it is neither made nor viewed'() {
        def raw = use(FakeType.declared(listElement))

        when:
        def rules = new TestSeq().rules(goal(raw), ctx).toList()
        def views = new TestSeq().project(raw, ctx).toList()

        then:
        0 * _

        expect:
        rules.empty
        views.empty
    }

    def 'a container that can be opened views its own kind as the intermediate'() {
        when:
        def views = new TestSeq().project(use(listOfString), ctx).toList()

        then:
        0 * _

        expect:
        views == [use(streamOfString)]
    }

    def 'a container gives no view of a source of a different kind, or if it cannot be opened'() {
        when:
        def different = new TestSeq().project(use(optionalOfString), ctx).toList()
        def closed = new TestBare().project(use(listOfString), ctx).toList()

        then:
        0 * _

        expect:
        different.empty
        closed.empty
    }

    def 'a container views a subtype as its own kind'() {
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

    def 'a kind without an erasure maps no content and a bare container offers nothing'() {
        when:
        def mapped = new TestWrapper(hasKindErasure: false)
                .rules(goal(use(optionalOfString), use(optionalOfString)), ctx).toList()
        def bare = new TestBare().rules(goal(use(listOfString, Nullability.NULLABLE)), ctx).toList()

        then:
        0 * _

        expect:
        mapped*.label == ['wrap', 'map']
        bare.empty
    }

    def 'a primitive element forms no intermediate, so it is not collected'() {
        def listOfInt = FakeType.declared(listElement, FakeType.marker(TypeKind.INT))

        when:
        def rules = new TestSeq().rules(goal(use(listOfInt)), ctx).toList()

        then:
        0 * _

        expect:
        rules*.label == ['wrap']
    }

    def 'nothing is iterated into an intermediate with an element that this kind cannot hold'() {
        def rules = Stream.<Rule> builder()
        def streamOfInt = FakeType.declared(streamElement, FakeType.marker(TypeKind.INT))

        when:
        new TestSeq().iterateInto(use(streamOfInt), ctx, rules)

        then:
        0 * _

        expect:
        rules.build().toList().empty
    }

    def 'a type that is not declared is not the intermediate, and nothing is erased'() {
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

    def 'the intermediate is compared by the erasure of both types: #same'() {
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

    def 'the code of a rule renders the snippet over the single incoming value'() {
        def operand = CodeBlock.of('$L', 'operand')
        Container.UnarySnippet snippet = { CodeBlock value -> CodeBlock.of('open($L)', value) } as Container.UnarySnippet
        IncomingValues inputs = Mock()

        when:
        def result = new TestSeq().unary(snippet).render(inputs)

        then:
        1 * inputs.single() >> operand
        0 * _

        expect:
        result.toString() == 'open(operand)'
    }

    private static Goal goal(final TypeUse target, final TypeUse source = null) {
        [
                target   : { target },
                source   : { Optional.ofNullable(source) },
                members  : { [] as Set },
                options  : { [] },
                isElement: { false },
        ] as Goal
    }

    /** A List-shaped sequence: matches List, element is its first type argument, optionally has a List.of wrap. */
    static class TestSeq extends Container {

        boolean wrappable = true
        boolean hasKindErasure = true
        boolean open = true
        TypeUse collected

        @Override
        protected boolean opensFor(final Goal goal, final ResolveCtx c) {
            open
        }

        @Override
        Optional<UnarySnippet> iterate() {
            Optional.of({ container -> CodeBlock.of('$L.stream()', container) } as UnarySnippet)
        }

        @Override
        Optional<UnarySnippet> collect(final TypeUse target, final ResolveCtx c) {
            collected = target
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
