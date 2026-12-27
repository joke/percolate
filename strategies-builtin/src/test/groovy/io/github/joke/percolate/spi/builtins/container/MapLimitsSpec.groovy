package io.github.joke.percolate.spi.builtins.container

import io.github.joke.percolate.spi.Place
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Rule
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/** {@link MapLimits}: the classes of the JDK that cannot hold each key or value. */
@Tag('unit')
class MapLimitsSpec extends Specification {

    static final List<String> SORTED = ['java.util.TreeMap', 'java.util.concurrent.ConcurrentSkipListMap']

    static String kindOf(final String text) {
        text.contains('Comparable') ? 'order' : text.contains('a null key') ? 'key' : 'value'
    }

    ResolveCtx ctx = Mock()
    TypeMirror keyMirror = Mock(name: 'key')
    TypeMirror valueMirror = Mock(name: 'value')

    @Subject
    MapLimits limits = new MapLimits()

    def 'a #map with a nullable key and value and a #order key has the warnings #expected'() {
        MapLimits subject = Spy()
        def key = TypeUse.nullable(keyMirror)
        def value = TypeUse.nullable(valueMirror)
        Place place = Mock()

        when:
        def texts = subject.texts(map, key, value, ctx)*.apply(place)

        then:
        (expected.size()) * place.description() >> 'here'
        (map in SORTED ? 1 : 0) * subject.isComparable(key, ctx) >> (order == 'comparable')
        _ * subject.isBroken({ it != null }, key, value, ctx) >> { callRealMethod() }
        _ * subject.text({ it != null }, map.substring(map.lastIndexOf('.') + 1), key) >> { callRealMethod() }
        _ * subject.refused({ it != null }, { it != null }, place) >> { callRealMethod() }
        _ * subject.article { it != null } >> { callRealMethod() }
        1 * subject._
        0 * _

        expect:
        texts.collect { kindOf(it) } == expected

        where:
        map                                          | order        | expected
        'java.util.TreeMap'                          | 'comparable' | ['key']
        'java.util.TreeMap'                          | 'unordered'  | ['key', 'order']
        'java.util.concurrent.ConcurrentSkipListMap' | 'unordered'  | ['key', 'value', 'order']
        'java.util.concurrent.ConcurrentHashMap'     | 'unordered'  | ['key', 'value']
        'java.util.Hashtable'                        | 'unordered'  | ['key', 'value']
        'java.util.EnumMap'                          | 'unordered'  | ['key']
        'java.util.HashMap'                          | 'unordered'  | []
        'p.TreeMap'                                  | 'unordered'  | []
    }

    def 'a part that is never null breaks no limit: #limit'() {
        when:
        def broken = limits.isBroken(limit, TypeUse.nonNull(keyMirror), TypeUse.nonNull(valueMirror), ctx)

        then:
        0 * _

        expect:
        !broken

        where:
        limit << [MapLimits.Limit.NULL_KEY, MapLimits.Limit.NULL_VALUE]
    }

    def 'each limit on null looks at its own part'() {
        expect:
        limits.isBroken(MapLimits.Limit.NULL_KEY, TypeUse.nullable(keyMirror), TypeUse.nonNull(valueMirror), ctx)
        !limits.isBroken(MapLimits.Limit.NULL_VALUE, TypeUse.nullable(keyMirror), TypeUse.nonNull(valueMirror), ctx)
        limits.isBroken(MapLimits.Limit.NULL_VALUE, TypeUse.nonNull(keyMirror), TypeUse.nullable(valueMirror), ctx)
    }

    def 'a key is comparable if it is a subtype of the raw Comparable: #comparable'() {
        TypeElement element = Mock()
        TypeMirror declared = Mock()
        TypeMirror raw = Mock()

        when:
        def found = limits.isComparable(TypeUse.nonNull(keyMirror), ctx)

        then:
        1 * ctx.typeElementNamed('java.lang.Comparable') >> element
        1 * element.asType() >> declared
        1 * ctx.erasure(declared) >> raw
        1 * ctx.isAssignable(keyMirror, raw) >> comparable
        0 * _

        expect:
        found == comparable

        where:
        comparable << [true, false]
    }

    def 'each text names the class, the part and the place'() {
        Place place = Mock()
        def key = TypeUse.nonNull(keyMirror)

        when:
        def nullKey = limits.text(MapLimits.Limit.NULL_KEY, 'TreeMap', key).apply(place)
        def nullValue = limits.text(MapLimits.Limit.NULL_VALUE, 'Hashtable', key).apply(place)
        def unordered = limits.text(MapLimits.Limit.COMPARABLE_KEY, 'TreeMap', key).apply(place)

        then:
        3 * place.description() >> "the target 'x' in map(A)"
        0 * _

        expect:
        nullKey ==
                "a TreeMap does not accept a null key, but the keys of the target 'x' in map(A) can be null. Remove" +
                ' @Nullable from the type of the key, or add a method that returns this map'
        nullValue ==
                "a Hashtable does not accept a null value, but the values of the target 'x' in map(A) can be null." +
                ' Remove @Nullable from the type of the value, or add a method that returns this map'
        unordered ==
                "a TreeMap needs keys that are Comparable, but the keys of the target 'x' in map(A) have the type" +
                " ${key.text()}. Use keys that are Comparable, or add a method that returns this map"
    }

    def 'the article of #map is #expected'() {
        expect:
        limits.article(map) == expected

        where:
        map       | expected
        'EnumMap' | 'an '
        'TreeMap' | 'a '
    }

    def 'the rule gets each warning'() {
        MapLimits subject = Spy()
        def rule = Rule.of(Rule.Kind.USE, 'x', 1, { null } as io.github.joke.percolate.spi.OperationCodegen)
        def key = TypeUse.nonNull(keyMirror)
        def value = TypeUse.nonNull(valueMirror)
        def first = { Place place -> 'first' } as java.util.function.Function
        def second = { Place place -> 'second' } as java.util.function.Function

        when:
        def warned = subject.warned(rule, 'p.Own', key, value, ctx)

        then:
        1 * subject.texts('p.Own', key, value, ctx) >> [first, second]
        1 * subject._
        0 * _

        expect:
        warned.warnings == [first, second]
    }
}
