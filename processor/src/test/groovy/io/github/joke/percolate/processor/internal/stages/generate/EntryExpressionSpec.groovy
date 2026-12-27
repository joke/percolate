package io.github.joke.percolate.processor.internal.stages.generate

import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.processor.internal.graph.Expr
import io.github.joke.percolate.spi.EntryCodegen
import io.github.joke.percolate.spi.EntryRenderContext
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Rule
import io.github.joke.percolate.spi.ScopeBody
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The expression of a step that converts a key and a value: its names and its two bodies.
 */
@Tag('unit')
class EntryExpressionSpec extends Specification {

    static final TypeUse S = type('S')
    static final TypeUse T = type('T')
    static final TypeUse K = type('K')
    static final TypeUse V = type('V')

    MethodBody body = Mock()
    EntryCodegen codegen = Mock()

    Expr source = new Expr(S, 'prices', Optional.empty())
    Expr key = new Expr(K, 'element', Optional.empty())
    Expr value = new Expr(V, 'element', Optional.empty())
    Expr convertedKey = new Expr(K, '', Optional.empty())
    Expr convertedValue = new Expr(V, '', Optional.empty())

    Expr mapped() {
        def rule = Rule.entries('entries', 1, codegen,
                Premise.source(S), Premise.each('key', K, K), Premise.each('value', V, V))
        def bodies = [new Expr.Body(Optional.of(key), convertedKey), new Expr.Body(Optional.of(value), convertedValue)]
        new Expr(T, 'result', Optional.of(new Expr.Step(rule, [source], bodies)))
    }

    def 'the codegen gets the source, two names and the bodies #name'() {
        def locals = new Locals(source, taken)
        def subject = new EntryExpression(body, locals)
        def target = mapped()
        EntryRenderContext context = null

        when:
        def code = subject.expression(target, target.step.get())

        then:
        1 * body.operand(source) >> CodeBlock.of('prices')
        1 * body.typeOf(target) >> T.type
        1 * codegen.key(entry) >> CodeBlock.of('$N.getKey()', entry)
        1 * codegen.value(entry) >> CodeBlock.of('$N.getValue()', entry)
        1 * body.declarations(convertedKey) >> CodeBlock.builder()
        1 * body.inline(convertedKey) >> CodeBlock.of('k()')
        1 * body.declarations(convertedValue) >> CodeBlock.builder()
        1 * body.inline(convertedValue) >> CodeBlock.of('v()')
        1 * codegen.weave { it instanceof EntryRenderContext } >> { EntryRenderContext given ->
            context = given
            CodeBlock.of('code')
        }
        0 * _

        expect:
        code.toString() == 'code'
        context.source().toString() == 'prices'
        context.entry() == entry
        context.result() == result
        context.key() == new ScopeBody(CodeBlock.builder().build(), CodeBlock.of('k()'))
        context.value() == new ScopeBody(CodeBlock.builder().build(), CodeBlock.of('v()'))
        locals.reference(key).toString() == "${entry}.getKey()"
        locals.reference(value).toString() == "${entry}.getValue()"

        where:
        name                       | taken          || entry    | result
        'with new names'           | []             || 'entry'  | 't'
        'with names that are free' | ['entry', 't'] || 'entry_' | 't_'
    }

    def 'a body keeps the local variables that its value needs'() {
        def subject = new EntryExpression(body, new Locals(source, []))
        def declared = CodeBlock.builder().addStatement('var x = 1')

        when:
        def scope = subject.scopeBody(new Expr.Body(Optional.of(key), convertedKey), CodeBlock.of('e.getKey()'))

        then:
        1 * body.declarations(convertedKey) >> declared
        1 * body.inline(convertedKey) >> CodeBlock.of('x')
        0 * _

        expect:
        scope.declarations.toString() == 'var x = 1;\n'
        scope.value.toString() == 'x'
    }
}
