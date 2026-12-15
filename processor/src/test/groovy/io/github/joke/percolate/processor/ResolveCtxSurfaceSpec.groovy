package io.github.joke.percolate.processor

import io.github.joke.percolate.spi.ResolveCtx
import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class ResolveCtxSurfaceSpec extends Specification {

    def 'ResolveCtx exposes only types, elements, callableMethods'() {
        when:
        def methodNames = ResolveCtx.methods*.name as Set

        then:
        0 * _

        expect:
        methodNames.containsAll(['types', 'elements', 'callableMethods'])
        !methodNames.contains('mapperType')
        !methodNames.contains('currentMethod')
    }

    def 'ProcessorModule holds no ThreadLocal field'() {
        when:
        def threadLocalFields = ProcessorModule.declaredFields.findAll { ThreadLocal.isAssignableFrom(it.type) }

        then:
        0 * _

        expect:
        threadLocalFields.empty
    }
}
