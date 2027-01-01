package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.spi.type.Member
import io.github.joke.percolate.spi.accessor.Read
import io.github.joke.percolate.spi.ResolveCtx
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element
import java.util.stream.Stream

import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.type

/** What a source path reads at each segment, and the types at its end. */
@Tag('unit')
class SourcePathsSpec extends Specification {

    ResolveCtx ctx = Mock()
    SourceReads reads = Mock()
    SourcePaths paths = new SourcePaths(reads)

    Element getter = Stub()
    Element field = Stub()

    def people = inputs(input('person', type('Person')))

    static SourceReads.Found found(final String result, final Element element) {
        def member = new Member(Member.Kind.METHOD, 'x', type(result), [], [], [] as Set, false, element)
        new SourceReads.Found(null, Read.of(member, 'x', 1, null))
    }

    static SourceReads.Found withoutMember(final String result) {
        new SourceReads.Found(null, Read.withoutMember('x', 1, null, type(result)))
    }

    static SourcePath.Segment segment(final String name, final Element... members) {
        new SourcePath.Segment(name, members as Set)
    }

    def 'a parameter has its type and reads no member'() {
        when:
        def path = paths.resolve(['person'], people, ctx)

        then:
        0 * _

        expect:
        path == new SourcePath([segment('person')], [type('Person')])
        path.names() == ['person']
    }

    def 'a segment has the members of all its reads, and each type one time'() {
        when:
        def path = paths.resolve(['person', 'name'], people, ctx)

        then:
        1 * reads.reads(type('Person'), 'name', ctx) >>
                Stream.of(found('String', getter), found('String', field), found('Text', getter))
        0 * _

        expect:
        path.segments == [segment('person'), segment('name', getter, field)]
        path.types == [type('String'), type('Text')]
        path.names() == ['person', 'name']
    }

    def 'a read without a member gives its type only'() {
        when:
        def path = paths.below(new SourcePath([segment('node')], [type('Node')]), 'x', ctx)

        then:
        1 * reads.reads(type('Node'), 'x', ctx) >> Stream.of(withoutMember('Node'))
        0 * _

        expect:
        path == new SourcePath([segment('node'), segment('x')], [type('Node')])
    }

    def 'each type of the path before is read'() {
        when:
        def path = paths.below(new SourcePath([segment('p')], [type('A'), type('B')]), 'x', ctx)

        then:
        1 * reads.reads(type('A'), 'x', ctx) >> Stream.of(found('S', getter))
        1 * reads.reads(type('B'), 'x', ctx) >> Stream.of(found('S', field))
        0 * _

        expect:
        path == new SourcePath([segment('p'), segment('x', getter, field)], [type('S')])
    }

    def 'a path that does not exist keeps its names after the wrong one'() {
        when:
        def path = paths.resolve(['person', 'fax', 'number'], people, ctx)

        then:
        1 * reads.reads(type('Person'), 'fax', ctx) >> Stream.empty()
        0 * _

        expect:
        path == new SourcePath([segment('person'), segment('fax'), segment('number')], [])
    }

    def 'a path without a parameter has no type'() {
        expect:
        paths.resolve(['nobody'], people, ctx).types == []
        paths.resolve([], people, ctx) == new SourcePath([], [])
    }
}
