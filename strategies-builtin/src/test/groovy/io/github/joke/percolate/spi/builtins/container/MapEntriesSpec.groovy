package io.github.joke.percolate.spi.builtins.container

import java.util.function.UnaryOperator
import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.EntryRenderContext
import io.github.joke.percolate.spi.ScopeBody
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/** {@link MapEntries}: the code of a map mapping. */
@Tag('unit')
class MapEntriesSpec extends Specification {

    TypeMirror result = Mock()
    EntryRenderContext context = Mock()

    @Subject
    MapEntries entries = new MapEntries(result, CodeBlock.of('Own::new'), { it } as UnaryOperator<CodeBlock>)

    static ScopeBody body(final String value, final String declaration = null) {
        def declarations = CodeBlock.builder()
        if (declaration) {
            declarations.addStatement(declaration)
        }
        new ScopeBody(declarations.build(), CodeBlock.of(value))
    }

    def 'the key and the value are read from the entry'() {
        expect:
        entries.key('entry').toString() == 'entry.getKey()'
        entries.value('entry').toString() == 'entry.getValue()'
    }

    def 'the converted entries are collected into the created class'() {
        UnaryOperator<CodeBlock> seal = { CodeBlock.of('seal($L)', it) }
        MapEntries subject = Spy(constructorArgs: [result, CodeBlock.of('Own::new'), seal])

        when:
        def code = CodeBlock.of('$L\n', subject.weave(context)).toString()

        then:
        1 * context.source() >> CodeBlock.of('prices')
        1 * subject.put(context) >> CodeBlock.of('accumulator')
        1 * result.accept({ it != null }, null) >> ClassName.get('p', 'Own')
        1 * subject._
        0 * _

        expect:
        code == 'seal(prices.entrySet().stream().<p.Own>collect(Own::new, accumulator, java.util.Map::putAll))\n'
    }

    def 'bodies without variables give a lambda with one expression'() {
        when:
        def code = entries.put(context).toString()

        then:
        1 * context.key() >> body('k(entry.getKey())')
        1 * context.value() >> body('v(entry.getValue())')
        2 * context.result() >> 'map'
        1 * context.entry() >> 'entry'
        0 * _

        expect:
        code == '(map, entry) -> map.put(k(entry.getKey()), v(entry.getValue()))'
    }

    def 'the variables of #name stand before the put in a block'() {
        when:
        def code = CodeBlock.builder().addStatement('call($L)', entries.put(context)).build().toString()

        then:
        1 * context.key() >> body('k', key)
        1 * context.value() >> body('v', value)
        2 * context.result() >> 'map'
        1 * context.entry() >> 'entry'
        0 * _

        expect:
        code.replaceAll(/\s+/, ' ') == "call((map, entry) -> { ${statements}map.put(k, v); }); "

        where:
        name           | key       | value     | statements
        'the key'      | 'var a=1' | null      | 'var a=1; '
        'the value'    | null      | 'var b=2' | 'var b=2; '
        'both of them' | 'var a=1' | 'var b=2' | 'var a=1; var b=2; '
    }
}
