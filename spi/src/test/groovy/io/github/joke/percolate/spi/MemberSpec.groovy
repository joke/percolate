package io.github.joke.percolate.spi

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.element.Modifier
import javax.lang.model.type.TypeMirror

@Tag('unit')
class MemberSpec extends Specification {

    def 'a member tells what it is: #kind'() {
        def member = new Member(kind, 'name', TypeUse.nonNull(Mock(TypeMirror)), [], [] as Set, false, Mock(Element))

        expect:
        [member.constructor, member.method, member.field] == expected

        where:
        kind                      | expected
        Member.Kind.CONSTRUCTOR   | [true, false, false]
        Member.Kind.METHOD        | [false, true, false]
        Member.Kind.FIELD         | [false, false, true]
        Member.Kind.ENUM_CONSTANT | [false, false, false]
    }

    def 'a member is static if it has the modifier: #modifiers'() {
        def member = new Member(
                Member.Kind.METHOD, 'name', TypeUse.nonNull(Mock(TypeMirror)), [], modifiers as Set, false, Mock(Element))

        expect:
        member.static == expected

        where:
        modifiers                          | expected
        [Modifier.PUBLIC]                  | false
        [Modifier.PUBLIC, Modifier.STATIC] | true
    }
}
