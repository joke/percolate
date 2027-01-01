package io.github.joke.percolate.processor

import io.github.joke.percolate.spi.ExtensionQuestions
import io.github.joke.percolate.spi.type.MemberQuestions
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.type.TypeQuestions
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

    def 'a helper can take only the questions that it needs: #questions.simpleName'() {
        expect:
        questions.isAssignableFrom(ResolveCtx)

        where:
        questions << [TypeQuestions, MemberQuestions, ExtensionQuestions]
    }

    def 'no question of the seam names a service of the compiler or a type of the engine'() {
        def signatures = ResolveCtx.methods.collectMany { [it.returnType, *it.parameterTypes] }*.name

        expect:
        signatures.every { !it.startsWith('javax.lang.model.util.') && !it.contains('.processor.') }
        ResolveCtx.methods*.name.intersect(['types', 'elements', 'typeSpace', 'mapperType', 'currentMethod']).empty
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
