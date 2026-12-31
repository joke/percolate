package io.github.joke.percolate.processor

import io.github.joke.percolate.spi.ResolveCtx
import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class ResolveCtxSurfaceSpec extends Specification {

    def 'ResolveCtx itself declares only the callable methods and the options'() {
        when:
        def methodNames = ResolveCtx.declaredMethods*.name as Set

        then:
        0 * _

        expect:
        methodNames == ['callableMethods', 'option'] as Set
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
