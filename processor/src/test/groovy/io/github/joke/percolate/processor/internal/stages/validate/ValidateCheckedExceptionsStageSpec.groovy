package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.Expr
import io.github.joke.percolate.processor.internal.graph.MethodPlan
import io.github.joke.percolate.processor.internal.graph.PlanBuilder
import io.github.joke.percolate.processor.test.Graphs
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.method.MethodCandidate
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.spi.conversion.Rule
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import java.util.stream.Stream

import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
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
        TypeUse throwable = TypeUse.nonNull(Mock(TypeMirror))

        when:
        def unchecked = stage.isUnchecked(thrown, ctx)

        then:
        (1..2) * ctx.typeNamed { it.startsWith('java.lang.') } >> Optional.of(throwable)
        (1..2) * ctx.isAssignableType({ it.type.is(thrown) }, throwable) >>> [runtime, error]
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
        1 * ctx.isAssignableType({ it.type.is(thrown) }) { it.type.is(declared) } >> takes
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

    def 'only the plans that reach their target are checked'() {
        MapperContext context = Mock()
        def reached = Graphs.node()
        Graphs.land(reached, Graphs.rule('r'))
        reached.settle(reached.rules[0])
        def checked = new MethodPlan(Mock(ResolvedMethod), Graphs.binding(), Graphs.inputs(), reached)
        def unreached = new MethodPlan(Mock(ResolvedMethod), Graphs.binding(), Graphs.inputs(), Graphs.node())
        ValidateCheckedExceptionsStage subject = Spy(constructorArgs: [planBuilder])

        when:
        subject.run(context)

        then:
        1 * context.resolveCtx >> ctx
        1 * context.mapperError >> false
        1 * context.plans >> [unreached, checked]
        1 * subject.check(context, checked, ctx) >> { }
        1 * subject._
        0 * _
    }

    def 'each problem of a plan is reported one time at its method'() {
        MapperContext context = Mock()
        ResolvedMethod caller = Mock()
        ExecutableElement element = Mock()
        Name name = Mock()
        MethodPlan plan = new MethodPlan(caller, Graphs.binding(), Graphs.inputs(), Graphs.node())
        Expr root = new Expr(Graphs.type('T'), 'r', Optional.empty())
        ValidateCheckedExceptionsStage subject = Spy(constructorArgs: [planBuilder])

        when:
        subject.check(context, plan, ctx)

        then:
        1 * planBuilder.build(plan) >> root
        1 * subject.problems(root, caller, false, ctx) >> Stream.of('a', 'a')
        (1.._) * caller.method >> element
        1 * caller.parameterTypes >> []
        1 * element.simpleName >> name
        1 * name.toString() >> 'map'
        1 * context.report(element) { it.message == 'map(): a' }
        1 * subject._
        0 * _
    }

    def 'a value that no step makes has no problem'() {
        ResolvedMethod caller = Mock()

        expect:
        stage.problems(new Expr(Graphs.type('T'), 'p', Optional.empty()), caller, false, ctx).toList() == []
    }

    def 'the calls of a step, of its operands and of its lambda are checked, later values as deferred: #deferred'() {
        ResolvedMethod caller = Mock()
        MethodCandidate call = Mock()
        def type = Graphs.type('T')
        def now = new Expr(type, 'now', Optional.empty())
        def later = new Expr(type, 'later', Optional.empty())
        def mapped = new Expr(type, 'mapped', Optional.empty())
        def rule = Rule.of(Rule.Kind.CONVERT, 'r', 1, Graphs.CODE, Premise.from(type), Premise.from('later', type).deferred(),
                Premise.present(type, type), Premise.otherwise(type, 'why'))
                .calling(call)
        def direct = new Expr(type, 'direct', Optional.empty())
        def step = new Expr.Step(
                rule, [now, later], [new Expr.Body(Optional.of(now), mapped), new Expr.Body(Optional.empty(), direct)])
        ValidateCheckedExceptionsStage subject = Spy(constructorArgs: [planBuilder])

        when:
        def problems = subject.stepProblems(step, caller, deferred, ctx).toList()

        then:
        1 * subject.problem(call, caller, deferred, ctx) >> Optional.of('call')
        1 * subject.problems(now, caller, deferred, ctx) >> Stream.of('now')
        1 * subject.problems(later, caller, true, ctx) >> Stream.of('later')
        1 * subject.problems(mapped, caller, true, ctx) >> Stream.of('mapped')
        1 * subject.problems(direct, caller, deferred, ctx) >> Stream.of('direct')
        1 * subject.isLambda { it.kind == Premise.Kind.PRESENT } >> true
        1 * subject.isLambda { it.kind == Premise.Kind.OTHERWISE } >> false
        1 * subject._
        0 * _

        expect:
        problems == ['call', 'now', 'later', 'mapped', 'direct']

        where:
        deferred << [false, true]
    }

    def 'a checked exception is a problem in a lambda or if the caller does not declare it: #expected'() {
        ResolvedMethod caller = Mock()
        ResolvedMethod callee = Mock()
        MethodCandidate call = Mock()
        TypeMirror thrown = Mock()
        ValidateCheckedExceptionsStage subject = Spy(constructorArgs: [planBuilder])

        when:
        def problem = subject.problem(call, caller, deferred, ctx)

        then:
        1 * call.method >> callee
        1 * callee.thrownTypes >> [thrown]
        1 * subject.isUnchecked(thrown, ctx) >> unchecked
        asked * subject.isDeclared(thrown, caller, ctx) >> declared
        messages * subject.message(call, caller, thrown, deferred) >> 'why'
        1 * subject._
        0 * _

        expect:
        problem == Optional.ofNullable(expected)

        where:
        unchecked | deferred | asked | declared | messages | expected
        true      | true     | 0     | false    | 0        | null
        false     | true     | 0     | true     | 1        | 'why'
        false     | false    | 1     | true     | 0        | null
        false     | false    | 1     | false    | 1        | 'why'
    }
}
