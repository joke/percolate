package io.github.joke.percolate.spi

import io.github.joke.percolate.lib.javapoet.CodeBlock
import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class ScopeCodegenSpec extends Specification {

    ScopeCodegen otherwise = Mock()
    CodeBlock operand = CodeBlock.of('o')

    def 'a mapping that keeps its values needs no call for a body that only reads its variable'() {
        def codegen = ScopeCodegen.passingOn(true, { CodeBlock.of('passed($L)', it) }, otherwise)

        when:
        def code = codegen.weave(operand, 'item', CodeBlock.of('item'))

        then:
        0 * _

        expect:
        code.toString() == 'passed(o)'
    }

    def 'the body #body with the types kept=#isSame is woven'() {
        def codegen = ScopeCodegen.passingOn(isSame, { it }, otherwise)

        when:
        def code = codegen.weave(operand, 'item', body)

        then:
        1 * otherwise.weave(operand, 'item', body) >> CodeBlock.of('woven')
        0 * _

        expect:
        code.toString() == 'woven'

        where:
        isSame | body
        false  | CodeBlock.of('item')
        true   | CodeBlock.of('other')
        true   | CodeBlock.of('item$Z.stream()')
        true   | CodeBlock.of('$L$Z.get()', 'item')
    }
}
