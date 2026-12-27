package io.github.joke.percolate.processor.internal.stages.resolve

import spock.lang.Specification
import spock.lang.Tag

/** Whether source paths name the same properties. */
@Tag('unit')
class PathMatchSpec extends Specification {

    PathMatch match = new PathMatch(new SourceData(Stub(SourceReads)))

    def 'a path starts with another one if it has all its segments'() {
        expect:
        match.startsWith(['a', 'b'], ['a'])
        !match.startsWith(['a'], ['a', 'b'])
        !match.startsWith(['a', 'b'], ['c'])
    }

    def 'the paths #first and #second start alike: #alike, and are the same: #same'() {
        expect:
        match.isSameStart(first, second) == alike
        match.isSamePath(first, second) == same

        where:
        first        | second        | alike | same
        ['p', 'a']   | ['p', 'a']    | true  | true
        ['p', 'A']   | ['p', 'getA'] | true  | true
        ['p', 'a']   | ['p']         | true  | false
        ['p', 'a']   | ['p', 'b']    | false | false
        ['p', 'a']   | ['P', 'a']    | false | false
        ['isActive'] | ['active']    | false | false
    }

    def 'the segments #first and #second name the same property: #expected'() {
        expect:
        match.isSameName(first, second) == expected

        where:
        first     | second    | expected
        'name'    | 'Name'    | true
        'getName' | 'name'    | true
        'name'    | 'getName' | true
        'isOpen'  | 'open'    | true
        'issue'   | 'sue'     | false
        'getaway' | 'away'    | false
        'name'    | 'age'     | false
        'getName' | 'age'     | false
    }
}
