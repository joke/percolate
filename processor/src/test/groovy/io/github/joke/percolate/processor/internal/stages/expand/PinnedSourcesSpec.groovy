package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.AddValue
import io.github.joke.percolate.processor.internal.graph.ChildScope
import io.github.joke.percolate.processor.internal.graph.Scope
import io.github.joke.percolate.processor.internal.graph.TargetLocation
import io.github.joke.percolate.processor.internal.graph.TargetPath
import io.github.joke.percolate.processor.internal.graph.Value
import spock.lang.Specification
import spock.lang.Tag

/** {@link PinnedSources}: the source Values that the binding of a target declares. */
@Tag('unit')
class PinnedSourcesSpec extends Specification {

    TargetProducer targetProducer = Mock()
    SourcePathDescender sourcePathDescender = Mock()
    PinnedSources pinnedSources = new PinnedSources(targetProducer, sourcePathDescender)

    def 'the #what of a null-safe mapping stands on the element'() {
        Value value = Mock()
        Value element = Mock()
        ChildScope child = Mock()
        def loc = new TargetLocation(TargetPath.of(path))

        when:
        def result = pinnedSources.of(value)

        then:
        1 * targetProducer.pinnedSourcePath(child, loc.path) >> ['u', 'a']
        3 * value.scope >> child
        2 * value.loc >> loc
        1 * child.nullSafeSource >> Optional.of(Mock(AddValue))
        1 * child.target >> TargetPath.of(path)
        1 * sourcePathDescender.element(child) >> element
        0 * _

        expect:
        result == [element]

        where:
        what           | path
        'binding'      | 'name'
        'return value' | ''
    }

    def 'each other target has all leaves of its source path'() {
        Value value = Mock()
        Value getter = Mock()
        Value field = Mock()
        Scope scope = Mock()

        when:
        def result = pinnedSources.of(value)

        then:
        1 * targetProducer.pinnedSourcePath(scope, TargetPath.of('name')) >> ['u', 'a']
        2 * value.scope >> scope
        1 * value.loc >> new TargetLocation(TargetPath.of('name'))
        1 * targetProducer.pinnedDirective(value) >> Optional.empty()
        1 * sourcePathDescender.leaves(scope, ['u', 'a'], Optional.empty()) >> [getter, field]
        0 * _

        expect:
        result == [getter, field]
    }

    def 'an element scope has a null-safe target only for its own target: #expected'() {
        Value value = Mock()
        ChildScope child = Mock()

        when:
        def result = pinnedSources.isNullSafeTarget(value)

        then:
        2 * value.scope >> child
        1 * child.nullSafeSource >> source
        (source.present ? 1 : 0) * value.loc >> new TargetLocation(TargetPath.of('name'))
        (source.present ? 1 : 0) * child.target >> TargetPath.of(target)
        0 * _

        expect:
        result == expected

        where:
        source                      | target  | expected
        Optional.of(Mock(AddValue)) | 'name'  | true
        Optional.of(Mock(AddValue)) | 'other' | false
        Optional.empty()            | 'name'  | false
    }
}
