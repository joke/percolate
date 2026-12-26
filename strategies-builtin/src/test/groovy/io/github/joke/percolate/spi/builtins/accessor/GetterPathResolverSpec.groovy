package io.github.joke.percolate.spi.builtins.accessor

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.IncomingValues
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.OperationCodegen
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Weights
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.element.VariableElement
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/**
 * {@link GetterPathResolver} unit-tested mock-only over the {@link ResolveCtx} type-query seam (change
 * {@code cutover-strategies-to-mock-seam}): member reflection is stubbed on a mocked {@code ResolveCtx} over opaque
 * {@link ExecutableElement} member tokens. No javac, no {@code ResolveCtxBuilder}, no shape fixtures.
 */
@Tag('unit')
class GetterPathResolverSpec extends Specification {

    ResolveCtx ctx = Mock()
    GetterPathResolver getterPathResolver = new GetterPathResolver()
    TypeMirror parentType = Mock()
    TypeElement parent = Mock()

    def 'matches a getX accessor as a unary operation typed to the return type'() {
        ExecutableElement getter = Mock()
        TypeMirror returnType = Mock()
        TypeElement declaring = Mock()

        when:
        def specs = getterPathResolver.reads(TypeUse.nonNull(parentType), 'name', ctx).toList()

        then:
        1 * ctx.asTypeElement(parentType) >> Optional.of(parent)
        1 * ctx.membersOf(parent) >> Stream.of(getter)
        1 * ctx.isMethod(getter) >> true
        1 * getter.enclosingElement >> declaring
        1 * declaring.qualifiedName >> nameOf('io.example.Person')
        1 * getter.parameters >> []
        2 * getter.simpleName >> nameOf('getName')
        1 * getter.returnType >> returnType
        1 * ctx.typeUse(returnType, getter) >> TypeUse.nonNull(returnType)
        0 * _

        expect:
        specs.size() == 1
        def spec = specs[0]
        spec.codegen instanceof OperationCodegen
        spec.weight == Weights.STEP_GETTER
        spec.result.type.is(returnType)
        spec.result.nullness == Nullability.NON_NULL
    }

    def 'reads the produced value at its member'() {
        ExecutableElement getter = Mock()
        TypeElement declaring = Mock()
        TypeMirror returnType = Mock()

        when:
        def specs = getterPathResolver
                .reads(TypeUse.nonNull(parentType), 'name', ctx).toList()

        then:
        1 * ctx.asTypeElement(parentType) >> Optional.of(parent)
        1 * ctx.membersOf(parent) >> Stream.of(getter)
        1 * ctx.isMethod(getter) >> true
        1 * getter.enclosingElement >> declaring
        1 * declaring.qualifiedName >> nameOf('io.example.Person')
        1 * getter.parameters >> []
        2 * getter.simpleName >> nameOf('getName')
        1 * getter.returnType >> returnType
        1 * ctx.typeUse(returnType, getter) >> TypeUse.nullable(returnType)
        0 * _

        expect:
        specs.size() == 1
        specs[0].result.nullness == Nullability.NULLABLE
    }

    def 'matches an isX accessor for a boolean-returning method'() {
        ExecutableElement getter = Mock()
        TypeElement declaring = Mock()
        TypeMirror returnType = Mock()

        when:
        def specs = getterPathResolver.reads(TypeUse.nonNull(parentType), 'flag', ctx).toList()

        then:
        1 * ctx.asTypeElement(parentType) >> Optional.of(parent)
        1 * ctx.membersOf(parent) >> Stream.of(getter)
        2 * ctx.isMethod(getter) >> true
        2 * getter.enclosingElement >> declaring
        2 * declaring.qualifiedName >> nameOf('io.example.Person')
        2 * getter.parameters >> []
        3 * getter.simpleName >> nameOf('isFlag')
        2 * getter.returnType >> returnType
        1 * ctx.typeUse(returnType, getter) >> TypeUse.nonNull(returnType)
        1 * ctx.kind(returnType) >> TypeKind.BOOLEAN
        0 * _

        expect:
        specs.size() == 1
        specs[0].result.type.is(returnType)
        specs[0].weight == Weights.STEP_GETTER
    }

    def 'rejects parameterized overloads when no zero-arg getter exists'() {
        ExecutableElement getter = Mock()
        TypeElement declaring = Mock()
        VariableElement param = Mock()

        when:
        def specs = getterPathResolver.reads(TypeUse.nonNull(parentType), 'name', ctx).toList()

        then:
        1 * ctx.asTypeElement(parentType) >> Optional.of(parent)
        1 * ctx.membersOf(parent) >> Stream.of(getter)
        2 * ctx.isMethod(getter) >> true
        2 * getter.enclosingElement >> declaring
        2 * declaring.qualifiedName >> nameOf('io.example.Person')
        2 * getter.parameters >> [param]
        0 * _

        expect:
        specs.empty
    }

    def 'ignores methods declared on java.lang.Object'() {
        ExecutableElement getter = Mock()
        TypeElement objectElement = Mock()

        when:
        def specs = getterPathResolver.reads(TypeUse.nonNull(parentType), 'name', ctx).toList()

        then:
        1 * ctx.asTypeElement(parentType) >> Optional.of(parent)
        1 * ctx.membersOf(parent) >> Stream.of(getter)
        2 * ctx.isMethod(getter) >> true
        2 * getter.enclosingElement >> objectElement
        2 * objectElement.qualifiedName >> nameOf('java.lang.Object')
        0 * _

        expect:
        specs.empty
    }

    def 'returns empty for non-declared parent types'() {
        when:
        def specs = getterPathResolver.reads(TypeUse.nonNull(parentType), 'length', ctx).toList()

        then:
        1 * ctx.asTypeElement(parentType) >> Optional.empty()
        0 * _

        expect:
        specs.empty
    }

    def 'a member that is a method without parameters is listed by the name of its property'() {
        ExecutableElement member = Mock()
        TypeElement enclosing = Mock()

        when:
        def segment = getterPathResolver.segment(member, ctx)

        then:
        1 * ctx.isMethod(member) >> true
        1 * member.enclosingElement >> enclosing
        1 * enclosing.qualifiedName >> nameOf('io.example.Person')
        1 * member.parameters >> []
        1 * member.simpleName >> nameOf('getName')
        0 * _

        expect:
        segment == Optional.of('name')
    }

    def 'the getter #name of a #kind result is the property #property'() {
        ExecutableElement method = Mock()
        TypeMirror returnType = Mock()

        when:
        def segment = getterPathResolver.getterSegment(method, ctx)

        then:
        1 * method.simpleName >> nameOf(name)
        booleans * method.returnType >> returnType
        booleans * ctx.kind(returnType) >> kind
        others * ctx.qualifiedName(returnType) >> 'int'
        0 * _

        expect:
        segment == property

        where:
        name       | kind             | booleans | others | property
        'getName'  | TypeKind.DECLARED | 0       | 0      | Optional.of('name')
        'getURL'   | TypeKind.DECLARED | 0       | 0      | Optional.of('URL')
        'getX'     | TypeKind.DECLARED | 0       | 0      | Optional.of('x')
        'isOpen'   | TypeKind.BOOLEAN  | 1       | 0      | Optional.of('open')
        'isNumber' | TypeKind.INT      | 1       | 1      | Optional.empty()
        'get'      | TypeKind.DECLARED | 0       | 0      | Optional.empty()
        'getaway'  | TypeKind.DECLARED | 0       | 0      | Optional.empty()
        'island'   | TypeKind.BOOLEAN  | 0       | 0      | Optional.empty()
        'name'     | TypeKind.DECLARED | 0       | 0      | Optional.empty()
        'setName'  | TypeKind.DECLARED | 0       | 0      | Optional.empty()
    }

    def 'capitalize upper-cases the first character and leaves the rest, empty stays empty'() {
        when:
        def capitalized = getterPathResolver.capitalize('name')
        def already = getterPathResolver.capitalize('Name')
        def empty = getterPathResolver.capitalize('')

        then:
        0 * _

        expect:
        capitalized == 'Name'
        already == 'Name'
        empty == ''
    }

    def 'matchGetter delegates to a zero-arg method named exactly getterName'() {
        ExecutableElement member = Mock()
        TypeElement enclosing = Mock()

        when:
        def matched = getterPathResolver.matchGetter(member, 'getName', ctx)

        then:
        1 * ctx.isMethod(member) >> true
        1 * member.enclosingElement >> enclosing
        1 * enclosing.qualifiedName >> nameOf('io.example.Person')
        1 * member.parameters >> []
        1 * member.simpleName >> nameOf('getName')
        0 * _

        expect:
        matched.get().is(member)
    }

    def 'matchBooleanIs rejects a no-arg isX method whose return type is not boolean'() {
        ExecutableElement member = Mock()
        TypeElement enclosing = Mock()
        TypeMirror returnType = Mock()

        when:
        def matched = getterPathResolver.matchBooleanIs(member, 'isName', ctx)

        then:
        1 * ctx.isMethod(member) >> true
        1 * member.enclosingElement >> enclosing
        1 * enclosing.qualifiedName >> nameOf('io.example.Person')
        1 * member.parameters >> []
        1 * member.simpleName >> nameOf('isName')
        1 * member.returnType >> returnType
        1 * ctx.kind(returnType) >> TypeKind.INT
        1 * ctx.qualifiedName(returnType) >> 'int'
        0 * _

        expect:
        matched.empty
    }

    def 'matchBooleanIs matches a no-arg isX method returning primitive boolean'() {
        ExecutableElement member = Mock()
        TypeElement enclosing = Mock()
        TypeMirror returnType = Mock()

        when:
        def matched = getterPathResolver.matchBooleanIs(member, 'isFlag', ctx)

        then:
        1 * ctx.isMethod(member) >> true
        1 * member.enclosingElement >> enclosing
        1 * enclosing.qualifiedName >> nameOf('io.example.Person')
        1 * member.parameters >> []
        1 * member.simpleName >> nameOf('isFlag')
        1 * member.returnType >> returnType
        1 * ctx.kind(returnType) >> TypeKind.BOOLEAN
        0 * _

        expect:
        matched.get().is(member)
    }

    def 'isBooleanReturn is true for the java.lang.Boolean wrapper return type'() {
        ExecutableElement method = Mock()
        TypeMirror returnType = Mock()

        when:
        def boolean_ = getterPathResolver.isBooleanReturn(method, ctx)

        then:
        1 * method.returnType >> returnType
        1 * ctx.kind(returnType) >> TypeKind.DECLARED
        1 * ctx.qualifiedName(returnType) >> 'java.lang.Boolean'
        0 * _

        expect:
        boolean_
    }

    def 'isBooleanReturn is false for a non-boolean declared return type'() {
        ExecutableElement method = Mock()
        TypeMirror returnType = Mock()

        when:
        def boolean_ = getterPathResolver.isBooleanReturn(method, ctx)

        then:
        1 * method.returnType >> returnType
        1 * ctx.kind(returnType) >> TypeKind.DECLARED
        1 * ctx.qualifiedName(returnType) >> 'java.lang.String'
        0 * _

        expect:
        !boolean_
    }

    def 'step renders a zero-arg method call named after the method, weighted STEP_GETTER'() {
        ExecutableElement method = Mock()
        TypeMirror returnType = Mock()

        when:
        def step = getterPathResolver.step(method)
        def rendered = CodeBlock.of('$L\n', step.codegen.render(singleInput(CodeBlock.of('$N', 'p')))).toString()

        then:
        1 * method.simpleName >> nameOf('getName')
        1 * method.returnType >> returnType
        0 * _

        expect:
        step.outputType.is(returnType)
        step.member.is(method)
        step.label == 'getName()'
        step.weight == Weights.STEP_GETTER
        rendered.contains('p.getName()')
    }

    private static Name nameOf(final String value) {
        [contentEquals: { CharSequence cs -> cs.toString() == value }, toString: { value }] as Name
    }

    private static IncomingValues singleInput(final CodeBlock value) {
        [single: { -> value }] as IncomingValues
    }
}
