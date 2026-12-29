package io.github.joke.percolate.docs.extending

import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * Backs the part of the manual's Extending (SPI) page about generated code. {@link CrateContainer} and
 * {@link TaggedMapping} are registered only on this module's test classpath.
 */
@Tag('integration')
class GeneratedCodeDocExampleSpec extends Specification {

    def 'the example #mapper compiles to the code that the page shows'() {
        def sources = types.collect { JavaFileObjects.forResource("examples/extending/${it}.java") }

        when:
        def compilation = PercolateCompiler.compileWith(
                ['-Apercolate.docTags=true'], sources as javax.tools.JavaFileObject[])
        def content = compilation.generatedSourceFile("examples.extending.${mapper}Impl")
                .get().getCharContent(true).toString()
        def file = new File("build/generated-doc-examples/extending/${mapper}Impl.java")
        file.parentFile.mkdirs()
        file.text = content

        then:
        0 * _

        expect:
        compilation.errors().empty
        content.contains(expected)

        where:
        mapper         | types                                   | expected
        'CrateMapper'  | ['CrateMapper']                         | '(Crate<String>) new CrateImpl<>('
        'TaggedMapper' | ['Tagged', 'TaggedMapper']              | 'return Tagged.of(source.tag(), '
    }
}
