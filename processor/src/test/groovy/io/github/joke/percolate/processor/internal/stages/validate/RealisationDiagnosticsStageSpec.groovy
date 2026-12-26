package io.github.joke.percolate.processor.internal.stages.validate

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.internal.graph.PlanWalk
import io.github.joke.percolate.processor.internal.graph.Spot
import io.github.joke.percolate.processor.model.Bind
import io.github.joke.percolate.processor.model.Fill
import io.github.joke.percolate.processor.model.MethodDirectives
import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.Goal
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Refusal
import io.github.joke.percolate.spi.ResolvedMethod
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.CallableMethods
import io.github.joke.percolate.spi.MethodCandidate
import io.github.joke.percolate.spi.ThisReceiver
import java.util.stream.Stream
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.type.TypeMirror
import static io.github.joke.percolate.processor.test.Graphs.binding
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.FakeElements.param
import static io.github.joke.percolate.processor.test.FakeElements.resolved
import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.land
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.plan
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type
import static io.github.joke.percolate.processor.test.Graphs.nullable
import static io.github.joke.percolate.processor.test.Graphs.key

import static javax.lang.model.element.Modifier.PRIVATE

import static javax.lang.model.element.Modifier.STATIC

/**
 * The text of a method without a plan.
 */
@Tag('unit')
class RealisationDiagnosticsStageSpec extends Specification {

    MapperContext context = Mock()
    @Subject
    RealisationDiagnosticsStage stage = new RealisationDiagnosticsStage(new UnreachedGoals(new PlanWalk()))

    def mapping = method('map', type('T').type, param('a', type('A').type))

    static Refusal refusal(final String text, final boolean fallback = false) {
        Refusal.of(Subjects.none(), text).asFallback(fallback)
    }

    def 'a mapper with an error of its own, or with plans, reports nothing'() {
        def reached = node(source: type('A'))
        reached.settle(land(reached, rule('leaf')))

        when:
        stage.run(context)
        stage.run(context)

        then:
        2 * context.mapperError >>> [true, false]
        1 * context.plans >> [plan(mapping, reached)]
        0 * _
    }

    def 'a root without a source names the parameters'() {
        def subject = plan(mapping, node(), [inputs: inputs(input('a', type('A')), input('b', type('B')))])

        when:
        stage.report(context, subject)

        then:
        1 * context.report(mapping) {
            verifyAll(it) {
                message == ('the source of the return value of map(A) is not declared. Name one of its parameters'
                        + ' (a, b), for example with @Map(source = "a")')
                position != null
                position != Subjects.none()
            }
        }
        0 * _
    }

    def 'a method without parameters says so'() {
        expect:
        stage.noSource(plan(mapping, node())) == 'the return value of map(A) has no source, because the method has no parameter'
    }

    def 'a declared, structural or sourced root has a source'() {
        expect:
        stage.undeclaredSource(plan(mapping, node(source: type('A')))).empty
        stage.undeclaredSource(plan(mapping, node(), [binding: binding(bound: true)])).empty
        stage.undeclaredSource(plan(mapping, node(), [binding: binding(members: [x: binding()])])).empty
        stage.undeclaredSource(plan(mapping, node(), [binding: binding()
                .withBranches([DirectiveInput.structured('b', [:], Subjects.none())])])).empty
    }

    def 'without any reason the text names the missing conversion and its solution'() {
        def root = node(source: type('A'))
        def missing = node(number: 1, source: type('B'), target: type('C'))
        land(root, rule('a', 1, Premise.member('x', type('C'))), [missing])

        when:
        stage.report(context, plan(mapping, root))

        then:
        1 * context.methodDirectives >> null
        1 * context.unusableMethods >> []
        1 * context.report(mapping) {
            it.message == "map(A): no conversion from B to C for the target 'x'. Add a method such as 'C convert(B source)'"
        }
        0 * _
    }

    def 'the reasons of the nearest goal with one win over fallbacks'() {
        def root = node(source: type('A'))
        def missing = node(number: 1)
        land(root, rule('a', 1, Premise.member('x', type('C'))), [missing])
        root.refusals.add(refusal('far fallback', true))
        missing.refusals.addAll([refusal('real'), refusal('real'), refusal('other')])

        when:
        stage.report(context, plan(mapping, root))

        then:
        2 * context.methodDirectives >> null
        1 * context.report(mapping) { it.message == 'map(A): real' }
        1 * context.report(mapping) { it.message == 'map(A): other' }
        0 * _
    }

    def 'the own reason of a target is no cause if one of its declared parts is missing: #built'() {
        def root = node(source: type('A'), binding: binding(members: built ? [x: binding()] : [:]))
        def part = node(number: 1)
        land(root, rule('a', 1, Premise.member('x', type('C'))), [part])
        root.refusals.add(refusal('root'))

        when:
        stage.report(context, plan(mapping, root))

        then:
        _ * context.methodDirectives >> null
        _ * context.unusableMethods >> []
        1 * context.report(mapping) { it.message.startsWith(text) }
        0 * _

        where:
        built | text
        true  | 'map(A): no conversion to Target for the target'
        false | 'map(A): root'
    }

    def 'a target that is built from parts gives its own reason if it is what misses'() {
        def root = node(source: type('A'), binding: binding(members: [x: binding()]))
        root.refusals.add(refusal('root'))

        when:
        stage.report(context, plan(mapping, root))

        then:
        1 * context.methodDirectives >> null
        1 * context.report(mapping) { it.message == 'map(A): root' }
        0 * _
    }

    def 'a fallback counts only at the place of the closest miss'() {
        def root = node(source: type('A'))
        def missing = node(number: 1)
        land(root, rule('a', 1, Premise.member('x', type('C'))), [missing])
        root.refusals.add(refusal('at the root', true))
        missing.refusals.add(refusal('at the miss in map(A)', true))

        when:
        stage.report(context, plan(mapping, root))

        then:
        1 * context.methodDirectives >> null
        1 * context.report(mapping) { it.message == 'at the miss in map(A)' }
        0 * _
    }

    def 'a refusal that is silent at its place is no reason'() {
        def root = node(source: type('A'))
        root.refusals.add(Refusal.at { Optional.empty() })

        expect:
        stage.texts(root, Spot.root('m')) { true } == [:]
        stage.nearest([Map.entry(root, Spot.root('m'))].stream()) { true }.empty
    }

    def 'the text names the declared source of the target: #path'() {
        def declared = binding(members: [x: binding(path: ['a', 'b']), y: binding(members: [(Goal.ARGUMENT): binding(path: ['c'])]), z: binding()])

        expect:
        stage.sourceOf(declared, new Spot('m', 0, path, path, true)) == text

        where:
        path          | text
        ['x']         | " (source 'a.b')"
        ['y']         | " (source 'c')"
        ['z']         | ''
        ['no']        | ''
        ['x', 'deep'] | ''
    }

    def 'an element of a target has no declared source'() {
        def declared = binding(members: [x: binding(path: ['a'])])

        expect:
        stage.sourceOf(declared, new Spot('m', 1, ['x'], ['x'], true)) == ''
    }

    def 'the place of a spot is the declaration of its target in the same method'() {
        io.github.joke.percolate.spi.Subject wanted = Mock()
        io.github.joke.percolate.spi.Subject other = Mock()
        def another = method('other', type('T').type, param('a', type('A').type))
        def directives = [
                new MethodDirectives(new ResolvedMethod(another, type('T').type, [], []), [new Bind(['x'], [], other)], [:], [], []),
                new MethodDirectives(
                        new ResolvedMethod(mapping, type('T').type, [], []),
                        [new Bind(['y'], [], other), new Bind(['x'], [], wanted)], [:], [], [])]

        when:
        def found = stage.placeOf(context, plan(mapping, node()), new Spot('m', 0, ['x'], ['x'], true))

        then:
        1 * context.methodDirectives >> directives
        0 * _

        expect:
        found.is(wanted)
    }

    def 'the place of a spot without a declaration is the mapping of equal names that fills its parent'() {
        io.github.joke.percolate.spi.Subject wanted = Mock()
        def directives = [new MethodDirectives(
                new ResolvedMethod(mapping, type('T').type, [], []), [], [:], [], [], [:], [], [new Fill([], ['person'], wanted)])]

        when:
        def found = stage.placeOf(context, plan(mapping, node()), new Spot('m', 0, ['x'], ['x'], true))

        then:
        1 * context.methodDirectives >> directives
        0 * _

        expect:
        found.is(wanted)
    }

    def 'a method that the generated class cannot call is named if it converts the source to the target: #modifiers'() {
        ResolvedMethod unusable = Mock()
        ExecutableElement element = Mock()

        when:
        def reason = stage.whyUnusable(unusable)

        then:
        1 * unusable.method >> element
        1 * element.modifiers >> modifiers
        0 * _

        expect:
        reason == expected

        where:
        modifiers            | expected
        [PRIVATE] as Set     | 'is private'
        [STATIC] as Set      | 'is static'
        [] as Set            | 'is not visible to the generated class'
    }

    def 'a missing conversion names the first unusable method that would give it: #found'() {
        MapperContext context = Mock()
        ResolveCtx resolveCtx = Mock()
        ResolvedMethod other = Mock()
        ResolvedMethod hidden = Mock()
        ExecutableElement element = Mock()
        Name name = Mock()
        def source = type('A')
        def miss = new UnreachedGoals.Miss(node(source: source), new Spot('map', 0, [], [], false))
        RealisationDiagnosticsStage subject = Spy(constructorArgs: [new UnreachedGoals(new PlanWalk())])

        when:
        def text = subject.unusable(context, miss)

        then:
        1 * context.unusableMethods >> [other, hidden]
        (1.._) * context.resolveCtx >> resolveCtx
        1 * subject.converts(other, source, miss.goal.goal.target, resolveCtx) >> false
        1 * subject.converts(hidden, source, miss.goal.goal.target, resolveCtx) >> found
        asked * subject.whyUnusable(hidden) >> 'is private'
        asked * hidden.method >> element
        asked * hidden.parameterTypes >> []
        asked * element.simpleName >> name
        asked * name.toString() >> 'conv'
        1 * subject._
        0 * _

        expect:
        text == expected

        where:
        found | asked | expected
        true  | 1     | ". The method 'conv()' is private, so percolate does not call it"
        false | 0     | ''
    }

    def 'a method converts if it takes the source and gives the target: #takes, #gives'() {
        ResolveCtx resolveCtx = Mock()
        ResolvedMethod candidate = Mock()
        def source = type('A')
        def target = type('B')
        TypeMirror parameter = Mock()
        TypeMirror returned = Mock()

        when:
        def result = stage.converts(candidate, source, target, resolveCtx)

        then:
        1 * candidate.parameterTypes >> [parameter]
        1 * resolveCtx.isAssignable(source.type, parameter) >> takes
        (0..1) * candidate.returnType >> returned
        (0..1) * resolveCtx.isAssignable(returned, target.type) >> gives
        0 * _

        expect:
        result == (takes && gives)

        where:
        takes | gives
        true  | true
        true  | false
        false | true
    }

    def 'the text of a named method names the source, the target and each method of the name'() {
        RealisationDiagnosticsStage spied = Spy(constructorArgs: [new UnreachedGoals(new PlanWalk())])
        def miss = new UnreachedGoals.Miss(node(source: source), new Spot('map', 0, [], [], false))
        def subject = plan(mapping, node())

        when:
        def text = spied.misfit(context, subject, miss, 'conv')

        then:
        1 * spied.what(miss.spot) >> 'the return value'
        1 * spied.sourceOf(subject.binding, miss.spot) >> " (source 'a')"
        1 * spied.methods(context, 'conv') >> "'conv(B)' returns C"
        1 * spied._
        0 * _

        expect:
        text == "no conversion${from} to Target for the return value (source 'a') with using = \"conv\": " +
                "'conv(B)' returns C"

        where:
        source    | from
        type('A') | ' from A'
        null      | ''
    }

    def 'only the plans without a result are reported'() {
        def reached = node(source: type('A'))
        reached.settle(land(reached, rule('leaf')))
        def open = plan(mapping, node(source: type('A')))
        RealisationDiagnosticsStage spied = Spy(constructorArgs: [new UnreachedGoals(new PlanWalk())])

        when:
        spied.run(context)

        then:
        1 * context.mapperError >> false
        1 * context.plans >> [plan(mapping, reached), open]
        1 * spied.report(context, open) >> {}
        1 * spied._
        0 * _
    }

    def 'a target is below a spot of its own path or of a part above it: #path, #elements'() {
        expect:
        stage.isAbove(new Spot('m', elements, path, path, true), ['a', 'b']) == expected

        where:
        path            | elements | expected
        []              | 0        | true
        ['a']           | 0        | true
        ['a', 'b']      | 0        | true
        ['b']           | 0        | false
        ['a', 'c']      | 0        | false
        ['a', 'b', 'c'] | 0        | false
        ['a']           | 1        | false
    }

    def 'two spots are one place if the path and the depth of elements are equal: #path, #elements'() {
        def spot = new Spot('m', 0, ['a'], ['a'], true)

        expect:
        stage.isAt(spot, new Spot('m', elements, path, path, false)) == expected

        where:
        path  | elements | expected
        ['a'] | 0        | true
        ['b'] | 0        | false
        ['a'] | 1        | false
    }

    def 'a spot is described by its target: #target, #elements'() {
        expect:
        stage.what(new Spot('m', elements, target, target, true)) == expected

        where:
        target     | elements | expected
        []         | 0        | 'the return value'
        ['a', 'b'] | 0        | "the target 'a.b'"
        []         | 1        | 'an element of the return value'
        ['a']      | 2        | "an element of an element of the target 'a'"
    }

    def 'the named method of a binding above the miss is named: #above'() {
        def spot = new Spot('map', 0, [], [], true)
        def miss = new Spot('map', elements, ['v'], elements == 0 ? ['v'] : [], true)
        def plain = node(source: type('A'))
        def bound = node(number: 1, binding: binding().withUsing(Optional.of('conv')))
        def position = new Spot('map', 0, ['v'], ['v'], true)
        UnreachedGoals unreached = Mock()
        RealisationDiagnosticsStage spied = Spy(constructorArgs: [unreached])

        when:
        def text = spied.named(context, plain, spot, miss)

        then:
        1 * unreached.below(plain, spot) >> [(plain): spot, (bound): position]
        1 * spied.isAbove(spot, ['v']) >> true
        1 * spied.isAbove(position, ['v']) >> above
        asked * spied.methods(context, 'conv') >> 'the methods'
        1 * spied._
        0 * _

        expect:
        text == expected

        where:
        elements | above | asked | expected
        0        | true  | 1     | ". @Map names 'conv' with using: the methods"
        1        | true  | 1     | ". @Map names 'conv' with using: the methods"
        0        | false | 0     | ''
    }

    def 'each method of a name is listed with its result, in the order of the texts'() {
        ResolveCtx resolveCtx = Mock()
        CallableMethods callables = Mock()
        def first = resolved(method('conv', type('R').type, param('a', type('B').type)))
        def second = resolved(method('conv', type('S').type, param('a', type('A').type)))
        RealisationDiagnosticsStage spied = Spy(constructorArgs: [new UnreachedGoals(new PlanWalk())])

        when:
        def text = spied.methods(context, 'conv')

        then:
        1 * context.resolveCtx >> resolveCtx
        1 * context.callableMethods >> callables
        1 * callables.named('conv') >> Stream.of(
                new MethodCandidate(first, ThisReceiver.INSTANCE), new MethodCandidate(second, ThisReceiver.INSTANCE))
        1 * resolveCtx.typeUse(first.returnType, first.method) >> type('R')
        1 * resolveCtx.typeUse(second.returnType, second.method) >> type('S')
        1 * spied.typeParameters(first) >> ''
        1 * spied.typeParameters(second) >> ' and more'
        1 * spied._
        0 * _

        expect:
        text == "'conv(A)' returns S and more and 'conv(B)' returns R"
    }

    def 'the place of a refusal is its own one, or else the one of the miss'() {
        io.github.joke.percolate.spi.Subject own = Mock()
        io.github.joke.percolate.spi.Subject missed = Mock()
        def subject = plan(mapping, node())
        def miss = new UnreachedGoals.Miss(subject.root, new Spot('map', 0, [], [], true))
        RealisationDiagnosticsStage spied = Spy(constructorArgs: [new UnreachedGoals(new PlanWalk())])

        when:
        def first = spied.subjectOf(context, subject, miss, Refusal.of(own, 'a'))
        def second = spied.subjectOf(context, subject, miss, refusal('b'))

        then:
        1 * spied.placeOf(context, subject, miss.spot) >> missed
        2 * spied._
        0 * _

        expect:
        first.is(own)
        second.is(missed)
    }

    def 'a spot below one mapping of equal names has its place: #name'() {
        io.github.joke.percolate.spi.Subject wanted = Mock()
        def declarations = [new MethodDirectives(plan(mapping, node()).method, [], [:], [], [], [:], [],
                targets.collect { new Fill(it, ['p'], wanted) })]

        when:
        def found = stage.filled(declarations, path)

        then:
        0 * _

        expect:
        found.present == present

        where:
        name                 | targets     | path       | present
        'the return value'   | [[]]        | ['x']      | true
        'a nested target'    | [[], ['x']] | ['x', 'y'] | true
        'another target'     | [['z']]     | ['x']      | false
        'two of them'        | [[], []]    | ['x']      | false
        'the spot of a root' | [[]]        | []         | false
    }

    def 'a spot without a declaration has the place of its method'() {
        when:
        def found = stage.placeOf(context, plan(mapping, node()), new Spot('m', 0, ['x'], ['x'], true))

        then:
        1 * context.methodDirectives >> []
        0 * _

        expect:
        found != null
        found != Subjects.none()
    }

    def 'a miss of a named method without a reason says what the method gives'() {
        def missing = node(source: type('A'), binding: binding().withUsing(Optional.of('conv')))
        def subject = plan(mapping, missing)
        def miss = new UnreachedGoals.Miss(missing, Spot.root('map(A)'))
        RealisationDiagnosticsStage spied = Spy(constructorArgs: [new UnreachedGoals(new PlanWalk())])
        io.github.joke.percolate.spi.Subject place = Mock()

        when:
        spied.explain(context, subject, new UnreachedGoals.Miss(missing, Spot.root('map(A)')), miss)

        then:
        1 * spied.reasons(missing, Spot.root('map(A)'), miss) >> [:]
        1 * spied.named(context, missing, Spot.root('map(A)'), miss.spot) >> ''
        1 * spied.misfit(context, subject, miss, 'conv') >> 'it does not fit'
        1 * spied.placeOf(context, subject, miss.spot) >> place
        1 * spied.report(context, subject, place, 'it does not fit') >> {}
        1 * spied._
        0 * _
    }

    def 'a text that says what using does is complete'() {
        expect:
        stage.naming(text, ' named') == expected

        where:
        text                  | expected
        'other'               | 'other named'
        'using = "f" is this' | 'using = "f" is this'
    }
    def 'a null result of a named method is a problem only where no null can stand: #name, #source, #target'() {
        def goal = key(source: source, target: target).toBuilder().returnedBy(Optional.ofNullable(name)).build()

        expect:
        stage.isNullResult(goal) == expected

        where:
        name   | source        | target        | expected
        'conv' | nullable('R') | type('T')     | true
        null   | nullable('R') | type('T')     | false
        'conv' | type('R')     | type('T')     | false
        'conv' | null          | type('T')     | false
        'conv' | nullable('R') | nullable('T') | false
    }

    def 'the text of a null result names the method and the target'() {
        def goal = key().toBuilder().returnedBy(Optional.of('conv')).build()

        expect:
        stage.nullResultText(goal, new Spot('map', 0, ['v'], ['v'], false)) ==
                'using = "conv": the method can return null, and the target \'v\' does not accept null here. Name a ' +
                'method whose result is not @Nullable, or let the target accept null'
    }

    def 'the first goal with a null result of a named method is reported'() {
        def spot = new Spot('map', 0, ['v'], ['v'], false)
        def plain = node(source: type('A'))
        def rest = node(number: 1, source: nullable('R'))
        UnreachedGoals unreached = Mock()
        RealisationDiagnosticsStage spied = Spy(constructorArgs: [unreached])

        when:
        def found = spied.nullResult(plain, spot)

        then:
        1 * unreached.below(plain, spot) >> [(plain): spot, (rest): spot]
        1 * spied.isNullResult(plain.goal) >> false
        1 * spied.isNullResult(rest.goal) >> true
        1 * spied.nullResultText(rest.goal, spot) >> 'why'
        1 * spied._
        0 * _

        expect:
        found == Optional.of(Map.entry('why', spot))
    }

    def 'a null result is reported instead of the reasons of the goals'() {
        def subject = plan(mapping, node())
        def spot = new Spot('map', 0, ['v'], ['v'], false)
        UnreachedGoals unreached = Mock()
        RealisationDiagnosticsStage spied = Spy(constructorArgs: [unreached])
        io.github.joke.percolate.spi.Subject place = Mock()

        when:
        spied.explain(context, subject)

        then:
        1 * spied.nullResult(subject.root, Spot.root(subject.signature())) >> Optional.of(Map.entry('why', spot))
        1 * spied.placeOf(context, subject, spot) >> place
        1 * spied.report(context, subject, place, 'why') >> {}
        1 * spied._
        0 * _
    }

    def 'without a null result, the goals say why the method has no plan'() {
        def subject = plan(mapping, node())
        def miss = new UnreachedGoals.Miss(subject.root, new Spot('map', 0, [], [], false))
        def top = new UnreachedGoals.Miss(subject.root, Spot.root('map(A)'))
        UnreachedGoals unreached = Mock()
        RealisationDiagnosticsStage spied = Spy(constructorArgs: [unreached])

        when:
        spied.explain(context, subject)

        then:
        1 * spied.nullResult(subject.root, Spot.root(subject.signature())) >> Optional.empty()
        1 * unreached.starts(subject.root, Spot.root(subject.signature())) >> [top]
        1 * unreached.closest(top.goal, top.spot) >> miss
        1 * spied.explain(context, subject, top, miss) >> {}
        1 * spied._
        0 * _
    }

    def 'a method with type parameters says that percolate does not fill them in: #parameters'() {
        ResolvedMethod candidate = Mock()
        ExecutableElement element = Mock()

        when:
        def text = stage.typeParameters(candidate)

        then:
        1 * candidate.method >> element
        1 * element.typeParameters >> parameters
        0 * _

        expect:
        text == expected

        where:
        parameters                                        | expected
        []                                                | ''
        [Stub(javax.lang.model.element.TypeParameterElement)] | ' and has type parameters, which percolate does not fill in'
    }

    def 'a return value is declared by a binding, by its parts and by branches'() {
        expect:
        stage.isDeclared(binding) == expected

        where:
        binding                                                    | expected
        binding()                                           | false
        binding(path: ['a'], bound: true)                   | true
        binding(members: [a: binding()])             | true
        binding().withBranches([DirectiveInput.structured('b', [:], Subjects.none())]) | true
    }
}
