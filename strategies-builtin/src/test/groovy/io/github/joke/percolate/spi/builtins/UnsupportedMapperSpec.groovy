package io.github.joke.percolate.spi.builtins

import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * A mapper or a method of a shape that percolate cannot implement is refused with the reason.
 */
@Tag('integration')
class UnsupportedMapperSpec extends Specification {

    def '#name is refused with a reason'() {
        def source = PercolateCompiler.source(
                'examples.M',
                'package examples;',
                'import java.util.List;',
                "@io.github.joke.percolate.Mapper public interface ${mapper} { ${method} }")

        when:
        def compilation = PercolateCompiler.compile(source)

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) } == [error]

        where:
        name               | mapper | method                       | error
        'a generic method' | 'M'    | '<X> List<X> copy(List<X> s);' |
                "'copy': a mapper method cannot have type parameters. Declare a method with the types that you need"
        'a void method'    | 'M'    | 'void update(String s);'     |
                "'update': a mapper method cannot return void. Declare a method that returns the result"
        'a generic mapper' | 'M<X>' | 'List<X> copy(List<X> s);'   |
                'a mapper cannot have type parameters. Declare a mapper with the types that you need'
    }
}
