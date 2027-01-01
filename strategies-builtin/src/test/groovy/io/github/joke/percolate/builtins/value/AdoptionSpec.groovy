package io.github.joke.percolate.builtins.value

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.container.Presence
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.builtins.container.OptionalContainer
import io.github.joke.percolate.builtins.test.Rendering
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/** {@link Adoption}: how one presence type takes the value of another one. */
@Tag('unit')
class AdoptionSpec extends Specification {

    TypeMirror value = Mock(name: 'value')

    @Subject
    Adoption adoption = new Adoption()

    def 'the same presence type gives its container as it is'() {
        Presence type = Mock()

        when:
        def code = adoption.adopter(type, type, TypeUse.nonNull(value))

        then:
        0 * _

        expect:
        Rendering.text(code, Rendering.of('o')) == 'o'
    }

    def 'another presence type is adopted only if its value can be read: #readable'() {
        Presence from = Mock()

        when:
        def adoptable = adoption.isAdoptable(from, new OptionalContainer())

        then:
        1 * from.valueOrNull() >> (readable ? Optional.of(Mock(Codegen)) : Optional.empty())
        0 * _

        expect:
        adoptable == readable

        where:
        readable << [true, false]
    }

    def 'the same presence type is adopted without a question'() {
        Presence type = Mock()

        when:
        def adoptable = adoption.isAdoptable(type, type)

        then:
        0 * _

        expect:
        adoptable
    }

    def 'a flattened value of another presence type is adopted before the mapping'() {
        def from = new OptionalContainer()
        Presence to = Mock()
        Codegen adopted = Mock()
        Codegen flat = Mock()
        Codegen chained = Mock()

        when:
        def code = adoption.mapped(from, to, true, TypeUse.nonNull(value), TypeUse.nonNull(value))

        then:
        1 * to.adopt(from) >> adopted
        1 * to.flatMap() >> flat
        1 * flat.after(adopted) >> chained
        0 * _

        expect:
        code.is(chained)
    }

    def 'a presence type is adopted as it is if it has no inferred read'() {
        Presence from = Mock()

        when:
        def readable = adoption.readable(from, TypeUse.nonNull(value))

        then:
        1 * from.valueOrNull() >> Optional.empty()
        1 * from.asOptional() >> Optional.empty()
        0 * _

        expect:
        readable.is(from)
    }

    def 'a presence type with an inferred read is adopted with a cast for its content'() {
        Presence from = Mock()
        Codegen read = Mock()
        TypeMirror content = Mock()
        Adoption spy = Spy()

        when:
        def readable = spy.readable(from, TypeUse.nonNull(content))

        then:
        1 * from.valueOrNull() >> Optional.of(read)
        1 * spy.isInferredRead(Optional.of(read)) >> true
        1 * spy._
        1 * content.accept({ it != null }, null) >> ClassName.get(String)
        0 * _

        expect:
        readable instanceof CastPresence
    }

    def 'a read is inferred by its form: #form'() {
        Codegen read = Mock()

        when:
        def inferred = adoption.isInferredRead(Optional.of(read))

        then:
        1 * read.form() >> form
        0 * _

        expect:
        inferred == expected

        where:
        form                    | expected
        Codegen.Form.INFERRED   | true
        Codegen.Form.EXPRESSION | false
    }

    def 'a presence type with an inferred read only as an Optional is adopted with a cast'() {
        Presence from = Mock()
        Codegen read = Mock()
        TypeMirror content = Mock()
        Adoption spy = Spy()

        when:
        def readable = spy.readable(from, TypeUse.nonNull(content))

        then:
        1 * from.valueOrNull() >> Optional.empty()
        1 * from.asOptional() >> Optional.of(read)
        1 * spy.isInferredRead(Optional.empty()) >> false
        1 * spy.isInferredRead(Optional.of(read)) >> true
        1 * spy._
        1 * content.accept({ it != null }, null) >> ClassName.get(String)
        0 * _

        expect:
        readable instanceof CastPresence
    }
}
