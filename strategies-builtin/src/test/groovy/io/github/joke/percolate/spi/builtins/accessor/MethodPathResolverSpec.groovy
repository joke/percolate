package io.github.joke.percolate.spi.builtins.accessor

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import javax.lang.model.type.TypeKind
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/**
 * {@link MethodPathResolver} unit-tested mock-only over the {@link ResolveCtx} type-query seam (change
 * {@code cutover-strategies-to-mock-seam}): member reflection is stubbed on a mocked {@code ResolveCtx} over opaque
 * {@link ExecutableElement} member tokens. No javac, no {@code ResolveCtxBuilder}, no shape fixtures. It does not
 * gate behaviour on {@code ElementKind.RECORD}: a canonical record accessor and a non-record fluent accessor are
 * matched identically, as no-arg methods named after the segment.
 */
@Tag('unit')
class MethodPathResolverSpec extends Specification {

    ResolveCtx ctx = Mock()
    MethodPathResolver methodPathResolver = new MethodPathResolver()
    TypeMirror parentType = Mock()
    TypeElement parent = Mock()

    def 'matches a canonical record accessor as a unary operation typed to the return type'() {
        ExecutableElement method = Mock()
        TypeMirror returnType = Mock()
        TypeElement declaring = Mock()

        when:
        def specs = methodPathResolver.reads(TypeUse.nonNull(parentType), 'x', ctx).toList()

        then:
        1 * ctx.asTypeElement(parentType) >> Optional.of(parent)
        1 * ctx.membersOf(parent) >> Stream.of(method)
        1 * ctx.isMethod(method) >> true
        1 * method.parameters >> []
        1 * method.enclosingElement >> declaring
        1 * declaring.qualifiedName >> nameOf('io.example.Person')
        1 * method.simpleName >> nameOf('x')
        1 * method.returnType >> returnType
        1 * ctx.typeUse(returnType, method) >> TypeUse.nonNull(returnType)
        0 * _

        expect:
        specs.size() == 1
        def spec = specs[0]
        spec.codegen instanceof OperationCodegen
        spec.result.type.is(returnType)
        spec.result.nullness == Nullability.NON_NULL
        spec.weight == Weights.STEP_METHOD
    }

    def 'matches a non-record fluent-style accessor'() {
        ExecutableElement method = Mock()
        TypeMirror returnType = Mock()
        TypeElement declaring = Mock()

        when:
        def specs = methodPathResolver.reads(TypeUse.nonNull(parentType), 'street', ctx).toList()

        then:
        1 * ctx.asTypeElement(parentType) >> Optional.of(parent)
        1 * ctx.membersOf(parent) >> Stream.of(method)
        1 * ctx.isMethod(method) >> true
        1 * method.parameters >> []
        1 * method.enclosingElement >> declaring
        1 * declaring.qualifiedName >> nameOf('io.example.Person')
        1 * method.simpleName >> nameOf('street')
        1 * method.returnType >> returnType
        1 * ctx.typeUse(returnType, method) >> TypeUse.nonNull(returnType)
        0 * _

        expect:
        specs.size() == 1
        specs[0].result.type.is(returnType)
        specs[0].weight == Weights.STEP_METHOD
    }

    def 'rejects parameterised methods of the same name'() {
        ExecutableElement method = Mock()
        VariableElement param = Mock()
        TypeElement declaring = Mock()

        when:
        def specs = methodPathResolver.reads(TypeUse.nonNull(parentType), 'getName', ctx).toList()

        then:
        1 * ctx.asTypeElement(parentType) >> Optional.of(parent)
        1 * ctx.membersOf(parent) >> Stream.of(method)
        1 * ctx.isMethod(method) >> true
        1 * method.enclosingElement >> declaring
        1 * declaring.qualifiedName >> nameOf('io.example.Person')
        1 * method.parameters >> [param]
        0 * _

        expect:
        specs.empty
    }

    def 'ignores methods declared on java.lang.Object'() {
        ExecutableElement method = Mock()
        TypeElement objectElement = Mock()

        when:
        def specs = methodPathResolver.reads(TypeUse.nonNull(parentType), 'toString', ctx).toList()

        then:
        1 * ctx.asTypeElement(parentType) >> Optional.of(parent)
        1 * ctx.membersOf(parent) >> Stream.of(method)
        1 * ctx.isMethod(method) >> true
        1 * method.enclosingElement >> objectElement
        1 * objectElement.qualifiedName >> nameOf('java.lang.Object')
        0 * _

        expect:
        specs.empty
    }

    def 'returns empty for non-declared parent types'() {
        when:
        def specs = methodPathResolver.reads(TypeUse.nonNull(parentType), 'length', ctx).toList()

        then:
        1 * ctx.asTypeElement(parentType) >> Optional.empty()
        0 * _

        expect:
        specs.empty
    }

    def 'matchAccessor rejects a method whose name does not match the segment'() {
        ExecutableElement method = Mock()
        TypeElement enclosing = Mock()

        when:
        def matched = methodPathResolver.matchAccessor(method, 'street', ctx)

        then:
        1 * ctx.isMethod(method) >> true
        1 * method.parameters >> []
        1 * method.enclosingElement >> enclosing
        1 * enclosing.qualifiedName >> nameOf('io.example.Person')
        1 * method.simpleName >> nameOf('other')
        0 * _

        expect:
        matched.empty
    }

    def 'matchAccessor matches a no-arg method whose name equals the segment exactly'() {
        ExecutableElement method = Mock()
        TypeElement enclosing = Mock()

        when:
        def matched = methodPathResolver.matchAccessor(method, 'street', ctx)

        then:
        1 * ctx.isMethod(method) >> true
        1 * method.parameters >> []
        1 * method.enclosingElement >> enclosing
        1 * enclosing.qualifiedName >> nameOf('io.example.Person')
        1 * method.simpleName >> nameOf('street')
        0 * _

        expect:
        matched.get().is(method)
    }

    def 'the method #name with a #kind result, static: #isStatic, is listed as #listed'() {
        ExecutableElement method = Mock()
        TypeElement enclosing = Mock()
        TypeMirror returnType = Mock()

        when:
        def segment = methodPathResolver.segment(method, ctx)

        then:
        1 * ctx.isMethod(method) >> true
        1 * method.enclosingElement >> enclosing
        1 * enclosing.qualifiedName >> nameOf('io.example.Person')
        1 * method.parameters >> []
        1 * ctx.isStatic(method) >> isStatic
        results * method.returnType >> returnType
        results * returnType.kind >> kind
        names * method.simpleName >> nameOf(name)
        0 * _

        expect:
        segment == listed

        where:
        name      | kind              | isStatic | results | names | listed
        'street'  | TypeKind.DECLARED | false    | 1       | 1     | Optional.of('street')
        'getName' | TypeKind.DECLARED | false    | 1       | 1     | Optional.empty()
        'isOpen'  | TypeKind.DECLARED | false    | 1       | 1     | Optional.empty()
        'island'  | TypeKind.DECLARED | false    | 1       | 1     | Optional.of('island')
        'hashCode' | TypeKind.INT     | false    | 1       | 1     | Optional.empty()
        'run'     | TypeKind.VOID     | false    | 1       | 0     | Optional.empty()
        'of'      | TypeKind.DECLARED | true     | 0       | 0     | Optional.empty()
    }

    def 'step renders a zero-arg method call named after the segment and carries the STEP_METHOD weight'() {
        ExecutableElement method = Mock()
        TypeMirror returnType = Mock()

        when:
        def step = methodPathResolver.step(method, 'street')
        def rendered = CodeBlock.of('$L\n', step.codegen.render(singleInput(CodeBlock.of('$N', 'p')))).toString()

        then:
        1 * method.returnType >> returnType
        0 * _

        expect:
        step.outputType.is(returnType)
        step.member.is(method)
        step.label == 'street()'
        step.weight == Weights.STEP_METHOD
        rendered.contains('p.street()')
    }

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }

    private static IncomingValues singleInput(final CodeBlock value) {
        [single: { -> value }] as IncomingValues
    }
}
