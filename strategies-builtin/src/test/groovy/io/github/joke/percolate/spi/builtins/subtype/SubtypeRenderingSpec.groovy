package io.github.joke.percolate.spi.builtins.subtype

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.Branch
import io.github.joke.percolate.spi.BranchBody
import io.github.joke.percolate.spi.BranchRenderContext
import io.github.joke.percolate.spi.ResolveCtx
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.SourceVersion
import javax.lang.model.type.TypeMirror
import javax.lang.model.type.TypeVisitor

/**
 * The statements of a selection by subtype.
 */
@Tag('unit')
class SubtypeRenderingSpec extends Specification {

    static final CodeBlock EMPTY = CodeBlock.builder().build()

    ResolveCtx ctx = Mock()
    BranchRenderContext context = Mock()
    SubtypeRendering rendering = new SubtypeRendering()

    static String text(final CodeBlock code) {
        code.toString()
    }

    static BranchBody body(final String value, final String declarations = null) {
        def declared = declarations == null ? EMPTY : CodeBlock.builder().addStatement(declarations).build()
        new BranchBody(declared, CodeBlock.of(value))
    }

    // JavaPoet asks a mirror for its name through a visitor.
    TypeMirror dogType() {
        TypeMirror type = Stub()
        type.accept({ it instanceof TypeVisitor }) { it != 0 } >> ClassName.get('p', 'Dog')
        type
    }

    def 'the form follows the source level and the style: #level #style'() {
        SubtypeRendering spy = Spy()

        when:
        def code = spy.render(context, ctx)

        then:
        1 * context.sourceVersion() >> SourceVersion.valueOf("RELEASE_${level}")
        1 * ctx.option('percolate.switch.style') >> Optional.ofNullable(style)
        switches * spy.typeSwitch(context) >> CodeBlock.of('switch')
        tests * spy.tests(context, pattern) >> CodeBlock.of('tests')
        1 * spy._
        0 * _

        expect:
        code.toString() == (switches ? 'switch' : 'tests')

        where:
        level | style     | switches | tests | pattern
        11    | null      | 0        | 1     | false
        15    | null      | 0        | 1     | false
        16    | null      | 0        | 1     | true
        17    | 'arrow'   | 0        | 1     | true
        21    | null      | 1        | 0     | false
        21    | 'classic' | 0        | 1     | true
        21    | 'arrow'   | 1        | 0     | false
    }

    def 'a switch has an arm for each branch and a default for the other values'() {
        SubtypeRendering spy = Spy()
        def branch = new Branch(dogType(), 'dog', EMPTY, body('a()'))
        def other = body('b()')

        when:
        def code = spy.typeSwitch(context)

        then:
        1 * context.source() >> CodeBlock.of('pet')
        1 * context.branches() >> [branch]
        1 * context.otherwise() >> Optional.of(other)
        1 * spy.arm({ CodeBlock label -> label.toString() == 'case p.Dog dog' }, branch.body) >> CodeBlock.of('dog;\n')
        1 * spy.arm({ CodeBlock label -> label.toString() == 'default' }, other) >> CodeBlock.of('other;\n')
        1 * spy._
        0 * _

        expect:
        code.toString() == 'return switch (pet) {\n  dog;\n  other;\n};\n'
    }

    def 'an arm without local variables is one expression, else a block that yields'() {
        expect:
        text(rendering.arm(CodeBlock.of('default'), body('a()'))) == 'default -> a();\n'
        text(rendering.arm(CodeBlock.of('default'), body('a()', 'int x = 1'))) ==
                'default -> {\n  int x = 1;\n  yield a();\n}\n'
    }

    def 'the tests of each branch end with the other values'() {
        SubtypeRendering spy = Spy()
        def branch = new Branch(dogType(), 'dog', EMPTY, body('a()'))
        def other = body('b()')

        when:
        def code = spy.tests(context, true)

        then:
        1 * context.branches() >> [branch]
        1 * context.source() >> CodeBlock.of('pet')
        1 * spy.test(CodeBlock.of('pet'), branch, true) >> CodeBlock.of('test;')
        1 * context.otherwise() >> Optional.of(other)
        1 * spy.returned(other) >> CodeBlock.of('other;')
        1 * spy._
        0 * _

        expect:
        code.toString() == 'test;other;'
    }

    def 'without a body for other values, an unknown subtype throws'() {
        SubtypeRendering spy = Spy()

        when:
        def code = spy.tests(context, false)

        then:
        1 * context.branches() >> []
        1 * context.otherwise() >> Optional.empty()
        1 * spy.unknown() >> CodeBlock.of('unknown;')
        1 * spy._
        0 * _

        expect:
        code.toString() == 'unknown;'
    }

    def 'a test declares the variable in the pattern or with a cast'() {
        def cast = CodeBlock.builder().addStatement('p.Dog dog = (p.Dog) pet').build()
        def branch = new Branch(dogType(), 'dog', cast, body('a()'))
        def source = CodeBlock.of('pet')

        expect:
        text(rendering.test(source, branch, true)) == 'if (pet instanceof p.Dog dog) {\n  return a();\n}\n'
        text(rendering.test(source, branch, false)) ==
                'if (pet instanceof p.Dog) {\n  p.Dog dog = (p.Dog) pet;\n  return a();\n}\n'
    }

    def 'the body of a branch is returned with its local variables'() {
        expect:
        text(rendering.returned(body('a()', 'int x = 1'))) == 'int x = 1;\nreturn a();\n'
        text(rendering.unknown()) == 'throw new java.lang.IllegalStateException("Unexpected subtype");\n'
    }
}
