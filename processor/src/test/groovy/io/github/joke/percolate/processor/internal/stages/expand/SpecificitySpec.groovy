package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.spi.ResolveCtx
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror
import javax.lang.model.util.Types

/**
 * Which of several candidates is the most specific one.
 */
@Tag('unit')
class SpecificitySpec extends Specification {

    ResolveCtx ctx = Mock()
    Types types = Mock()
    TypeUse general = TypeUse.nonNull(Mock(TypeMirror, name: 'general'))
    TypeUse specific = TypeUse.nonNull(Mock(TypeMirror, name: 'specific'))

    @Subject
    Specificity specificity = new Specificity(types)

    def 'the candidates with no more specific one are left'() {
        Specificity spied = Spy(constructorArgs: [types])
        def parameters = { [a: it] }

        when:
        def found = spied.mostSpecific([general, specific], parameters, ctx)

        then:
        _ * spied.isMoreSpecific([a: general], [a: general], ctx) >> false
        _ * spied.isMoreSpecific([a: specific], [a: general], ctx) >> true
        _ * spied.isMoreSpecific([a: general], [a: specific], ctx) >> false
        _ * spied.isMoreSpecific([a: specific], [a: specific], ctx) >> false
        1 * spied._
        0 * _

        expect:
        found == [specific]
    }

    def 'a subtype is what the compiler says it is: #cause'() {
        when:
        def result = specificity.isSubtype(specific, general)

        then:
        1 * types.isSubtype(specific.type, general.type) >> answer
        0 * _

        expect:
        result == answer

        where:
        cause                              | answer
        'an int is a subtype of a long'    | true
        'a raw List is none of a List<A>'  | false
    }

    def 'parameters are the same if their names and their types are: #second'() {
        when:
        def same = specificity.isSame([a: general], [(name): general], ctx)

        then:
        asked * ctx.isSameType(general, general) >> answer
        0 * _

        expect:
        same == expected

        where:
        second         | name | asked | answer | expected
        'the same'     | 'a'  | 1     | true   | true
        'another type' | 'a'  | 1     | false  | false
        'another name' | 'b'  | 0     | false  | false
    }

    def 'candidates with other names are never more specific'() {
        when:
        def result = specificity.isMoreSpecific([a: specific], [b: general], ctx)

        then:
        0 * _

        expect:
        !result
    }

    def 'one is more specific if each parameter is a subtype and not all are the same: #cause'() {
        Specificity spied = Spy(constructorArgs: [types])
        def first = [a: specific, b: general]
        def second = [a: general, b: general]

        when:
        def result = spied.isMoreSpecific(first, second, ctx)

        then:
        1 * spied.isSame(first, second, ctx) >> same
        _ * spied.isSubtype(specific, general) >> subtype
        _ * spied.isSubtype(general, general) >> true
        1 * spied._
        0 * _

        expect:
        result == expected

        where:
        cause                  | same  | subtype | expected
        'one is a subtype'     | false | true    | true
        'one is no subtype'    | false | false   | false
        'all are the same'     | true  | true    | false
    }
}
