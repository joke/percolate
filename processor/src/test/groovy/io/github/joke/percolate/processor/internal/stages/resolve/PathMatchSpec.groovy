package io.github.joke.percolate.processor.internal.stages.resolve

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element

import static io.github.joke.percolate.processor.test.Graphs.sourcePath

/** Whether source paths name the same properties. */
@Tag('unit')
class PathMatchSpec extends Specification {

    PathMatch match = new PathMatch()

    Element shared = Stub()
    Element other = Stub()

    static SourcePath.Segment segment(final String name, final Element... members) {
        new SourcePath.Segment(name, members as Set)
    }

    def 'a path starts with another one if it has all its segments'() {
        expect:
        match.startsWith(sourcePath('a.b'), sourcePath('a'))
        !match.startsWith(sourcePath('a'), sourcePath('a.b'))
        !match.startsWith(sourcePath('a.b'), sourcePath('c'))
    }

    def 'the paths #first and #second start alike: #alike, and are the same: #same'() {
        expect:
        match.isSameStart(sourcePath(first), sourcePath(second)) == alike
        match.isSamePath(sourcePath(first), sourcePath(second)) == same

        where:
        first      | second   | alike | same
        'p.a'      | 'p.a'    | true  | true
        'p.a'      | 'p.A'    | true  | true
        'p.a'      | 'p'      | true  | false
        'p.a'      | 'p.b'    | false | false
        'p.a'      | 'P.a'    | false | false
        'p.getA'   | 'p.a'    | false | false
    }

    def 'later segments that read one member are one property, and the first segment is the name of a parameter'() {
        def first = sourcePath('p.name', [], [name: shared, p: shared])

        expect:
        match.isSameStart(first, sourcePath('p.fetchName', [], [fetchName: shared]))
        !match.isSameStart(first, sourcePath('q.name', [], [q: shared, name: shared]))
    }

    def 'the segments #first and #second name the same property: #expected'() {
        expect:
        match.isSameSegment(segment(first), segment(second)) == expected

        where:
        first     | second    | expected
        'name'    | 'Name'    | true
        'getName' | 'name'    | false
        'isOpen'  | 'open'    | false
        'name'    | 'age'     | false
    }

    def 'one common member is enough'() {
        expect:
        match.isSameSegment(segment('name', shared, other), segment('getName', shared))
        !match.isSameSegment(segment('name', other), segment('getName', shared))
        !match.isSameSegment(segment('x'), segment('y'))
    }
}
