package io.github.joke.percolate.processor.model

import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class GoalSpecSpec extends Specification {

    GoalSpecFactory goalSpecFactory = new GoalSpecFactory()

    def 'nested target paths group declared children by level'() {
        when:
        def spec = goalSpecFactory.from([bind('address.street', 'p.street'), bind('address.zip', 'p.zip')], [:], [:], [])

        then:
        0 * _

        expect:
        spec.declaredChildren('') == ['address'] as Set
        spec.declaredChildren('address') == ['street', 'zip'] as Set
    }

    def 'the argument of a target is never a declared child'() {
        when:
        def goal = new GoalSpecFactory().from(
                [new Bind(['address'], [], Subjects.none()),
                 new Bind(['address', Port.ARGUMENT], ['home'], Subjects.none())], [:], [:], [])

        then:
        0 * _

        expect:
        goal.declaredChildren('') == ['address'] as Set
        goal.declaredChildren('address').empty
    }

    def 'a leaf binding is reachable by its exact target path; a structural level has none'() {
        when:
        def spec = goalSpecFactory.from([bind('address.street', 'p.street')], [:], [:], [])

        then:
        0 * _

        expect:
        spec.bindingFor('address.street').present
        spec.bindingFor('address.street').get().sourcePath() == ['p', 'street']
        spec.bindingFor('address').empty
    }

    def 'a constant-only binding (no source path) still participates as a declared binding'() {
        def inputs = [DirectiveInput.scalar('constant', '42', Subjects.none())]

        when:
        def spec = goalSpecFactory.from([new Bind(['number'], [], Subjects.none())], ['number': inputs], [:], [])

        then:
        0 * _

        expect:
        spec.declaredChildren('') == ['number'] as Set
        spec.bindingFor('number').present
        spec.bindingFor('number').get().value('constant').get() == '42'
    }

    def 'an unknown level declares no children'() {
        when:
        def children = GoalSpec.empty().declaredChildren('anything')

        then:
        0 * _

        expect:
        children.empty
    }

    def 'a path with only attached inputs (no bind) is still assembled, e.g. a method-level @MapEnum table'() {
        def inputs = [DirectiveInput.structured('enum', [source: 'NEW', target: 'CREATED'], Subjects.none())]

        when:
        def spec = goalSpecFactory.from([], ['': inputs], [:], [])

        then:
        0 * _

        expect:
        spec.bindingFor('').present
        spec.bindingFor('').get().inputs() == inputs
        spec.declaredChildren('').empty
    }

    def 'constraints are reachable by their exact target path'() {
        def constraint = { candidate, boundPorts -> Optional.empty() }

        when:
        def spec = goalSpecFactory.from([], [:], ['address': [constraint]], [])

        then:
        0 * _

        expect:
        spec.constraintsFor('address') == [constraint]
        spec.constraintsFor('unbound').empty
    }

    def 'scope-input overrides travel with the goal spec, in declaration order'() {
        def overrides = [Mock(ScopeInputOverride), Mock(ScopeInputOverride)]

        when:
        def spec = goalSpecFactory.from([], [:], [:], overrides)

        then:
        0 * _

        expect:
        spec.scopeInputOverrides == overrides
    }

    def 'the raw goal tables are exposed through their accessors'() {
        def constraint = { candidate, boundPorts -> Optional.empty() }
        def children = ['': ['address'] as Set]

        when:
        def spec = new GoalSpec(children, [:], ['address': [constraint]], [], true)

        then:
        0 * _

        expect:
        spec.childrenByLevel == children
        spec.directiveByTarget == [:]
        spec.constraintsByTarget == ['address': [constraint]]
        spec.returnValueBound
    }

    def 'a bind for the target path #targetPath binds the return value: #bound'() {
        when:
        def spec = goalSpecFactory.from([bind('id', 'p.id'), new Bind(targetPath, ['p'], Subjects.none())], [:], [:], [])

        then:
        0 * _

        expect:
        spec.returnValueBound == bound

        where:
        targetPath | bound
        []         | true
        ['name']   | false
    }

    def 'neither an attached input nor the empty goal spec binds the return value'() {
        def inputs = [DirectiveInput.scalar('zone', 'UTC', Subjects.none())]

        when:
        def spec = goalSpecFactory.from([], ['': inputs], [:], [])

        then:
        0 * _

        expect:
        !spec.returnValueBound
        !GoalSpec.empty().returnValueBound
    }

    private static Bind bind(final String target, final String source) {
        new Bind(target.split('\\.').toList(), source.split('\\.').toList(), Subjects.none())
    }
}
