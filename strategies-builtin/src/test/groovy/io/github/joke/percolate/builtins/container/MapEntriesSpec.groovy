package io.github.joke.percolate.builtins.container

import java.util.function.UnaryOperator
import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.spi.code.Body
import io.github.joke.percolate.spi.code.CodeContext
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/** {@link MapEntries}: the code of a map mapping. */
@Tag('unit')
class MapEntriesSpec extends Specification {

    TypeMirror result = Mock()
    CodeContext context = Mock()
    Body key = Mock()
    Body value = Mock()

    @Subject
    MapEntries entries = new MapEntries(result, CodeBlock.of('Own::new'), { it } as UnaryOperator<CodeBlock>)

    static CodeBlock declared(final String declaration) {
        def declarations = CodeBlock.builder()
        if (declaration) {
            declarations.addStatement(declaration)
        }
        declarations.build()
    }

    def 'the converted entries are collected into the created class, with keys and values read from the entry'() {
        UnaryOperator<CodeBlock> seal = { CodeBlock.of('seal($L)', it) }
        MapEntries subject = Spy(constructorArgs: [result, CodeBlock.of('Own::new'), seal])

        when:
        def code = CodeBlock.of('$L\n', subject.render(context)).toString()

        then:
        1 * context.value() >> CodeBlock.of('prices')
        1 * context.newName(result) >> 'map'
        1 * context.newName('entry') >> 'entry_'
        1 * context.body('key') { it.toString() == 'entry_.getKey()' } >> key
        1 * context.body('value') { it.toString() == 'entry_.getValue()' } >> value
        1 * subject.put('map', 'entry_', key, value) >> CodeBlock.of('accumulator')
        1 * result.accept({ it != null }, null) >> ClassName.get('p', 'Own')
        1 * subject._
        0 * _

        expect:
        code == 'seal(prices.entrySet().stream().<p.Own>collect(Own::new, accumulator, java.util.Map::putAll))\n'
    }

    def 'bodies without variables give a lambda with one expression'() {
        when:
        def code = entries.put('map', 'entry', key, value).toString()

        then:
        1 * key.value() >> CodeBlock.of('k(entry.getKey())')
        1 * value.value() >> CodeBlock.of('v(entry.getValue())')
        1 * key.declarations() >> declared(null)
        1 * value.declarations() >> declared(null)
        0 * _

        expect:
        code == '(map, entry) -> map.put(k(entry.getKey()), v(entry.getValue()))'
    }

    def 'the variables of #name stand before the put in a block'() {
        when:
        def code = CodeBlock.builder()
                .addStatement('call($L)', entries.put('map', 'entry', key, value))
                .build()
                .toString()

        then:
        1 * key.value() >> CodeBlock.of('k')
        1 * value.value() >> CodeBlock.of('v')
        2 * key.declarations() >> declared(ofKey)
        values * value.declarations() >> declared(ofValue)
        0 * _

        expect:
        code.replaceAll(/\s+/, ' ') == "call((map, entry) -> { ${statements}map.put(k, v); }); "

        where:
        name           | ofKey     | ofValue   | values | statements
        'the key'      | 'var a=1' | null      | 1      | 'var a=1; '
        'the value'    | null      | 'var b=2' | 2      | 'var b=2; '
        'both of them' | 'var a=1' | 'var b=2' | 1      | 'var a=1; var b=2; '
    }
}
