package io.github.joke.percolate.spi.builtins.text

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.Member
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TypeUse
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror
import javax.lang.model.type.TypeVisitor

/** The text of an enum is the name of its constant. */
@Tag('unit')
class EnumTextSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror type = Mock()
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
        1 * ctx.members(TypeUse.nonNull(type)) >> [method, constant].stream()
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
        def text = form.toText(CodeBlock.of('value'), type, ctx).get()

        then:
        0 * _

        expect:
        CodeBlock.of('$L\n', text).toString() == 'value.name()\n'
    }

    def 'a text becomes a constant with valueOf'() {
        EnumText spy = Spy()

        when:
        def value = spy.fromText(CodeBlock.of('text'), type, ctx).get()

        then:
        1 * spy.typeName(type) >> CodeBlock.of('Status')
        1 * spy._
        0 * _

        expect:
        value.toString() == 'Status.valueOf(text)'
    }

    def 'the name of the type is its type name'() {
        when:
        def name = form.typeName(type).toString()

        then:
        1 * type.accept({ it instanceof TypeVisitor }, null) >> ClassName.get('com.example', 'Status')
        0 * _

        expect:
        name == 'com.example.Status'
    }
}
