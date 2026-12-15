package io.github.joke.percolate.spi

import spock.lang.Specification
import spock.lang.Tag

/**
 * Pins the trimmed codegen surface (readable-graph-dumps): {@code OperationSpec} carries a typed {@code label},
 * {@code OperationCodegen.render} takes only {@code IncomingValues}, and the dead {@code VarNames} /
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

    def 'OperationCodegen.render takes only IncomingValues'() {
        when:
        def renders = OperationCodegen.declaredMethods.findAll { it.name == 'render' }

        then:
        0 * _

        expect:
        renders.size() == 1
        renders[0].parameterTypes.toList() == [IncomingValues]
    }

    def 'OperationSpec carries a label'() {
        when:
        def labelType = OperationSpec.getMethod('getLabel').returnType

        then:
        0 * _

        expect:
        labelType == String
    }
}
