package io.github.joke.percolate.spi

import io.github.joke.percolate.lib.javapoet.CodeBlock
import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class ScopeCodegenSpec extends Specification {

    def 'the body #body only reads the variable: #expected'() {
        expect:
        ScopeCodegen.isPassedOn(body, 'item') == expected

        where:
        body                                | expected
        CodeBlock.of('item')                | true
        CodeBlock.of('other')               | false
        CodeBlock.of('item$Z.stream()')     | false
        CodeBlock.of('$L$Z.get()', 'item')  | false
    }
}
