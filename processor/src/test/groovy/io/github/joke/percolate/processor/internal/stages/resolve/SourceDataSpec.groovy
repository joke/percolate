package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.spi.Member
import io.github.joke.percolate.spi.ResolveCtx
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeKind
import javax.lang.model.element.Element
import javax.lang.model.element.Modifier
import java.util.stream.Stream

import static io.github.joke.percolate.processor.test.Graphs.type

/** A property of a source is asked for only if a path can read it and it is data. */
@Tag('unit')
class SourceDataSpec extends Specification {

    SourceReads reads = Mock()
    ResolveCtx ctx = Mock()
    SourceData data = new SourceData(reads)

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
        SourceData spied = Spy(constructorArgs: [reads])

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

    def 'the data of the value of a type, in the order of the properties that a path can read'() {
        def full = method('getFull', 'String', [] as Set)

        when:
        def found = data.of(type('Optional'), ctx).toList()

        then:
        1 * reads.properties(type('Optional'), ctx) >> ['full', 'name', 'age']
        1 * reads.value(type('Optional'), ctx) >> type('P')
        1 * ctx.everyMember(type('P')) >> Stream.of(field('age'), full, field('name'))
        0 * _

        expect:
        found == ['name', 'age']
    }

    def 'a field is data, and an abstract accessor under its property or its name'() {
        SourceData spied = Spy(constructorArgs: [reads])
        def age = field('age')
        def accessor = method('getName')
        def abstractOther = method('other')

        when:
        def plain = spied.candidates(age, type('P'), ctx).toList()
        def read = spied.candidates(accessor, type('P'), ctx).toList()
        def other = spied.candidates(abstractOther, type('P'), ctx).toList()

        then:
        1 * spied.isField(age) >> true
        1 * spied.isField(accessor) >> false
        1 * spied.isAbstractAccessor(accessor, type('P'), ctx) >> true
        1 * spied.propertyOf('getName') >> 'name'
        1 * spied.isField(abstractOther) >> false
        1 * spied.isAbstractAccessor(abstractOther, type('P'), ctx) >> false
        3 * spied._
        0 * _

        expect:
        plain == [['age']]
        read == [['name', 'getName']]
        other == []
    }

    def 'a datum is asked for under the first of its names that a path can read'() {
        expect:
        data.isAsked(property, [['name', 'getName'], ['age']], properties) == asked

        where:
        property  | properties          | asked
        'name'    | ['name', 'getName'] | true
        'getName' | ['name', 'getName'] | false
        'getName' | ['getName']         | true
        'Age'     | ['Age']             | true
        'other'   | ['other']           | false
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

    def 'an abstract accessor is a method without parameters that gives another value'() {
        SourceData spied = Spy(constructorArgs: [reads])
        def concrete = method('a', 'String', [] as Set)
        def abstractOne = method('b')

        when:
        def none = spied.isAbstractAccessor(field('f'), type('P'), ctx)
        def body = spied.isAbstractAccessor(concrete, type('P'), ctx)
        def found = spied.isAbstractAccessor(abstractOne, type('P'), ctx)

        then:
        1 * spied.isOtherValue(abstractOne, type('P'), ctx) >> true
        3 * spied._
        0 * _

        expect:
        !none
        !body
        found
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

    def 'the property of #accessor is #expected'() {
        expect:
        data.propertyOf(accessor) == expected

        where:
        accessor  | expected
        'getName' | 'name'
        'isOpen'  | 'open'
        'getURL'  | 'uRL'
        'getter'  | 'getter'
        'get'     | 'get'
        'island'  | 'island'
        'name'    | 'name'
    }
}
