package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.stages.Specificity
import io.github.joke.percolate.processor.internal.graph.GoalKey
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.Container
import io.github.joke.percolate.spi.ContainerView
import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.RuleStrategy
import io.github.joke.percolate.spi.Premise
import io.github.joke.percolate.spi.Presence
import io.github.joke.percolate.spi.Refusal
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Rule
import io.github.joke.percolate.spi.Sequence
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import javax.lang.model.util.Types
import java.util.function.Consumer
import java.util.function.Predicate

import static io.github.joke.percolate.processor.test.Graphs.CODE
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.key
import static io.github.joke.percolate.processor.test.Graphs.nullable
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The order of the cases. The facts about the types are answered by name: {@code List<…>} is a sequence,
 * {@code Optional<…>} a presence type, and Java accepts a value for its own type and for each type in
 * {@code supertypes}.
 */
@Tag('unit')
class StructureSpec extends Specification {

    def 'case 0: declared members build the target'() {
        def goal = key(source: type('A'), target: type('C'), binding: binding(members: [name: binding()]))
        def offers = [offer(Rule.Kind.USE), offer(Rule.Kind.CALL), offer(Rule.Kind.BUILD)]

        when:
        def selected = structure.select(goal, offers, refusals)

        then:
        _ * ctx.containerOf { it instanceof TypeUse } >> Optional.empty()
        _ * callRules.refusalOf(goal) { it instanceof Rule } >> Optional.empty()
        _ * callRules.isGenerated(null) >> false
        1 * resultCheck.refusalOf(goal, offers[1].rule) >> Optional.empty()
        0 * _

        expect:
        labels(selected) == ['BUILD']
    }

    def 'case 0 of a source that can be absent: #target gives #expected'() {
        def goal = key(source: nullable('A'), target: target, binding: binding(members: [name: binding()]))
        def offers = [offer(Rule.Kind.BUILD), offer(Rule.Kind.PRESENT), offer(Rule.Kind.WRAP)]

        when:
        def selected = declaredCase.declared(goal, offers)

        then:
        _ * ctx.containerOf { it instanceof TypeUse } >> { TypeUse use -> view(use) }
        _ * ctx.viewOf { it instanceof TypeUse } >> { TypeUse use -> view(use) }
        0 * _

        expect:
        labels(selected) == expected

        where:
        target               | expected
        type('C')            | ['BUILD']
        nullable('C')        | ['PRESENT']
        type('Optional', type('C')) | ['PRESENT']
    }

    def 'case 0 of an absent source wraps into a container that no present value fills'() {
        def goal = key(source: nullable('A'), target: type('Optional', type('C')), binding: binding(members: [name: binding()]))
        def offers = [offer(Rule.Kind.BUILD), offer(Rule.Kind.WRAP)]

        when:
        def selected = declaredCase.declared(goal, offers)

        then:
        _ * ctx.containerOf { it instanceof TypeUse } >> { TypeUse use -> view(use) }
        _ * ctx.viewOf { it instanceof TypeUse } >> { TypeUse use -> view(use) }
        0 * _

        expect:
        labels(selected) == ['WRAP']
    }

    def 'a method that the author named is selected before all cases'() {
        def goal = key(source: type('A'), binding: binding().withUsing(Optional.of('conv')))
        def offers = [offer(Rule.Kind.CALL), offer(Rule.Kind.USE)]

        when:
        def selected = structure.select(goal, offers, refusals)

        then:
        1 * namedCase.select(goal, offers, refusals) >> [offers[0]]
        0 * _

        expect:
        labels(selected) == ['CALL']
    }

    def 'case 0 inside of a container: #source to #target gives #expected'() {
        def goal = key(source: source, target: target, binding: binding(members: [name: binding()]))
        def offers = [offer(Rule.Kind.BUILD), offer(Rule.Kind.WRAP)]

        when:
        def selected = declaredCase.declared(goal, offers)

        then:
        _ * ctx.containerOf { it instanceof TypeUse } >> { TypeUse use -> view(use) }
        _ * ctx.viewOf { it instanceof TypeUse } >> { TypeUse use -> view(use) }
        0 * _

        expect:
        labels(selected) == expected

        where:
        source                  | target                  | expected
        type('A')               | type('List', type('C')) | ['WRAP']
        type('List', type('A')) | type('List', type('C')) | ['BUILD']
    }

    def 'of two neighbouring cases that both apply, the first one is taken: #cases'() {
        def goal = key(source: source, target: target)

        when:
        def selected = structure.select(goal, offers, refusals)

        then:
        _ * ctx.containerOf { it instanceof TypeUse } >> { TypeUse use -> view(use) }
        _ * ctx.viewOf { it instanceof TypeUse } >> { TypeUse use -> view(use) }
        _ * ctx.fits({ it instanceof TypeUse }) { it instanceof TypeUse } >> { TypeUse a, TypeUse b -> accepts(a, b) }
        _ * ctx.isAssignable({ it instanceof TypeUse }) { it instanceof TypeUse } >> { TypeUse a, TypeUse b ->
            accepts(a, b)
        }
        _ * ctx.isArray { it instanceof TypeMirror } >> false
        _ * ctx.isPrimitive { it instanceof TypeMirror } >> false
        _ * ctx.isType({ it instanceof TypeMirror }, 'java.lang.String') >> false
        _ * ctx.isSameType({ it instanceof TypeMirror }) { it instanceof TypeMirror } >> { TypeMirror a, TypeMirror b ->
            a.toString() == b.toString()
        }
        _ * ctx.types() >> types
        _ * types.isSubtype({ it instanceof TypeMirror }) { it instanceof TypeMirror } >> {
            TypeMirror a, TypeMirror b -> a.toString() == b.toString() || b.toString() in SUPERTYPES[a.toString()]
        }
        _ * callRules.refusalOf(goal) { it instanceof Rule } >> Optional.empty()
        _ * callRules.isGenerated(null) >> false
        _ * callRules.argument { it instanceof Rule } >> { Rule rule ->
            Optional.ofNullable(rule.premises[0]?.type)
        }
        _ * resultCheck.refusalOf(goal) { it instanceof Rule } >> Optional.empty()
        0 * _

        expect:
        labels(selected) == expected

        where:
        cases                          | source                  | target                      | offers                                                              | expected
        'the same type, not a method'  | type('A')               | type('A')                   | [offer(Rule.Kind.USE), exact('A', 'A')]                              | ['USE']
        'a method for the pair, not the present value' | nullable('A') | type('C')            | [exact(nullable('A'), type('C')), offer(Rule.Kind.PRESENT)]           | ['CALL']
        'absence, not the supertype'   | nullable('Dog')         | type('Animal')              | [offer(Rule.Kind.USE), offer(Rule.Kind.PRESENT)]                     | ['PRESENT']
        'a null that stays null'       | nullable('Dog')         | nullable('Animal')          | [offer(Rule.Kind.USE), offer(Rule.Kind.PRESENT)]                     | ['USE']
        'a supertype, not a method'    | type('Dog')             | type('Object')              | [offer(Rule.Kind.USE), method('Animal', 'Object')]                   | ['USE']
        'a method, not each element'   | type('List', type('A')) | type('List', type('Dog'))   | [method(type('List', type('A')), type('List', type('Dog'))), offer(Rule.Kind.EACH)] | ['CALL']
        'each element, not a wrapper'  | type('List', type('A')) | type('List', type('C'))     | [offer(Rule.Kind.EACH), offer(Rule.Kind.WRAP)]                       | ['EACH']
        'a wrapper, not a refusal'     | type('List', type('A')) | type('Optional', type('C')) | [offer(Rule.Kind.WRAP), offer(Rule.Kind.CONVERT)]                    | ['WRAP']
        'two plain values'             | type('A')               | type('C')                   | [offer(Rule.Kind.CONVERT), offer(Rule.Kind.WRAP)]                    | ['CONVERT']
    }

    def 'no method is called for equal types: #offered gives #expected'() {
        def offers = offered.collect { offer(it) }

        when:
        def selected = structure.same(type('A'), type('A'), offers)

        then:
        _ * ctx.containerOf { it instanceof TypeUse } >> Optional.empty()
        0 * _

        expect:
        labels(selected) == expected

        where:
        offered                                    | expected
        [Rule.Kind.CALL, Rule.Kind.USE]            | ['USE']
        [Rule.Kind.PRESENT, Rule.Kind.COPY]        | ['COPY']
        [Rule.Kind.CALL, Rule.Kind.PRESENT]        | ['PRESENT']
        [Rule.Kind.CALL, Rule.Kind.WRAP]           | []
    }

    def 'the parts are mapped instead, if a mark asks for it: #name'() {
        def offers = offered.collect { offer(it) }

        when:
        def selected = picker.keeping(offers, mapParts, mapping)

        then:
        0 * _

        expect:
        labels(selected) == expected

        where:
        name                    | mapParts | mapping           | offered                             | expected
        'no part to map'        | false    | Rule.Kind.EACH    | [Rule.Kind.COPY, Rule.Kind.EACH]    | ['COPY']
        'a part to map'         | true     | Rule.Kind.EACH    | [Rule.Kind.USE, Rule.Kind.EACH]     | ['EACH']
        'a present value'       | true     | Rule.Kind.PRESENT | [Rule.Kind.USE, Rule.Kind.PRESENT]  | ['PRESENT']
        'nothing to map with'   | true     | Rule.Kind.EACH    | [Rule.Kind.COPY, Rule.Kind.WRAP]    | ['COPY']
    }

    def 'a method with the exact result wins over one with a result that is never null: #results'() {
        def goal = key(source: nullable('A'), target: nullable('C'))
        def calls = results.collect { method(nullable('A'), it) }

        when:
        def selected = structure.exact(goal, nullable('A'), calls)

        then:
        _ * callRules.argument { it instanceof Rule } >> { Rule rule -> Optional.of(rule.premises[0].type) }
        _ * ctx.containerOf { it instanceof TypeUse } >> Optional.empty()
        0 * _

        expect:
        selected*.rule*.result*.get() == expected

        where:
        results                       | expected
        [type('C'), nullable('C')]    | [nullable('C')]
        [type('C')]                   | [type('C')]
        [type('D')]                   | []
    }

    def 'a result that is never null fits a target only if the target can be null: #target from #source'() {
        def goal = key(source: source, target: target, defaulted: defaulted)

        when:
        def takes = structure.takesNonNullResult(goal, source)

        then:
        _ * ctx.containerOf { it instanceof TypeUse } >> Optional.empty()
        0 * _

        expect:
        takes == expected

        where:
        source        | target        | defaulted | expected
        type('A')     | nullable('C') | false     | true
        nullable('A') | nullable('C') | false     | true
        nullable('A') | type('C')     | false     | false
        type('A')     | nullable('A') | false     | false
        type('A')     | nullable('C') | true      | true
        nullable('A') | nullable('C') | true      | false
    }

    def 'a case that applies and has no solution has no solution at all: #cases'() {
        def goal = key(source: source, target: target)

        when:
        def selected = structure.select(goal, offers, refusals)

        then:
        _ * ctx.containerOf { it instanceof TypeUse } >> { TypeUse use -> view(use) }
        _ * ctx.viewOf { it instanceof TypeUse } >> { TypeUse use -> view(use) }
        _ * ctx.fits({ it instanceof TypeUse }) { it instanceof TypeUse } >> false
        _ * ctx.isArray { it instanceof TypeMirror } >> false
        _ * ctx.isPrimitive { it instanceof TypeMirror } >> false
        _ * callRules.refusalOf(goal) { it instanceof Rule } >> Optional.empty()
        _ * callRules.isGenerated(null) >> false
        messages * refusals.accept { it.reason.apply(null).get().startsWith("no conversion from ${source.text()}") }
        0 * _

        expect:
        selected.empty

        where:
        cases                        | source                  | target                  | offers                     | messages
        'absent without a present'   | nullable('A')           | type('C')               | [offer(Rule.Kind.CONVERT)] | 0
        'two sequences without each' | type('List', type('A')) | type('List', type('C')) | [offer(Rule.Kind.WRAP)]    | 1
        'a sequence for one value'   | type('List', type('A')) | type('C')               | [offer(Rule.Kind.CONVERT)] | 1
    }

    def 'a refusal names a method that the author can write, but not for a step of a chain'() {
        def goal = key(source: type('A'), target: type('C'), chain: chain)

        when:
        structure.refuse(goal, type('A'), 'because', refusals)

        then:
        messages * refusals.accept {
            it.reason.apply(null).get() == 'no conversion from A to C: because' &&
                    it.correction.apply(null).get() == "Add a method such as 'C convert(A source)'"
        }
        0 * _

        where:
        chain              | messages
        GoalKey.Chain.NO_STEP | 1
        GoalKey.Chain.STEP | 0
    }

    def 'a method that is not used says why, as a fallback'() {
        def goal = key(source: type('A'), target: type('A'))
        def offers = [offer(Rule.Kind.USE), offer(Rule.Kind.CALL)]
        def unfit = Refusal.of(Subjects.none(), 'unfit')

        when:
        def selected = structure.select(goal, offers, refusals)

        then:
        _ * ctx.containerOf { it instanceof TypeUse } >> Optional.empty()
        _ * callRules.refusalOf(goal) { it instanceof Rule } >> Optional.empty()
        _ * callRules.isGenerated(null) >> false
        1 * resultCheck.refusalOf(goal, offers[1].rule) >> Optional.of(unfit)
        1 * refusals.accept { it.fallback }
        _ * ctx.isArray { it instanceof TypeMirror } >> false
        0 * _

        expect:
        labels(selected) == ['USE']
    }

    def 'a call that never ends is not allowed, and says so'() {
        def goal = key()
        def refusal = Refusal.of(Subjects.none(), 'endless')
        def subject = offer(Rule.Kind.CALL).rule

        when:
        def allowed = structure.isAllowed(goal, subject, refusals)

        then:
        1 * callRules.refusalOf(goal, subject) >> Optional.of(refusal)
        1 * refusals.accept(refusal)
        0 * _

        expect:
        !allowed
    }

    def 'the text of a generated call is left out for #source into #target: #said'() {
        def goal = key(source: type(source), target: type(target))
        def candidate = io.github.joke.percolate.processor.test.Graphs.call(
                io.github.joke.percolate.processor.test.FakeElements.method('m', null))
        def rule = offer(Rule.Kind.CALL).rule.calling(candidate)

        when:
        def result = structure.isSaidForSequences(goal, rule)

        then:
        1 * callRules.isGenerated(candidate) >> generated
        _ * ctx.viewOf { it instanceof TypeUse } >> { TypeUse use -> view(use) }
        _ * ctx.containerOf { it instanceof TypeUse } >> { TypeUse use -> view(use) }
        0 * _

        expect:
        result == said

        where:
        source    | target    | generated | said
        'List<A>' | 'List<B>' | true      | true
        'List<A>' | 'List<B>' | false     | false
        'A'       | 'List<B>' | true      | false
        'List<A>' | 'B'       | true      | false
    }

    def 'inside of a chain, #kind is allowed: #expected'() {
        def goal = key(chain: chain)
        def candidate = io.github.joke.percolate.processor.test.Graphs.call(
                io.github.joke.percolate.processor.test.FakeElements.method('m', null))
        def subject = generated ? offer(Rule.Kind.CALL).rule.calling(candidate) : offer(kind).rule

        when:
        def allowed = structure.isAllowed(goal, subject, refusals)

        then:
        asked * callRules.refusalOf(goal, subject) >> Optional.empty()
        (generated && asked ? 1 : 0) * callRules.isGenerated(candidate) >> true
        0 * _

        expect:
        allowed == expected

        where:
        kind              | chain              | generated | asked | expected
        Rule.Kind.CONVERT | GoalKey.Chain.NO_STEP | false     | 1     | true
        Rule.Kind.CONVERT | GoalKey.Chain.TEXT_STEP | false     | 0     | false
        Rule.Kind.CONVERT | GoalKey.Chain.STEP | false     | 1     | true
        Rule.Kind.CALL    | GoalKey.Chain.STEP | true      | 1     | false
    }

    def 'a generated method is no step of a chain'() {
        def candidate = io.github.joke.percolate.processor.test.Graphs.call(
                io.github.joke.percolate.processor.test.FakeElements.method('m', null))
        def generated = new Structure.Offer(RuleStrategy, offer(Rule.Kind.CALL).rule.calling(candidate))
        def conversion = offer(Rule.Kind.CONVERT)

        when:
        def chain = chainCase.chain(key(source: type('A'), target: type('C')), type('A'), [generated, conversion, offer(Rule.Kind.BUILD)])

        then:
        2 * callRules.isGenerated(candidate) >> true
        _ * ctx.isType({ it instanceof TypeMirror }, 'java.lang.String') >> false
        0 * _

        expect:
        chain == [conversion]
    }

    def 'a method for the pair excludes each conversion: #forPair, a route #route'() {
        MethodFit methods = Mock()
        def subject = new ChainCase(shapes, methods, picker, textForms, ctx, routes)
        def goal = key(source: type('A'), target: type('C'))
        def call = offer(Rule.Kind.CALL)
        def conversion = new Structure.Offer(RuleStrategy, Rule.of(Rule.Kind.CONVERT, 'CONVERT', 1, CODE, Premise.from(type('A'))))

        when:
        def chain = subject.chain(goal, type('A'), [conversion, call])

        then:
        _ * methods.isGenerated { it instanceof Rule } >> false
        (forPair ? asked : 1) * methods.isForPair(call.rule, { it.toString() == 'A' }) { it.toString() == 'C' } >> forPair
        (forPair ? 1 : 0) * routes.exist(goal, [conversion]) { it instanceof Predicate } >> route
        _ * ctx.containerOf { it instanceof TypeUse } >> Optional.empty()
        _ * ctx.isType({ it instanceof TypeMirror }, 'java.lang.String') >> false
        0 * _

        expect:
        labels(chain) == expected
        chain.last().excluding == (forPair && route)

        where:
        forPair | route | asked | expected
        true    | true  | 2     | ['CALL']
        true    | false | 1     | ['CALL']
        false   | true  | 1     | ['CONVERT', 'CALL']
    }

    def 'the route to an excluded conversion is asked with the steps of this pair: #step'() {
        ChainCase subject = Spy(constructorArgs: [shapes, fit, picker, textForms, ctx, routes])
        def goal = key(source: type('A'), target: type('C'))
        def rule = offer(Rule.Kind.CONVERT).rule
        def tested = null

        when:
        subject.methodsOnly(goal, type('A'), [])

        then:
        1 * routes.exist(goal, []) { it instanceof Predicate } >> { GoalKey asked, List excluded, Predicate<Rule> isStep ->
            tested = isStep.test(rule)
            false
        }
        1 * subject.isRouteStep(rule, type('A'), type('C')) >> step
        1 * subject._
        0 * _

        expect:
        tested == step

        where:
        step << [true, false]
    }

    def 'a step to an excluded conversion is a conversion or another call: #kind, other #other, forbidden #forbidden'() {
        def rule = offer(kind).rule
        ChainCase subject = Spy(constructorArgs: [shapes, fit, picker, textForms, ctx, routes])
        def source = type('A')
        def target = type('C')

        when:
        def isStep = subject.isRouteStep(rule, source, target)

        then:
        (kind == Rule.Kind.CONVERT ? 0 : 1) * subject.isOtherCall(rule, source, target) >> other
        (asked ? 1 : 0) * subject.isForbidden(rule, rule.premises[0], source) >> forbidden
        1 * subject._
        0 * _

        expect:
        isStep == expected

        where:
        kind              | other | forbidden | asked | expected
        Rule.Kind.CONVERT | false | false     | true  | true
        Rule.Kind.CONVERT | false | true      | true  | false
        Rule.Kind.CALL    | true  | false     | true  | true
        Rule.Kind.CALL    | false | false     | false | false
    }

    def 'another call is a method of the author that is not for the pair: #kind, generated #generated, for the pair #forPair'() {
        def candidate = io.github.joke.percolate.processor.test.Graphs.call(
                io.github.joke.percolate.processor.test.FakeElements.method('m', null))
        def rule = offer(kind).rule.calling(candidate)
        MethodFit methods = Mock()
        def subject = new ChainCase(shapes, methods, picker, textForms, ctx, routes)
        def source = type('A')
        def target = type('C')

        when:
        def isOther = subject.isOtherCall(rule, source, target)

        then:
        (kind == Rule.Kind.CALL ? 1 : 0) * methods.isGenerated(rule) >> generated
        (kind == Rule.Kind.CALL && !generated ? 1 : 0) * methods.isForPair(rule, source.type, target.type) >> forPair
        0 * _

        expect:
        isOther == expected

        where:
        kind              | generated | forPair | expected
        Rule.Kind.CALL    | false     | false   | true
        Rule.Kind.CALL    | true      | false   | false
        Rule.Kind.CALL    | false     | true    | false
        Rule.Kind.CONVERT | false     | false   | false
    }

    def 'only a call of the author can be a method for the pair: #kind, generated #generated'() {
        def candidate = io.github.joke.percolate.processor.test.Graphs.call(
                io.github.joke.percolate.processor.test.FakeElements.method('m', null))
        def rule = offer(kind).rule.calling(candidate)
        MethodFit methods = Mock()
        def subject = new ChainCase(shapes, methods, picker, textForms, ctx, routes)
        def source = type('A')
        def target = type('C')

        when:
        def found = subject.hasMethodForPair(source, target, [new Structure.Offer(RuleStrategy, rule)])

        then:
        (kind == Rule.Kind.CALL ? 1 : 0) * methods.isGenerated(rule) >> generated
        asked * methods.isForPair(rule, source.type, target.type) >> true
        0 * _

        expect:
        found == expected

        where:
        kind              | generated | asked | expected
        Rule.Kind.CALL    | false     | 1     | true
        Rule.Kind.CALL    | true      | 0     | false
        Rule.Kind.CONVERT | false     | 0     | false
    }

    def 'a method for the pair takes the source and returns the target or its box: #takes, #back, #forth'() {
        def rule = exact(type('P'), type('R')).rule
        def source = FakeType.declared('A')
        def target = FakeType.declared('C')

        when:
        def forPair = fit.isForPair(rule, source, target)

        then:
        1 * callRules.argument(rule) >> Optional.of(type('P'))
        1 * ctx.isAssignableType(source) { it.toString() == 'P' } >> takes
        (takes ? 1 : 0) * ctx.isAssignableType({ it.toString() == 'R' }, target) >> back
        (takes && back ? 1 : 0) * ctx.isAssignableType(target) { it.toString() == 'R' } >> forth
        0 * _

        expect:
        forPair == expected

        where:
        takes | back  | forth | expected
        true  | true  | true  | true
        true  | true  | false | false
        true  | false | true  | false
        false | true  | true  | false
    }

    def 'a call without a result of its own gives the target, and one without an argument takes no source'() {
        def rule = offer(Rule.Kind.CALL).rule
        def source = FakeType.declared('A')

        when:
        def given = fit.isForPair(rule, source, source)
        def refused = fit.isForPair(rule, source, source)

        then:
        2 * callRules.argument(rule) >>> [Optional.of(type('P')), Optional.empty()]
        1 * ctx.isAssignableType(source) { it.toString() == 'P' } >> true
        0 * _

        expect:
        given
        !refused
    }

    def 'a text is unreadable as a target that two forms describe: #isText, #two'() {
        def source = type('A')
        def target = type('C')
        TypeShapes typeShapes = Mock()
        def subject = new ChainCase(typeShapes, fit, picker, textForms, ctx, routes)

        when:
        def unreadable = subject.isUnreadableText(source, target)

        then:
        1 * typeShapes.isString(source) >> isText
        (isText ? 1 : 0) * textForms.hasTwo(target.type, ctx) >> two
        0 * _

        expect:
        unreadable == expected

        where:
        isText | two   | expected
        true   | true  | true
        true   | false | false
        false  | true  | false
    }

    def 'a detour is a conversion that first needs a different type: #kind from #needed'() {
        def rule = offer(kind).rule

        expect:
        chainCase.isDetour(rule, Premise.from(type(needed)), type('String')) == expected

        where:
        kind              | needed   | expected
        Rule.Kind.CONVERT | 'byte'   | true
        Rule.Kind.CONVERT | 'String' | false
        Rule.Kind.CALL    | 'byte'   | false
    }

    def 'a premise that takes no value of a step is no detour'() {
        expect:
        !chainCase.isDetour(offer(Rule.Kind.CONVERT).rule, Premise.source(type('byte')), type('String'))
    }

    def 'a text that no form can read gives no detour'() {
        TypeShapes typeShapes = Mock()
        MethodFit methods = Mock()
        ChainCase subject = Spy(constructorArgs: [typeShapes, methods, picker, textForms, ctx, routes])
        def detour = new Structure.Offer(RuleStrategy, Rule.of(Rule.Kind.CONVERT, 'widen', 1, CODE, Premise.from(type('byte'))))
        def direct = new Structure.Offer(RuleStrategy, Rule.of(Rule.Kind.CONVERT, 'parse', 1, CODE, Premise.source(type('String'))))

        when:
        def chain = subject.chain(key(source: type('String'), target: type('int')), type('String'), [detour, direct])

        then:
        1 * subject.usable(type('String'), type('int'), [detour, direct]) >> { callRealMethod() }
        1 * subject.hasMethodForPair(type('String'), type('int'), [detour, direct]) >> false
        1 * subject.isUnreadableText(type('String'), type('int')) >> true
        _ * methods.isGenerated { it instanceof Rule } >> false
        _ * subject.isForbidden({ it instanceof Rule }, { it instanceof Premise }, type('String')) >> false
        _ * subject.isDetour({ it instanceof Rule }, { it instanceof Premise }, type('String')) >> { Rule rule, Premise premise, TypeUse source ->
            premise.kind == Premise.Kind.FROM
        }
        1 * subject._
        0 * _

        expect:
        chain == [direct]
    }

    def 'a step of #kind from #needed with the source #source is forbidden: #expected'() {
        def rule = offer(kind).rule

        when:
        def forbidden = chainCase.isForbidden(rule, Premise.from(type(needed)), type(source))

        then:
        _ * ctx.containerOf { it instanceof TypeUse } >> { TypeUse use -> view(use) }
        _ * ctx.isType({ it instanceof TypeMirror }, 'java.lang.String') >> { TypeMirror mirror, String name ->
            mirror.toString() == 'String'
        }
        0 * _

        expect:
        forbidden == expected

        where:
        kind              | needed   | source   | expected
        Rule.Kind.CONVERT | 'A'      | 'A'      | false
        Rule.Kind.CONVERT | 'B'      | 'A'      | false
        Rule.Kind.CONVERT | 'String' | 'A'      | true
        Rule.Kind.CALL    | 'String' | 'A'      | false
    }

    def 'a step needs no container, and the value that is no operand of a step is permitted'() {
        def rule = offer(Rule.Kind.CONVERT).rule

        when:
        def container = chainCase.isForbidden(rule, Premise.from(type('List', type('A'))), type('A'))
        def named = chainCase.isForbidden(rule, Premise.named('n', type('List', type('A')), 'k'), type('A'))

        then:
        1 * ctx.containerOf { it instanceof TypeUse } >> { TypeUse use -> view(use) }
        0 * _

        expect:
        container
        !named
    }

    def 'a target without a source takes a constant and #made'() {
        def goal = key(target: target)
        def offers = [offer(Rule.Kind.CONVERT), offer(Rule.Kind.CALL), offer(Rule.Kind.BUILD), offer(Rule.Kind.WRAP)]

        when:
        def selected = declaredCase.constant(goal, offers)

        then:
        1 * ctx.containerOf { it instanceof TypeUse } >> { TypeUse use -> view(use) }
        0 * _

        expect:
        labels(selected) == ['CONVERT', 'CALL', made]

        where:
        target                  | made
        type('C')               | 'BUILD'
        type('List', type('C')) | 'WRAP'
    }

    def 'the parameter and the result of a method for this pair are the two types: #result'() {
        def rule = exact(type('A'), type(result)).rule

        when:
        def isExact = fit.isExact(rule, type('A'), type('C'))

        then:
        1 * callRules.argument(rule) >> Optional.of(type('A'))
        0 * _

        expect:
        isExact == expected

        where:
        result | expected
        'C'    | true
        'D'    | false
    }

    def 'a primitive value also feeds each supertype of its wrapper type: #target'() {
        TypeMirror primitive = FakeType.marker(TypeKind.INT)
        def source = TypeUse.nonNull(primitive)
        def boxed = FakeType.declared('Integer')

        when:
        def result = shapes.isSupertype(source, type(target))

        then:
        1 * ctx.isArray(primitive) >> false
        1 * ctx.isPrimitive(primitive) >> true
        1 * ctx.isPrimitive { it.toString() == target } >> false
        1 * ctx.boxed(primitive) >> boxed
        1 * ctx.isSameType(boxed) { it.toString() == target } >> same
        asked * ctx.fits(TypeUse.nonNull(boxed), type(target)) >> fits
        0 * _

        expect:
        result == expected

        where:
        target    | same  | asked | fits  | expected
        'Number'  | false | 1     | true  | true
        'Integer' | true  | 0     | false | false
        'String'  | false | 1     | false | false
    }

    def 'a primitive value for a primitive type is no case of its own'() {
        TypeMirror from = FakeType.marker(TypeKind.INT)
        TypeMirror to = FakeType.marker(TypeKind.LONG)
        def source = TypeUse.nonNull(from)
        def target = TypeUse.nonNull(to)

        when:
        def result = shapes.isSupertype(source, target)

        then:
        1 * ctx.isArray(from) >> false
        1 * ctx.isPrimitive(from) >> true
        1 * ctx.isPrimitive(to) >> true
        1 * ctx.fits(source, target) >> false
        0 * _

        expect:
        !result
    }

    def 'an array of a different component is mapped element by element'() {
        def source = type('A')
        def target = type('B')

        when:
        def result = shapes.isSupertype(source, target)

        then:
        1 * ctx.isArray(source.type) >> true
        1 * ctx.isArray(target.type) >> true
        1 * ctx.isSameType(source.type, target.type) >> false
        0 * _

        expect:
        !result
    }

    def 'of the methods that fit, those for a subtype win, and of these the most specific ones'() {
        def general = method('Object', 'R')
        def animal = method('Animal', 'R')
        def other = method('Other', 'R')

        when:
        def fitting = fit.fitting(type('Dog'), type('R'), [general, animal, other])

        then:
        _ * callRules.isGenerated(null) >> false
        _ * callRules.argument { it instanceof Rule } >> { Rule rule -> Optional.of(rule.premises[0].type) }
        _ * ctx.isAssignable({ it instanceof TypeUse }) { it instanceof TypeUse } >> true
        _ * ctx.isSameType({ it instanceof TypeMirror }) { it instanceof TypeMirror } >> { TypeMirror a, TypeMirror b ->
            a.toString() == b.toString()
        }
        _ * ctx.types() >> types
        _ * types.isSubtype({ it instanceof TypeMirror }) { it instanceof TypeMirror } >> {
            TypeMirror a, TypeMirror b -> a.toString() == b.toString() || b.toString() in SUPERTYPES[a.toString()]
        }
        0 * _

        expect:
        fitting == [animal]
    }

    def 'a generated method fits only by subtypes: #fits'() {
        def candidate = io.github.joke.percolate.processor.test.Graphs.call(
                io.github.joke.percolate.processor.test.FakeElements.method('m', null))
        def rule = method('A', 'R').rule.calling(candidate)

        when:
        def fitting = fit.isFitting(rule, type('A'), type('R'))

        then:
        1 * callRules.isGenerated(candidate) >> true
        1 * callRules.argument(rule) >> Optional.of(type('A'))
        1 * ctx.fits(type('A'), type('A')) >> fits
        asked * ctx.fits(type('R'), type('R')) >> true
        0 * _

        expect:
        fitting == fits

        where:
        fits  | asked
        true  | 1
        false | 0
    }

    def 'a rule without a result or an argument fits nothing'() {
        def rule = offer(Rule.Kind.CALL).rule

        when:
        def fitting = fit.isFitting(rule, type('A'), type('R'))

        then:
        _ * callRules.isGenerated(null) >> false
        1 * callRules.argument(rule) >> Optional.empty()
        0 * _

        expect:
        !fitting
    }

    def 'declared branches come before the types and before a named method'() {
        def branch = DirectiveInput.structured('b', [:], Subjects.none())
        def goal = key(source: type('A'), binding: binding().withUsing(Optional.of('x')).withBranches([branch]))
        def offers = [offer(Rule.Kind.BRANCH)]

        when:
        def selected = structure.select(goal, offers, refusals)

        then:
        1 * branchCase.select(goal, offers, refusals) >> offers
        0 * _

        expect:
        selected == offers
    }

    static final Map<String, List<String>> SUPERTYPES = [Dog: ['Animal', 'Object'], Animal: ['Object']]

    ResolveCtx ctx = Mock()
    CallRules callRules = Mock()
    ResultCheck resultCheck = Mock()
    Types types = Mock()
    Consumer<Refusal> refusals = Mock()
    TypeShapes shapes = new TypeShapes(ctx)
    MethodFit fit = new MethodFit(ctx, callRules, new Specificity())
    Offers picker = new Offers()
    DeclaredCase declaredCase = new DeclaredCase(shapes, picker)
    TextForms textForms = Mock()
    ExcludedRoutes routes = Mock()
    ChainCase chainCase = new ChainCase(shapes, fit, picker, textForms, ctx, routes)
    NamedCase namedCase = Mock()
    BranchCase branchCase = Mock()
    @Subject
    Structure structure = new Structure(callRules, resultCheck, shapes, fit, picker, declaredCase, chainCase, namedCase, branchCase)

    private static List<String> labels(final List<Structure.Offer> offers) {
        offers*.rule*.label
    }

    private static boolean accepts(final TypeUse source, final TypeUse target) {
        def from = source.type.toString()
        def to = target.type.toString()
        (from == to || to in SUPERTYPES[from]) && (!source.nullable || target.nullable)
    }

    private Structure.Offer offer(final Rule.Kind kind) {
        new Structure.Offer(RuleStrategy, Rule.of(kind, kind.name(), 1, CODE, Premise.from(type('A'))))
    }

    private Structure.Offer method(final Object parameter, final Object result) {
        def parameterType = parameter instanceof TypeUse ? parameter : type(parameter as String)
        def resultType = result instanceof TypeUse ? result : type(result as String)
        new Structure.Offer(RuleStrategy,
                Rule.of(Rule.Kind.CALL, 'CALL', 1, CODE, Premise.from(parameterType)).returning(resultType))
    }

    private Structure.Offer exact(final Object parameter, final Object result) {
        method(parameter, result)
    }

    private Optional<ContainerView> view(final TypeUse use) {
        def name = use.type.toString()
        def kind = name.startsWith('List') ? Sequence : name.startsWith('Optional') ? Presence : null
        Optional.ofNullable(kind).map { new ContainerView(Stub(it as Class<Container>), use) }
    }
}
