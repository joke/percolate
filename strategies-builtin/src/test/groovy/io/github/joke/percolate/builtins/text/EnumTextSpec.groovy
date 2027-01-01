package io.github.joke.percolate.builtins.text

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.type.Member
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.type.TypeUse
import io.github.joke.percolate.builtins.test.Rendering
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror
import javax.lang.model.type.TypeVisitor

/** The text of an enum is the name of its constant. */
@Tag('unit')
class EnumTextSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror mirror = Mock()
    TypeUse type = TypeUse.nonNull(mirror)
    EnumText form = new EnumText()

    def 'it is the form of each enum: #matching'() {
        when:
        def matches = form.matches(type, ctx)

        then:
        1 * ctx.isEnum(type) >> matching
        0 * _

        expect:
        matches == matching

        where:
        matching << [true, false]
    }

    def 'the literal of #text is the constant of this name: #expected'() {
        Member constant = Mock()
        Member method = Mock()
        EnumText spy = Spy()

        when:
        def literal = spy.literal(text, type, ctx)

        then:
        1 * ctx.members(type) >> [method, constant].stream()
        1 * method.kind >> Member.Kind.METHOD
        1 * constant.kind >> Member.Kind.ENUM_CONSTANT
        1 * constant.name >> 'ACTIVE'
        calls * spy.typeName(type) >> CodeBlock.of('Status')
        1 * spy._
        0 * _

        expect:
        literal.map { it.toString() }.orElse(null) == expected

        where:
        text     | calls | expected
        'ACTIVE' | 1     | 'Status.ACTIVE'
        'ACTIV'  | 0     | null
        'active' | 0     | null
    }

    def 'a value becomes a text with name, which no enum can override'() {
        when:
        def text = form.toText(type, ctx).get()

        then:
        0 * _

        expect:
        Rendering.text(text, Rendering.of('value')) == 'value.name()'
    }

    def 'a text becomes a constant with valueOf'() {
        EnumText spy = Spy()

        when:
        def value = Rendering.text(spy.fromText(type, ctx).get(), Rendering.of('text'))

        then:
        1 * spy.typeName(type) >> CodeBlock.of('Status')
        1 * spy._
        0 * _

        expect:
        value == 'Status.valueOf(text)'
    }

    def 'the name of the type is its type name'() {
        when:
        def name = form.typeName(type).toString()

        then:
        1 * mirror.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('com.example', 'Status')
        0 * _

        expect:
        name == 'com.example.Status'
    }
}
