package io.github.joke.percolate

import com.google.testing.compile.Compiler
import com.google.testing.compile.JavaFileObjects
import spock.lang.Specification
import spock.lang.Tag

@Tag('unit')
class MapSubtypeSpec extends Specification {

    def '@MapSubtype is repeatable on a method'() {
        def source = JavaFileObjects.forSourceLines('examples.SubtypeMethod',
                'package examples;',
                'import io.github.joke.percolate.MapSubtype;',
                'interface SubtypeMethod {',
                '    @MapSubtype(source = Integer.class, target = Long.class)',
                '    @MapSubtype(source = Double.class, target = Float.class)',
                '    Number convert(Number number);',
                '}')

        when:
        def compilation = Compiler.javac().withOptions('-proc:none').compile(source)

        then:
        0 * _

        expect:
        compilation.errors().empty
    }
}
