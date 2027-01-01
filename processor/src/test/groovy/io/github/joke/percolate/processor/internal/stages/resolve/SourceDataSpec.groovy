package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.spi.type.Member
import io.github.joke.percolate.spi.accessor.Read
import io.github.joke.percolate.spi.ResolveCtx
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.element.Modifier
import javax.lang.model.type.TypeKind
import java.util.stream.Stream

import static io.github.joke.percolate.processor.test.Graphs.type

/** A property of a source is asked for only if a path can read it and it is data. */
@Tag('unit')
class SourceDataSpec extends Specification {

    SourceReads reads = Mock()
    PathMatch match = Mock()
    ResolveCtx ctx = Mock()
    SourceData data = new SourceData(reads, match)

    static SourceData.Datum datum(final String name, final Member... members) {
        new SourceData.Datum(name, members.toList())
    }

    Member member(final Member.Kind kind, final String name, final Set<Modifier> modifiers = [],
                  final String result = 'String') {
        new Member(kind, name, type(result), [], [], modifiers, false, Stub(Element))
    }

    Member field(final String name, final Set<Modifier> modifiers = []) {
        member(Member.Kind.FIELD, name, modifiers)
    }

    Member method(final String name, final String result = 'String',
                  final Set<Modifier> modifiers = [Modifier.ABSTRACT]) {
        member(Member.Kind.METHOD, name, modifiers, result)
    }

    def 'the names of each type, each one time'() {
        SourceData spied = Spy(constructorArgs: [reads, match])

        when:
        def found = spied.names([type('A'), type('B')], ctx)

        then:
        1 * spied.of(type('A'), ctx) >> Stream.of('a', 'b')
        1 * spied.of(type('B'), ctx) >> Stream.of('b', 'c')
        1 * spied._
        0 * _

        expect:
        found == ['a', 'b', 'c']
    }

    def 'the class of a type is that of its value'() {
        when:
        def found = data.value(type('Optional'), ctx)

        then:
        1 * reads.value(type('Optional'), ctx) >> type('P')
        0 * _

        expect:
        found == type('P')
    }

    def 'the data of the value of a type, in the order of the properties, each datum one time'() {
        SourceData spied = Spy(constructorArgs: [reads, match])
        def fields = [field('age'), field('cache', [Modifier.TRANSIENT] as Set)]
        def full = datum('full')
        def name = datum('name')
        def age = datum('age')

        when:
        def found = spied.of(type('Optional'), ctx).toList()

        then:
        1 * reads.value(type('Optional'), ctx) >> type('P')
        1 * ctx.everyMember(type('P')) >> fields.stream()
        1 * spied.isField(fields[0]) >> true
        1 * spied.isField(fields[1]) >> false
        1 * reads.properties(type('Optional'), ctx) >> ['full', 'name', 'age']
        1 * spied.datum(type('Optional'), 'full', ctx) >> full
        1 * spied.datum(type('Optional'), 'name', ctx) >> name
        1 * spied.datum(type('Optional'), 'age', ctx) >> age
        1 * spied.isData(full, type('P'), ['age'], ctx) >> false
        1 * spied.isData(name, type('P'), ['age'], ctx) >> true
        1 * spied.isData(age, type('P'), ['age'], ctx) >> true
        1 * spied.isFirst([name, age], 0) >> true
        1 * spied.isFirst([name, age], 1) >> false
        1 * spied._
        0 * _

        expect:
        found == ['name']
    }

    def 'a property has the members of its reads, and none for a read without one'() {
        def getter = method('getName')
        def found = [Read.of(getter, 'getName()', 1, null), Read.withoutMember('get(name)', 1, null, type('String'))]

        when:
        def datum = data.datum(type('P'), 'name', ctx)

        then:
        1 * reads.reads(type('P'), 'name', ctx) >> found.stream().map { new SourceReads.Found(null, it) }
        0 * _

        expect:
        datum == this.datum('name', getter)
        datum.segment() == new SourcePath.Segment('name', [getter.element] as Set)
    }

    def '#name with a field #fields is data without a look at its reads'() {
        expect:
        data.isData(datum(name), type('P'), fields, ctx) == expected

        where:
        name   | fields        | expected
        'name' | ['age', 'name'] | true
        'URL'  | ['uRL']       | true
        'full' | ['name']      | false
        'name' | []            | false
    }

    def 'a property without a field is data if one of its reads is abstract'() {
        SourceData spied = Spy(constructorArgs: [reads, match])
        def concrete = method('name', 'String', [] as Set)
        def fetch = method('fetchName')

        when:
        def found = spied.isData(datum('name', concrete, fetch), type('P'), [], ctx)

        then:
        1 * spied.isAbstractRead(concrete, type('P'), ctx) >> false
        1 * spied.isAbstractRead(fetch, type('P'), ctx) >> true
        1 * spied._
        0 * _

        expect:
        found
    }

    def 'two names of one method are one datum, and the first one stays'() {
        def fetch = method('fetchName')
        def names = [datum('name', fetch), datum('fetchName', fetch)]

        when:
        def first = data.isFirst(names, 0)
        def second = data.isFirst(names, 1)

        then:
        1 * match.isSameSegment(names[0].segment(), names[1].segment()) >> true
        0 * _

        expect:
        first
        !second
    }

    def 'a datum that is a different property than each earlier one is first'() {
        def names = [datum('name'), datum('age')]

        when:
        def first = data.isFirst(names, 1)

        then:
        1 * match.isSameSegment(names[0].segment(), names[1].segment()) >> false
        0 * _

        expect:
        first
    }

    def '#kind with #modifiers is a field with data: #expected'() {
        expect:
        data.isField(member(kind, 'x', modifiers as Set)) == expected

        where:
        kind               | modifiers            | expected
        Member.Kind.FIELD  | [Modifier.PRIVATE]   | true
        Member.Kind.FIELD  | [Modifier.STATIC]    | false
        Member.Kind.FIELD  | [Modifier.TRANSIENT] | false
        Member.Kind.METHOD | []                   | false
    }

    def 'an abstract read is that of an abstract method that gives another value'() {
        SourceData spied = Spy(constructorArgs: [reads, match])
        def field = field('f')
        def concrete = method('a', 'String', [] as Set)
        def abstractOne = method('b')

        when:
        def none = spied.isAbstractRead(field, type('P'), ctx)
        def body = spied.isAbstractRead(concrete, type('P'), ctx)
        def found = spied.isAbstractRead(abstractOne, type('P'), ctx)

        then:
        1 * spied.isOtherValue(abstractOne, type('P'), ctx) >> true
        3 * spied._
        0 * _

        expect:
        !none
        !body
        found
    }

    def 'an abstract method without another value is no abstract read'() {
        SourceData spied = Spy(constructorArgs: [reads, match])
        def copy = method('copy')

        when:
        def found = spied.isAbstractRead(copy, type('P'), ctx)

        then:
        1 * spied.isOtherValue(copy, type('P'), ctx) >> false
        1 * spied._
        0 * _

        expect:
        !found
    }

    def 'a result of void is no value'() {
        def nothing = method('clear')

        when:
        def found = data.isOtherValue(nothing, type('P'), ctx)

        then:
        1 * ctx.kind(nothing.type) >> TypeKind.VOID
        0 * _

        expect:
        !found
    }

    def 'a result of the class itself is no value'() {
        def parent = type('P')
        def self = member(Member.Kind.METHOD, 'copy', [] as Set, 'P')
        def other = method('name')

        when:
        def copy = data.isOtherValue(self, parent, ctx)
        def name = data.isOtherValue(other, parent, ctx)

        then:
        2 * ctx.kind { it.type.toString() in ['P', 'String'] } >> TypeKind.DECLARED
        2 * ctx.erasure { it.type.toString() == 'P' } >> parent
        1 * ctx.erasure(parent) >> parent
        1 * ctx.isSameType(parent, parent) >> true
        1 * ctx.erasure(other.type) >> other.type
        1 * ctx.isSameType(other.type, parent) >> false
        0 * _

        expect:
        !copy
        name
    }
}
