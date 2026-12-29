package io.github.joke.percolate.spi.builtins

import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.spi.builtins.roles.CodeTableFixture
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

/** One class with two roles is one instance: its reader and its conversion use what its constructor read. */
@Tag('integration')
class RolesInOneClassSpec extends Specification {

    def 'a reader that is also a conversion reads its table one time for a compilation with two mappers'() {
        def sources = [
                source('Greeting', 'public class Greeting { private final String text; ' +
                        'public Greeting(String text) { this.text = text; } public String getText() { return text; } }'),
                mapper('FirstMapper'),
                mapper('SecondMapper')]
        def before = CodeTableFixture.TABLE_READS.get().get()

        when:
        def compilation = PercolateCompiler.compileAll(sources)

        then:
        0 * _

        expect:
        compilation.errors().empty
        ['test.FirstMapperImpl', 'test.SecondMapperImpl'].every { name ->
            compilation.generatedSourceFile(name).get().getCharContent(true).toString().contains('"hello"')
        }
        CodeTableFixture.TABLE_READS.get().get() - before == 1
    }

    private static JavaFileObject mapper(final String name) {
        source(name, "@io.github.joke.percolate.Mapper public interface ${name} { " +
                '@io.github.joke.percolate.spi.builtins.roles.Code(target = "text", key = "greeting") Greeting map(); }')
    }

    private static JavaFileObject source(final String name, final String text) {
        JavaFileObjects.forSourceString('test.' + name, "package test; ${text}")
    }
}
