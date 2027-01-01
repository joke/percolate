package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.processor.Diagnostic
import io.github.joke.percolate.spi.directive.UnmappedLevel
import io.github.joke.percolate.processor.internal.stages.ExtensionGuard
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.ParameterNames
import io.github.joke.percolate.processor.internal.stages.expand.BindingTree
import io.github.joke.percolate.processor.internal.stages.expand.ResolveCtxFactory
import io.github.joke.percolate.processor.model.Bind
import io.github.joke.percolate.processor.model.Fill
import io.github.joke.percolate.processor.model.MethodDirectives
import io.github.joke.percolate.processor.model.MethodTree
import io.github.joke.percolate.processor.model.ScopeInputOverride
import io.github.joke.percolate.processor.model.IgnoredPath
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subject
import io.github.joke.percolate.spi.directive.Visibility
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.FakeElements.param
import static io.github.joke.percolate.processor.test.FakeElements.resolved
import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.type

/** All names of each method are resolved before the search. */
@Tag('unit')
class ResolveNamesStageSpec extends Specification {

    ResolveCtxFactory factory = Mock()
    BindingTree bindingTree = Mock()
    SourcePathCheck sourcePaths = Mock()
    TargetCheck targets = Mock()
    NamedMethodCheck namedMethods = Mock()
    SourceCheck sourceCheck = Mock()
    ParameterNames parameterNames = Mock()
    ResolveCtx resolveCtx = Mock()
    MapperContext context = Mock()
    ResolveNamesStage stage = new ResolveNamesStage(factory, bindingTree, sourcePaths, targets, new ExtensionGuard([]), namedMethods, sourceCheck, parameterNames)

    def parameter = param('person', type('Person').type)
    def mapping = method('map', type('T').type, parameter)

    MethodDirectives directives(final Map values = [:]) {
        new MethodDirectives(resolved(mapping), values.binds ?: [], [:], values.overrides ?: [], values.ignoredTargets ?: [],
                [:], [], values.fills ?: [])
    }

    def 'nothing is resolved without directives'() {
        when:
        stage.run(context)

        then:
        1 * context.methodDirectives >> null
        0 * _
    }

    def 'the context gets the ResolveCtx and the tree of each method without an error'() {
        def good = directives()
        def bad = directives()
        def tree = new MethodTree(resolved(mapping), binding(), inputs())
        ResolveNamesStage spied = Spy(constructorArgs: [factory, bindingTree, sourcePaths, targets, new ExtensionGuard([]), namedMethods, sourceCheck, parameterNames])

        when:
        spied.run(context)

        then:
        1 * context.methodDirectives >> [good, bad]
        1 * factory.of(context) >> resolveCtx
        1 * context.setResolveCtx(resolveCtx)
        1 * spied.resolve(context, good, resolveCtx) >> Optional.of(tree)
        1 * spied.resolve(context, bad, resolveCtx) >> Optional.empty()
        1 * context.setTrees([tree])
        1 * spied._
        0 * _
    }

    def 'rejected #rejected, wrong sources #sources and target errors #unset are a fault: #expected'() {
        def found = new NameError(Stub(Subject), 'wrong')
        def scope = new TargetCheck.Scope(resolveCtx, [:], null, unset ? [found] : [], rejected, inputs(),
                UnmappedLevel.ERROR, [])

        expect:
        stage.isFaulty(scope, sources ? [found] : []) == expected

        where:
        rejected | sources | unset | expected
        false    | false   | false   | false
        true     | false   | false   | true
        false    | true    | false   | true
        false    | false   | true    | true
    }

    def 'a method with a correct declaration gets its tree'() {
        def published = inputs(input('person', type('Person')))
        def declared = directives(binds: [new Bind(['a'], ['person'], Stub(Subject))])
        def tree = binding(members: [a: binding(bound: true)])
        def checked = binding(members: [b: binding(bound: true)])

        when:
        def result = stage.resolve(context, declared, resolveCtx)

        then:
        1 * parameterNames.unknown(mapping) >> Optional.empty()
        1 * resolveCtx.typeUse(parameter.asType(), parameter) >> type('Person')
        1 * sourcePaths.check(declared.binds[0], published, resolveCtx) >> Optional.empty()
        1 * bindingTree.of(declared) >> tree
        2 * context.isBroken(mapping) >> false
        1 * resolveCtx.typeUse(mapping.returnType, mapping) >> type('T')
        1 * targets.check({ TargetCheck.Scope scope ->
            verifyAll(scope) {
                ctx.is(resolveCtx)
                !rejected
            }
        }, tree, type('T'), []) >> checked
        1 * sourceCheck.check({ TargetCheck.Scope scope -> scope.ctx.is(resolveCtx) }, declared, checked, false)
        0 * _

        expect:
        result.get().binding.is(checked)
        result.get().inputs.all*.name == ['person']
    }

    def 'a warning of the check of the target goes into the tree with the signature'() {
        Subject place = Stub()

        when:
        def result = stage.resolve(context, directives(), resolveCtx)

        then:
        1 * parameterNames.unknown(mapping) >> Optional.empty()
        1 * resolveCtx.typeUse(parameter.asType(), parameter) >> type('Person')
        1 * bindingTree.of(directives()) >> binding()
        1 * resolveCtx.typeUse(mapping.returnType, mapping) >> type('T')
        1 * targets.check({ TargetCheck.Scope scope -> scope.targetLevel == UnmappedLevel.ERROR }, binding(), type('T'), []) >> {
            TargetCheck.Scope scope, found, use, path ->
                scope.warnings << new NameError(place, 'odd')
                binding()
        }
        1 * sourceCheck.check({ TargetCheck.Scope scope -> scope.ctx.is(resolveCtx) }, directives(), binding(), false)
        2 * context.isBroken(mapping) >> false
        0 * _

        expect:
        result.get().warnings == [Diagnostic.warning(place, 'map(Person): odd')]
    }

    def 'unknown names of the method are reported one time'() {
        def declared = directives(binds: [
                new Bind(['a'], ['one'], Stub(Subject)), new Bind(['b'], ['two'], Stub(Subject))])
        def first = new NameError(Stub(Subject), 'no names')
        def second = new NameError(Stub(Subject), 'no names')

        when:
        stage.resolve(context, declared, resolveCtx)

        then:
        1 * parameterNames.unknown(mapping) >> Optional.of('no names')
        1 * resolveCtx.typeUse(parameter.asType(), parameter) >> type('Person')
        1 * sourcePaths.check(declared.binds[0], { it.all*.name == ['person'] }, resolveCtx) >> Optional.of(first)
        1 * sourcePaths.check(declared.binds[1], { it.all*.name == ['person'] }, resolveCtx) >> Optional.of(second)
        1 * bindingTree.of(declared) >> binding()
        1 * resolveCtx.typeUse(mapping.returnType, mapping) >> type('T')
        1 * targets.check({ it.rejected }, binding(), type('T'), []) >> binding()
        1 * sourceCheck.check({ TargetCheck.Scope scope -> scope.ctx.is(resolveCtx) }, declared, binding(), true)
        2 * context.isBroken(mapping) >> true
        1 * context.report(mapping) { it.message == 'map(Person): no names' }
        0 * _
    }

    def 'each error is reported with the signature, and the method gets no tree'() {
        def published = inputs(input('person', type('Person')))
        def declared = directives(binds: [new Bind(['a'], ['nope'], Stub(Subject))])
        def error = new NameError(Stub(Subject), 'wrong')

        when:
        def result = stage.resolve(context, declared, resolveCtx)

        then:
        1 * parameterNames.unknown(mapping) >> Optional.empty()
        1 * resolveCtx.typeUse(parameter.asType(), parameter) >> type('Person')
        1 * sourcePaths.check(declared.binds[0], published, resolveCtx) >> Optional.of(error)
        1 * bindingTree.of(declared) >> binding()
        1 * resolveCtx.typeUse(mapping.returnType, mapping) >> type('T')
        1 * targets.check({ it.rejected }, binding(), type('T'), []) >> binding()
        1 * sourceCheck.check({ TargetCheck.Scope scope -> scope.ctx.is(resolveCtx) }, declared, binding(), true)
        2 * context.isBroken(mapping) >> true
        1 * context.report(mapping) {
            verifyAll(it) {
                position.is(error.subject)
                message == 'map(Person): wrong'
                !permanent
            }
        }
        0 * _

        expect:
        result.empty
    }

    def 'the source of a binding into a sequence is not checked, and the errors of the sources come first'() {
        def declared = directives(binds: [new Bind(['a', 'x'], ['p'], Stub(Subject)), new Bind(['b'], ['q'], Stub(Subject))])
        def source = new NameError(Stub(Subject), 'source')
        def target = new NameError(Stub(Subject), 'target')
        def reported = []

        when:
        def result = stage.resolve(context, declared, resolveCtx)

        then:
        1 * parameterNames.unknown(mapping) >> Optional.empty()
        1 * resolveCtx.typeUse(parameter.asType(), parameter) >> type('Person')
        1 * resolveCtx.typeUse(mapping.returnType, mapping) >> type('T')
        1 * bindingTree.of(declared) >> binding()
        1 * targets.check({ TargetCheck.Scope scope ->
            scope.sequences.add('a')
            scope.errors.add(target)
        }, binding(), type('T'), []) >> binding()
        1 * sourceCheck.check({ TargetCheck.Scope scope -> scope.ctx.is(resolveCtx) }, declared, binding(), true)
        1 * sourcePaths.check(declared.binds[1], { it.all*.name == ['person'] }, resolveCtx) >> Optional.of(source)
        2 * context.isBroken(mapping) >>> [false, true]
        2 * context.report(mapping) { reported.add(it.message) }
        0 * _

        expect:
        result.empty
        reported == ['map(Person): source', 'map(Person): target']
    }

    def 'a mapping of equal names for the argument of a default is an error'() {
        Subject place = Stub()
        def declared = directives(fills: [new Fill(['a', '<argument>'], [], [], place), new Fill(['a'], [], [], Stub(Subject))])

        when:
        stage.resolve(context, declared, resolveCtx)

        then:
        1 * parameterNames.unknown(mapping) >> Optional.empty()
        1 * resolveCtx.typeUse(parameter.asType(), parameter) >> type('Person')
        1 * resolveCtx.typeUse(mapping.returnType, mapping) >> type('T')
        1 * bindingTree.of(declared) >> binding()
        1 * targets.check({ !it.rejected }, binding(), type('T'), []) >> binding()
        1 * sourceCheck.check({ TargetCheck.Scope scope -> scope.ctx.is(resolveCtx) }, declared, binding(), true)
        2 * context.isBroken(mapping) >>> [false, true]
        1 * context.report(mapping) {
            verifyAll(it) {
                position.is(place)
                message == "map(Person): the target 'a.<argument>' is not a property"
            }
        }
        0 * _
    }

    def 'the first declaration of each target is its place'() {
        Subject first = Stub()
        Subject second = Stub()
        Subject ignored = Stub()
        Subject fill = Stub()

        expect:
        stage.subjectsOf(directives(
                binds: [new Bind(['a', 'b'], [], first), new Bind(['a', 'b'], [], second)],
                ignoredTargets: [new IgnoredPath(['c'], ignored), new IgnoredPath(['a', 'b'], ignored)],
                fills: [new Fill(['c'], [], [], fill), new Fill([], ['p'], [], fill)])) == ['a.b': first, c: ignored, '': fill]
    }

    def 'an input has its published name, and is ambient if it is inherited'() {
        def declared = directives(overrides: [new ScopeInputOverride(parameter, 'who', visibility)])

        when:
        def input = stage.inputOf(declared, parameter, 0, resolveCtx)

        then:
        1 * resolveCtx.typeUse(parameter.asType(), parameter) >> type('Person')
        0 * _

        expect:
        input.parameter == 'person'
        input.name == 'who'
        input.ambient == ambient
        input.unnamed.empty

        where:
        visibility           || ambient
        Visibility.INHERITED | true
        Visibility.LOCAL     | false
    }

    def 'unknown names of the method are one error, after the others'() {
        def first = new NameError(Stub(Subject), 'no names')
        def second = new NameError(Stub(Subject), '@Ignore: no names')
        def other = new NameError(Stub(Subject), 'wrong')

        expect:
        stage.once([first, other, second], Optional.of('no names')) == [other, first]
        stage.once([first, other, second], Optional.empty()) == [first, other, second]
    }

    def 'each input says that the names of its method are unknown'() {
        when:
        def published = stage.inputsOf(directives(), resolveCtx)

        then:
        1 * parameterNames.unknown(mapping) >> Optional.of('no names')
        1 * resolveCtx.typeUse(parameter.asType(), parameter) >> type('Person')
        0 * _

        expect:
        published.unnamed() == Optional.of('no names')
    }
}
