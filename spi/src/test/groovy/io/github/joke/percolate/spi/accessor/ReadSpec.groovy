package io.github.joke.percolate.spi.accessor

import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.type.Member
import io.github.joke.percolate.spi.type.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element
import javax.lang.model.type.TypeMirror

@Tag('unit')
class ReadSpec extends Specification {

    TypeUse type = TypeUse.nonNull(Mock(TypeMirror))
    Codegen codegen = Mock()
    Element element = Mock()

    Member member() {
        new Member(Member.Kind.METHOD, 'fetchName', type, [], [], [] as Set, false, element)
    }

    def 'the read of a member has its type as the result, and stands at its declaration'() {
        def member = member()

        when:
        def read = Read.of(member, 'fetchName()', 3, codegen)

        then:
        0 * _

        expect:
        verifyAll(read) {
            label == 'fetchName()'
            weight == 3
            it.codegen.is(this.codegen)
            result.is(type)
            it.member.get().is(member)
            Subjects.resolve(subject, Mock(Element)).element.is(element)
        }
    }

    def 'a read without a member has the stated result and no declaration'() {
        when:
        def read = Read.withoutMember('get(x)', 2, codegen, type)

        then:
        0 * _

        expect:
        verifyAll(read) {
            label == 'get(x)'
            weight == 2
            it.codegen.is(this.codegen)
            result.is(type)
            it.member.empty
            subject == Subjects.none()
        }
    }

    def 'reads are equal if they say the same about the same member'() {
        def first = member()
        def read = Read.of(first, 'fetchName()', 3, codegen)

        expect:
        read == Read.of(first, 'fetchName()', 3, codegen)
        read != Read.withoutMember('fetchName()', 3, codegen, type)
    }

    def 'a different result keeps the rest of the read'() {
        def other = TypeUse.nullable(type.type)
        def member = member()

        when:
        def read = Read.of(member, 'fetchName()', 3, codegen).withResult(other)

        then:
        0 * _

        expect:
        verifyAll(read) {
            result.is(other)
            it.member.get().is(member)
            label == 'fetchName()'
            weight == 3
            it.codegen.is(this.codegen)
        }
    }
}
