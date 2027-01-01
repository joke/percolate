package io.github.joke.percolate.spi.code

import io.github.joke.percolate.spi.conversion.Rule
import spock.lang.Specification
import spock.lang.Tag

/**
 * Pins the trimmed codegen surface (readable-graph-dumps): {@code Rule} carries a typed {@code label},
 * {@code Codegen.render} takes only a {@code CodeContext}, and the dead {@code VarNames} /
 * {@code LoopContainerCodegen} types no longer exist in the SPI package.
 */
@Tag('unit')
class CodegenSurfaceSpec extends Specification {

    def 'VarNames is not part of the SPI'() {
        when:
        Class.forName('io.github.joke.percolate.spi.VarNames')

        then:
        thrown(ClassNotFoundException)
        0 * _
    }

    def 'LoopContainerCodegen is not part of the SPI'() {
        when:
        Class.forName('io.github.joke.percolate.spi.LoopContainerCodegen')

        then:
        thrown(ClassNotFoundException)
        0 * _
    }

    def 'the removed type #type is not part of the SPI'() {
        when:
        Class.forName("io.github.joke.percolate.spi.$type")

        then:
        thrown(ClassNotFoundException)
        0 * _

        where:
        type << [
                'OperationCodegen', 'BodyCodegen', 'ScopeCodegen', 'EntryCodegen', 'BranchCodegen', 'IncomingValues',
                'BodyRenderContext', 'BranchRenderContext', 'EntryRenderContext', 'Branch', 'ScopeBody', 'SingleValue',
        ]
    }

    def 'Codegen.render takes only a CodeContext'() {
        when:
        def renders = Codegen.declaredMethods.findAll { it.name == 'render' }

        then:
        0 * _

        expect:
        renders.size() == 1
        renders[0].parameterTypes.toList() == [CodeContext]
    }

    def 'a rule carries a label'() {
        when:
        def labelType = Rule.getMethod('getLabel').returnType

        then:
        0 * _

        expect:
        labelType == String
    }
}
