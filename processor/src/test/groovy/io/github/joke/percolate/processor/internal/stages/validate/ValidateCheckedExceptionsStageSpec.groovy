package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.PlanBuilder
import io.github.joke.percolate.spi.MethodCandidate
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.ResolvedMethod
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/**
 * A call of a method with a checked exception is refused where the generated code does not compile.
 */
@Tag('unit')
class ValidateCheckedExceptionsStageSpec extends Specification {

    PlanBuilder planBuilder = Mock()
    ResolveCtx ctx = Mock()

    @Subject
    ValidateCheckedExceptionsStage stage = new ValidateCheckedExceptionsStage(planBuilder)

    def 'nothing is checked for a mapper with an error of its own or without resolved names: #broken'() {
        MapperContext context = Mock()

        when:
        stage.run(context)

        then:
        1 * context.resolveCtx >> resolveCtx
        1 * context.mapperError >> broken
        0 * _

        where:
        broken | resolveCtx
        true   | null
        false  | null
    }

    def 'an unchecked exception is one of RuntimeException or Error: #runtime, #error'() {
        TypeMirror thrown = Mock()
        TypeMirror throwable = Mock()
        TypeElement element = Mock()

        when:
        def unchecked = stage.isUnchecked(thrown, ctx)

        then:
        (1..2) * ctx.typeElementNamed { it.startsWith('java.lang.') } >> element
        (1..2) * element.asType() >> throwable
        (1..2) * ctx.isAssignable(thrown, throwable) >>> [runtime, error]
        0 * _

        expect:
        unchecked == runtime || error

        where:
        runtime | error
        true    | false
        false   | false
    }

    def 'an exception is declared if a declared type takes it: #takes'() {
        TypeMirror thrown = Mock()
        TypeMirror declared = Mock()
        ResolvedMethod caller = Mock()

        when:
        def result = stage.isDeclared(thrown, caller, ctx)

        then:
        1 * caller.thrownTypes >> [declared]
        1 * ctx.isAssignable(thrown, declared) >> takes
        0 * _

        expect:
        result == takes

        where:
        takes << [true, false]
    }

    def 'the message says why the call does not compile: deferred #deferred'() {
        MethodCandidate call = Mock()
        ResolvedMethod callee = Mock()
        ResolvedMethod caller = Mock()
        ExecutableElement calleeElement = Mock()
        ExecutableElement callerElement = Mock()
        Name calleeName = Mock()
        Name callerName = Mock()
        TypeMirror thrown = Mock()

        when:
        def message = stage.message(call, caller, thrown, deferred)

        then:
        _ * call.method >> callee
        _ * callee.method >> calleeElement
        _ * callee.parameterTypes >> []
        _ * calleeElement.simpleName >> calleeName
        _ * caller.method >> callerElement
        _ * caller.parameterTypes >> []
        _ * callerElement.simpleName >> callerName
        _ * calleeName.toString() >> 'conv'
        _ * callerName.toString() >> 'map'
        _ * thrown.toString() >> 'IOException'
        0 * _

        expect:
        message == expected

        where:
        deferred | expected
        true     | "'conv()' declares the checked exception IOException, and the generated code calls it in a lambda, which cannot throw it. Catch the exception inside of the method"
        false    | "'conv()' declares the checked exception IOException, which map() does not declare. Catch the exception inside of the method, or declare it on map"
    }
}
