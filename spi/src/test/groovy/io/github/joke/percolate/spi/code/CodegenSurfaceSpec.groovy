package io.github.joke.percolate.spi.code

import io.github.joke.percolate.spi.conversion.Rule
import spock.lang.Specification
import spock.lang.Tag

/**
 * Pins the trimmed codegen surface: {@code Rule} carries a typed {@code label}, {@code Codegen.render} takes only a
 * {@code CodeContext}, and no package of the SPI has a retired type.
 */
@Tag('unit')
class CodegenSurfaceSpec extends Specification {

    static final List<String> PACKAGES = [
            '', 'accessor/', 'code/', 'construction/', 'container/', 'conversion/', 'directive/', 'method/', 'type/',
    ]

    def 'the removed type #type is in no package of the SPI'() {
        expect:
        PACKAGES.findAll { Codegen.getResource("/io/github/joke/percolate/spi/$it${type}.class") } == []

        where:
        type << [
                'SwitchStyle', 'OperationCodegen', 'BodyCodegen', 'ScopeCodegen', 'EntryCodegen', 'BranchCodegen',
                'IncomingValues', 'ExpansionStrategy', 'NonNullContent', 'ExpansionStep', 'Slot', 'Frontier',
                'EdgeCodegen', 'GroupCodegen', 'VarNames', 'Intent', 'ElementScope', 'Bridge', 'GroupTarget',
                'PathSegmentResolver', 'BridgeStep', 'GroupBuild', 'ResolvedSegment', 'ScopeTransition', 'SourceStep',
                'ElementSeed', 'LoopContainerCodegen', 'BodyRenderContext', 'BranchRenderContext',
                'EntryRenderContext', 'Branch', 'ScopeBody', 'SingleValue',
        ]
    }

    // without this, a wrong path in the feature above finds nothing and passes
    def 'the search for a removed type finds the present type #type'() {
        expect:
        PACKAGES.findAll { Codegen.getResource("/io/github/joke/percolate/spi/$it${type}.class") } == [location]

        where:
        type          | location
        'Extension'   | ''
        'Read'        | 'accessor/'
        'Codegen'     | 'code/'
        'Shape'       | 'construction/'
        'Container'   | 'container/'
        'Rule'        | 'conversion/'
        'Reversal'    | 'directive/'
        'Receiver'    | 'method/'
        'TypeUse'     | 'type/'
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
