package io.github.joke.percolate.processor.internal.stages.resolve

import static io.github.joke.percolate.processor.test.Graphs.call
import static io.github.joke.percolate.processor.test.FakeElements.param
import static io.github.joke.percolate.processor.test.FakeElements.method
import java.util.stream.Stream
import io.github.joke.percolate.spi.method.CallableMethods
import io.github.joke.percolate.processor.internal.graph.MethodInputs
import io.github.joke.percolate.processor.model.Fill
import io.github.joke.percolate.processor.model.IgnoredPath
import io.github.joke.percolate.processor.model.MethodDirectives
import io.github.joke.percolate.processor.model.UnmappedLevels
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subject
import io.github.joke.percolate.spi.directive.UnmappedLevel
import io.github.joke.percolate.spi.directive.UnmappedSide
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element

import static io.github.joke.percolate.processor.test.Graphs.binding
import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.sourcePath
import static io.github.joke.percolate.processor.test.Graphs.type
import static io.github.joke.percolate.spi.directive.UnmappedLevel.ERROR
import static io.github.joke.percolate.spi.directive.UnmappedLevel.IGNORE
import static io.github.joke.percolate.spi.directive.UnmappedLevel.WARN

/** What nothing reads of the sources, and which ignored sources the check asks for. */
@Tag('unit')
class SourceCheckSpec extends Specification {

    static SourceCheck.Checked checked(final String path, final Subject subject = null,
                                       final SourceCheck.Standing standing = SourceCheck.Standing.PLAIN,
                                       final Map<SourcePath, String> replaced = [:],
                                       final List<SourcePath> properties = []) {
        new SourceCheck.Checked(sourcePath(path, [type('Person')]), subject, standing, replaced, properties)
    }

    SourcePathCheck sourcePaths = Mock()
    CheckedObjects checkedObjects = Mock()
    SourceData data = Mock()
    PathMatch match = Mock()
    SourcePaths resolver = Mock()
    ResolveCtx ctx = Mock()
    SourceCheck check = new SourceCheck(sourcePaths, checkedObjects, data, match, resolver)
    SourceCheck spied = Spy(constructorArgs: [sourcePaths, checkedObjects, data, match, resolver])

    Element member = Stub()

    Subject method = Stub()
    Subject declared = Stub()
    List<NameError> errors = []
    List<NameError> warnings = []
    MethodInputs published = inputs(input('person', type('Person')), input('locale', type('Locale'), true))

    TargetCheck.Scope scope() {
        new TargetCheck.Scope(ctx, [:], method, errors, false, published, ERROR, warnings)
    }

    IgnoredPath ignored(final String path) {
        new IgnoredPath(path.split('\\.').toList(), declared)
    }

    MethodDirectives directives(final UnmappedLevel level, final List<IgnoredPath> left = [],
                                final List<Fill> fills = []) {
        new MethodDirectives(null, [], [:], [], [], [:], [], fills, left,
                UnmappedLevels.DEFAULTS.with([(UnmappedSide.SOURCE): level]))
    }

    // With the real rules for the comparison of paths, and no read of a segment.
    SourceCheck real() {
        new SourceCheck(sourcePaths, checkedObjects, data, new PathMatch(), new SourcePaths(Stub(SourceReads)))
    }

    def 'no level and no ignored source: nothing to do'() {
        when:
        spied.check(scope(), directives(IGNORE), binding(), false)

        then:
        1 * spied.isIdle(IGNORE, [], []) >> true
        1 * spied._
        0 * _
    }

    def 'idle only without a level, without an ignored source and without a patch'() {
        expect:
        check.isIdle(IGNORE, [], [])
        check.isIdle(IGNORE, [], [new Fill([], ['person'], [], declared)])
        !check.isIdle(IGNORE, [ignored('person.a')], [])
        !check.isIdle(ERROR, [], [])
        !check.isIdle(IGNORE, [], [new Fill([], ['person'], [], declared), new Fill([], ['patch'], ['person'], declared)])
    }

    def 'the names are checked first, and the rest only without a fault'() {
        def left = [ignored('person.fax')]
        def wrong = new NameError(declared, 'wrong')
        def target = scope()

        when:
        spied.check(target, directives(level, left), binding(), faulty)

        then:
        1 * spied.isIdle(level, left, []) >> false
        1 * spied.strict(left) >> left
        1 * spied.unknown(target, left) >> (unknown ? [wrong] : [])
        checks * spied.resolved(target, _ as MethodDirectives, binding(), level) >> { }
        1 * spied._
        0 * _

        expect:
        errors == (unknown ? [wrong] : [])

        where:
        level  | faulty | unknown | checks
        IGNORE | false  | false   | 1
        ERROR  | false  | false   | 1
        ERROR  | true   | false   | 0
        ERROR  | false  | true    | 0
    }

    def 'only a path that the author wrote can be wrong'() {
        def written = ignored('person.name')
        def derived = new IgnoredPath(['person', 'fax'], declared, true)

        expect:
        check.strict([written, derived]) == [written]
    }

    def 'a method that converts its complete source asks for nothing'() {
        def left = [ignored('person.name')]
        def error = new NameError(declared, 'no')

        when:
        spied.resolved(scope(), directives(ERROR, left), binding(), ERROR)

        then:
        1 * spied.isAssembled(binding()) >> false
        1 * spied.strict(left) >> left
        1 * spied.notAsked(left[0], 'the method has no declaration that builds its target from parts') >> error
        1 * spied._
        0 * _

        expect:
        errors == [error]
    }

    def 'the unread are reported if no ignored source is wrong and the level says something'() {
        def left = [ignored('person.fax')]
        def target = scope()
        def path = sourcePath('person.name')
        def leftOut = [sourcePath('person.fax')]
        def objects = [(['person']): checked('person')]
        def error = new NameError(declared, 'no')

        when:
        spied.resolved(target, directives(level, left), binding(), level)

        then:
        1 * spied.isAssembled(binding()) >> true
        1 * spied.paths(binding(), ctx) >> Stream.of(['person', 'name'])
        1 * resolver.resolve(['person', 'name'], published, ctx) >> path
        1 * checkedObjects.of(target, [], binding()) >> objects
        1 * spied.strict(left) >> left
        1 * spied.refusal(target, left[0], [path], objects) >> (refused ? Optional.of(error) : Optional.empty())
        reports * spied.leftOut(target, left) >> leftOut
        reports * spied.report(target, level, objects, [path], leftOut) >> { }
        1 * spied._
        0 * _

        expect:
        errors == (refused ? [error] : [])

        where:
        level  | refused | reports
        ERROR  | false   | 1
        WARN   | false   | 1
        IGNORE | false   | 1
        ERROR  | true    | 0
    }

    def 'each ignored path is resolved'() {
        def derived = new IgnoredPath(['person', 'fax'], declared, true)

        when:
        def found = check.leftOut(scope(), [derived])

        then:
        1 * resolver.resolve(['person', 'fax'], published, ctx) >> sourcePath('person.fax')
        0 * _

        expect:
        found == [sourcePath('person.fax')]
    }

    def 'a name that does not exist has the text of a source path'() {
        def left = [ignored('person.fax'), ignored('person.name')]

        when:
        def found = check.unknown(scope(), left)

        then:
        1 * sourcePaths.text(['person', 'fax'], published, ctx) >> Optional.of('there is none')
        1 * sourcePaths.text(['person', 'name'], published, ctx) >> Optional.empty()
        0 * _

        expect:
        found == [new NameError(declared, '@Ignore: there is none')]
    }

    def 'only a target that is built from its parts is checked'() {
        expect:
        check.isAssembled(binding(members: [a: binding(bound: true)]))
        !check.isAssembled(binding())
        !check.isAssembled(binding(bound: true, members: [a: binding(bound: true)]))
    }

    def 'each source path of the tree'() {
        def tree = binding(members: [a: binding(path: ['person', 'name']),
                                     b: binding(members: [c: binding(path: ['person'])])])

        expect:
        check.paths(tree, ctx).toList() == [['person', 'name'], ['person']]
    }

    def 'a method that gets the parameters by name reads them'() {
        CallableMethods methods = Mock()
        def named = call(method('conv', type('R').type, param('account', type('A').type),
                param('settings', type('S').type)))

        when:
        def paths = check.byName(binding(bound: true).withUsing(Optional.of('conv')), ctx).toList()

        then:
        1 * ctx.callableMethods() >> methods
        1 * methods.named('conv') >> Stream.of(named)
        0 * _

        expect:
        paths == [['account'], ['settings']]
    }

    def 'a method with a source gets nothing by name'() {
        expect:
        check.byName(binding(bound: true, path: ['a']).withUsing(Optional.of('conv')), ctx).toList() == []
    }

    def 'the property #property is read by #path: #expected'() {
        expect:
        real().isRead(sourcePath(property), [sourcePath(path)]) == expected

        where:
        property      | path              | expected
        'person.name' | 'person.name'     | true
        'person.name' | 'person.Name.x'   | true
        'person.name' | 'person'          | true
        'person.open' | 'person.isOpen'   | false
        'person.name' | 'person.age'      | false
        'person.name' | 'other'           | false
    }

    def 'a property is read by a path to the same member with a different name'() {
        expect:
        real().isRead(sourcePath('person.fetchName', [], [fetchName: member]),
                [sourcePath('person.name', [], [name: member])])
    }

    def 'why an ignored path is not asked for: #why'() {
        def left = ignored(path)
        def resolved = sourcePath(path)
        def target = scope()

        when:
        spied.refusal(target, left, [], [:])

        then:
        1 * resolver.resolve(left.path, published, ctx) >> resolved
        1 * spied.isUncheckedAmbient(target, resolved, [:]) >> false
        1 * spied.used(left, resolved, [], [:]) >> Optional.empty()
        parts * spied.partRefusal(target, resolved, [], [:]) >> Optional.empty()
        1 * spied._
        0 * _

        where:
        why      | path          | parts
        'unread' | 'person'      | 0
        'a part' | 'person.name' | 1
    }

    def 'a path that is used is not asked for its part'() {
        def left = ignored('person.name')
        def resolved = sourcePath('person.name')
        def target = scope()
        def error = new NameError(declared, 'read')

        when:
        def found = spied.refusal(target, left, [], [:])

        then:
        1 * resolver.resolve(left.path, published, ctx) >> resolved
        1 * spied.isUncheckedAmbient(target, resolved, [:]) >> false
        1 * spied.used(left, resolved, [], [:]) >> Optional.of(error)
        1 * spied._
        0 * _

        expect:
        found.get() == error
    }

    def 'a path that nothing reads or replaces is not used'() {
        def left = ignored('person.name')
        def resolved = sourcePath('person.name')

        when:
        def found = spied.used(left, resolved, [], [:])

        then:
        1 * spied.isRead(resolved, []) >> false
        1 * spied.replacement(resolved, [:]) >> Optional.empty()
        1 * spied._
        0 * _

        expect:
        found.empty
    }

    def 'a property that is not asked for is refused with the reason'() {
        def left = ignored('person.name')
        def resolved = sourcePath('person.name')
        def target = scope()
        def error = new NameError(declared, 'no data')

        when:
        def found = spied.refusal(target, left, [], [:])

        then:
        1 * resolver.resolve(left.path, published, ctx) >> resolved
        1 * spied.isUncheckedAmbient(target, resolved, [:]) >> false
        1 * spied.used(left, resolved, [], [:]) >> Optional.empty()
        1 * spied.partRefusal(target, resolved, [], [:]) >> Optional.of('why')
        1 * spied.notAsked(left, 'why') >> error
        1 * spied._
        0 * _

        expect:
        found.get() == error
    }

    def 'an ambient parameter that is not checked has its own reason'() {
        def left = ignored('locale')
        def resolved = sourcePath('locale')
        def target = scope()
        def error = new NameError(declared, 'ambient')

        when:
        def found = spied.refusal(target, left, [], [:])

        then:
        1 * resolver.resolve(left.path, published, ctx) >> resolved
        1 * spied.isUncheckedAmbient(target, resolved, [:]) >> true
        1 * spied.notAsked(left, 'it is a parameter with @Ambient') >> error
        1 * spied._
        0 * _

        expect:
        found.get() == error
    }

    def 'an ambient parameter is checked only at or below a checked object: #path'() {
        def objects = [(['locale', 'region']): checked('locale.region')]

        expect:
        real().isUncheckedAmbient(scope(), sourcePath(path), objects) == expected

        where:
        path                 | expected
        'locale'             | true
        'locale.other'       | true
        'locale.region'      | false
        'locale.region.code' | false
        'person'             | false
    }

    def 'an ambient parameter and a path that is read are refused'() {
        when:
        def ambient = real().refusal(scope(), ignored('locale'), [], [:])
        def read = real().refusal(scope(), ignored('person.name'), [sourcePath('person.name')], [:])

        then:
        0 * _

        expect:
        ambient.get().message == "@Ignore names 'locale', which percolate does not ask for: it is a parameter with @Ambient"
        read.get().message == "@Ignore names 'person.name', which the method reads. Remove it from @Ignore"
    }

    def 'the reason of a property follows what is checked'() {
        def target = scope()
        def objects = [(['person']): checked('person')]
        def x = sourcePath('person.x')
        def parent = sourcePath('person')

        when:
        def noObject = spied.partRefusal(target, sourcePath('other.x'), [], objects)
        def unread = spied.partRefusal(target, x, [], objects)
        def noData = spied.partRefusal(target, x, [sourcePath('person.name')], objects)

        then:
        1 * resolver.resolve(['other'], published, ctx) >> sourcePath('other')
        2 * resolver.resolve(['person'], published, ctx) >> parent
        1 * spied.isRead(parent, []) >> false
        1 * spied.isRead(parent, [sourcePath('person.name')]) >> true
        1 * spied.noData(target, checked('person'), x) >> Optional.of('none')
        3 * spied._
        1 * match.isSamePath(sourcePath('person', [type('Person')]), sourcePath('other')) >> false
        2 * match.isSamePath(sourcePath('person', [type('Person')]), parent) >> true
        0 * _

        expect:
        noObject.get() == 'it asks for the properties of a parameter and of a source of @MapAll only, and ' +
                "'other' is none"
        unread.get() == "nothing reads 'person', so only 'person' itself can be left out"
        noData.get() == 'none'
    }

    def 'a name without data is no data'() {
        SourceCheck partial = Spy(constructorArgs: [sourcePaths, checkedObjects, data, match, resolver])
        def target = scope()
        def name = sourcePath('person.name')
        def object = checked('person', null, SourceCheck.Standing.PLAIN, [:], [name])

        when:
        def found = partial.noData(target, object, sourcePath('person.NAME'))
        def none = partial.noData(target, object, sourcePath('person.full'))

        then:
        1 * partial.simpleName(target, object) >> 'Person'
        1 * match.isSamePath(name, sourcePath('person.NAME')) >> true
        1 * match.isSamePath(name, sourcePath('person.full')) >> false
        2 * partial._
        0 * _

        expect:
        found.empty
        none.get() == 'it is no data of Person, because it has no field and no abstract accessor'
    }

    def 'the simple name of the type of an object, or nothing'() {
        def object = checked('person')
        def untyped = new SourceCheck.Checked(sourcePath('person'), null, SourceCheck.Standing.PLAIN, [:], [])
        def value = type('Value')

        when:
        def name = check.simpleName(scope(), object)
        def none = check.simpleName(scope(), untyped)

        then:
        1 * data.value(type('Person'), ctx) >> value
        1 * ctx.simpleName(value) >> 'Person'
        0 * _

        expect:
        name == 'Person'
        none == ''
    }

    def 'a patch is checked as with the level ERROR, and each other object with the level #level'() {
        def person = checked('person', method)
        def patch = checked('patch', declared, SourceCheck.Standing.PATCH)
        def target = scope()
        def left = [sourcePath('person.a')]

        when:
        spied.report(target, level, [(['person']): person, (['patch']): patch], [], left)

        then:
        1 * spied.report(target, level, person, [], left) >> { }
        1 * spied.report(target, ERROR, patch, [], left) >> { }
        1 * spied._
        0 * _

        where:
        level << [ERROR, WARN, IGNORE]
    }

    def 'an object has its message at its place, as #level says'() {
        def person = checked('person', method)
        def target = scope()

        when:
        spied.report(target, level, person, [], [])

        then:
        messages * spied.message(target, person, [], []) >> Optional.of('one')
        1 * spied._
        0 * _

        expect:
        errors == (level == ERROR ? [new NameError(method, 'one')] : [])
        warnings == (level == WARN ? [new NameError(method, 'one')] : [])

        where:
        level  | messages
        ERROR  | 1
        WARN   | 1
        IGNORE | 0
    }

    def 'a replaced path is refused with the target that a different declaration supplies'() {
        def replaced = sourcePath('current.lastName', [], [lastName: member])
        def objects = [(['current']): checked('current', declared, SourceCheck.Standing.BELOW, [(replaced): 'lastName'])]

        when:
        def found = real().refusal(scope(), ignored('current.lastName'), [], objects)

        then:
        0 * _

        expect:
        found.get().message == "@Ignore names 'current.lastName', which percolate does not ask for: a different " +
                "declaration supplies 'lastName'"
        real().replacement(sourcePath('current.getLastName', [], [getLastName: member]), objects) == Optional.of('lastName')
        real().replacement(sourcePath('current.id'), objects) == Optional.empty()
    }

    def 'a replaced property is not named'() {
        def target = scope()
        def object = checked('person', null, SourceCheck.Standing.BELOW, [(sourcePath('person.age')): 'age'],
                [sourcePath('person.name'), sourcePath('person.age')])

        when:
        def found = real().message(target, object, [sourcePath('person.name')], [])

        then:
        0 * _

        expect:
        found.empty
    }

    def 'a parameter that nothing reads is named itself'() {
        def target = scope()

        when:
        def found = real().message(target, checked('person'), [], [])
        def left = real().message(target, checked('person'), [], [sourcePath('person')])

        then:
        0 * _

        expect:
        found.get() == "nothing reads the parameter 'person'. Map it with @Map(target = \"...\", source = " +
                '"person"), or leave it out with @Ignore(source = "person")'
        left.empty
    }

    def 'an object that is read names what nothing reads of it'() {
        def target = scope()
        def properties = ['person.name', 'person.age', 'person.password'].collect { sourcePath(it) }
        def object = checked('person', null, SourceCheck.Standing.PLAIN, [:], properties)
        def complete = checked('person', null, SourceCheck.Standing.PLAIN, [:], [sourcePath('person.name')])

        when:
        def found = real().message(target, object, [sourcePath('person.name')], [sourcePath('person.age')])
        def none = real().message(target, complete, [sourcePath('person')], [])

        then:
        1 * data.value(type('Person'), ctx) >> type('Person')
        1 * ctx.simpleName(type('Person')) >> 'Person'
        0 * _

        expect:
        found.get() == "nothing reads 'person.password' of Person. Map it with @Map(target = \"...\", source = " +
                '"person.password"), or leave it out with @Ignore(source = "person.password")'
        none.empty
    }

    def 'a path is left out only by itself'() {
        def name = sourcePath('person.name', [], [name: member])

        expect:
        real().isLeftOut(name, [sourcePath('person.Name')])
        real().isLeftOut(name, [sourcePath('person.getName', [], [getName: member])])
        !real().isLeftOut(name, [sourcePath('person'), sourcePath('person.age')])
    }

    def 'several properties are proposed as a list'() {
        expect:
        check.unreadProperties(['p.a', 'p.b'], 'P') == "nothing reads 'p.a', 'p.b' of P. Map them with " +
                '@Map(target = "...", source = "p.a") and one for each other name, or leave them out with ' +
                '@Ignore(source = {"p.a", "p.b"})'
    }
}
