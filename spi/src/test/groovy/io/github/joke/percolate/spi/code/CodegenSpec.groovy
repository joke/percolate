package io.github.joke.percolate.spi.code

import io.github.joke.percolate.lib.javapoet.CodeBlock
import spock.lang.Specification
import spock.lang.Tag

/** The forms of a {@link Codegen}, and {@link Codegen#after}. */
@Tag('unit')
class CodegenSpec extends Specification {

    CodeContext context = Mock()
    CodeContext given = Mock()
    Codegen code = Mock()

    def 'a code that states no form is an expression with the target type'() {
        Codegen plain = { CodeBlock.of('a') }

        expect:
        plain.form() == Codegen.Form.EXPRESSION
    }

    def '#form code renders its own code and states its form'() {
        def formed = factory(code)

        when:
        def rendered = formed.render(context)

        then:
        1 * code.render(context) >> CodeBlock.of('a')
        0 * _

        expect:
        rendered.toString() == 'a'
        formed.form() == form

        where:
        form                    | factory
        Codegen.Form.INFERRED   | { Codegen.inferred(it) }
        Codegen.Form.STATEMENTS | { Codegen.statements(it) }
    }

    def 'a code after another keeps its form and gets only the result of the other as its value'() {
        Codegen first = Mock()
        def chained = Codegen.inferred(code).after(first)

        when:
        def rendered = chained.render(context)

        then:
        1 * first.render(context) >> CodeBlock.of('mapped')
        1 * context.with(CodeBlock.of('mapped')) >> given
        1 * code.render(given) >> CodeBlock.of('closed')
        0 * _

        expect:
        rendered.toString() == 'closed'
        chained.form() == Codegen.Form.INFERRED
    }
}
