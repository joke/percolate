package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.model.ReverseDeclaration
import io.github.joke.percolate.processor.model.IgnoredPath
import io.github.joke.percolate.spi.UnmappedLevel
import io.github.joke.percolate.spi.UnmappedSide
import io.github.joke.percolate.spi.DirectiveInput
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.Visibility
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.VariableElement

/**
 * {@link DirectiveSinkImpl} unit-tested directly: each reader call is collected as plain data, keyed by the dotted
 * target path it names, and every rejection is recorded already permanent.
 */
@Tag('unit')
class DirectiveSinkImplSpec extends Specification {

    @Subject
    DirectiveSinkImpl sink = new DirectiveSinkImpl()

    def 'bind records its target path, source path and subject as a bind'() {
        when:
        sink.bind(['address', 'street'], ['p', 'street'], Subjects.none())

        then:
        0 * _

        expect:
        sink.binds.size() == 1
        sink.binds[0].targetPath == ['address', 'street']
        sink.binds[0].sourcePath == ['p', 'street']
    }

    def 'a mapping of equal names is a fill and no bind'() {
        when:
        sink.bindAll(['address'], ['p', 'home'], ['c'], Subjects.none())

        then:
        0 * _

        expect:
        sink.binds == []
        sink.fills*.targetPath == [['address']]
        sink.fills*.sourcePath == [['p', 'home']]
        sink.fills*.overPath == [['c']]
    }

    def 'input files each input under its dotted target path, in order'() {
        def first = DirectiveInput.scalar('k', '1', Subjects.none())
        def second = DirectiveInput.scalar('k', '2', Subjects.none())

        when:
        sink.input(['a', 'b'], first)
        sink.input(['a', 'b'], second)

        then:
        0 * _

        expect:
        sink.inputsByTarget == ['a.b': [first, second]]
    }

    def 'scopeInput records the parameter, name and visibility of the override'() {
        VariableElement parameter = Mock()

        when:
        sink.scopeInput(parameter, 'locale', Visibility.INHERITED)

        then:
        0 * _

        expect:
        sink.scopeInputOverrides.size() == 1
        sink.scopeInputOverrides[0].parameter.is(parameter)
        sink.scopeInputOverrides[0].name == 'locale'
        sink.scopeInputOverrides[0].visibility == Visibility.INHERITED
    }

    def 'reject records a permanent diagnostic at the subject'() {
        when:
        sink.reject(Subjects.none(), 'no such accessor')

        then:
        0 * _

        expect:
        sink.rejections.size() == 1
        sink.rejections[0].message == 'no such accessor'
        sink.rejections[0].permanent
    }

    def 'a branch is stored apart from the inputs and the named methods'() {
        def branch = DirectiveInput.structured('@MapSubtype', [source: 'a.B', target: 'a.C'], Subjects.none())

        when:
        sink.branch(branch)
        sink.using([], 'unknown', Subjects.none())

        then:
        0 * _

        expect:
        sink.branches == [branch]
        sink.inputsByTarget == [:]
        sink.methods.keySet() == [''] as Set
    }

    def 'a sink with #declaration declares a mapping: #expected'() {
        declare.call(sink)

        expect:
        sink.declaresMapping() == expected

        where:
        declaration      | declare                                                                          | expected
        'nothing'        | { }                                                                              | false
        'a binding'      | { it.bind(['a'], ['b'], Subjects.none()) }                                       | true
        'a fill'         | { it.bindAll([], [], [], Subjects.none()) }                                          | true
        'an input'       | { it.input([], DirectiveInput.scalar('k', '1', Subjects.none())) }               | true
        'a named method' | { it.using([], 'convert', Subjects.none()) }                                     | true
        'an ignored name' | { it.ignoreTarget(['a'], Subjects.none()) }                                             | true
        'an ignored source' | { it.ignoreSource(['a'], Subjects.none()) }                                  | true
        'a level'        | { it.unmapped(UnmappedSide.TARGET, UnmappedLevel.WARN) }                         | true
        'a branch'       | { it.branch(DirectiveInput.scalar('k', '1', Subjects.none())) }                  | true
        'a rejection'    | { it.reject(Subjects.none(), 'malformed') }                                      | true
    }

    def 'the first level of a side and each ignored source are kept'() {
        when:
        sink.unmapped(UnmappedSide.SOURCE, UnmappedLevel.WARN)
        sink.unmapped(UnmappedSide.SOURCE, UnmappedLevel.ERROR)
        sink.ignoreSource(['person', 'age'], Subjects.none())

        then:
        0 * _

        expect:
        sink.levels == [(UnmappedSide.SOURCE): UnmappedLevel.WARN]
        sink.ignoredSources == [new IgnoredPath(['person', 'age'], Subjects.none())]
    }

    def 'a name for a parameter declares no mapping'() {
        sink.scopeInput(Mock(VariableElement), 'locale', Visibility.INHERITED)

        expect:
        !sink.declaresMapping()
    }

    def 'reverse records the name and the place, and is a mapping declaration'() {
        when:
        sink.reverse(Optional.of('to'), Subjects.none())

        then:
        0 * _

        expect:
        sink.reverses == [new ReverseDeclaration(Optional.of('to'), Subjects.none())]
        sink.declaresMapping()
    }
}
