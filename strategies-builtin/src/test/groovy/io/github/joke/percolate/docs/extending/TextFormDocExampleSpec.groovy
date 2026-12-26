package io.github.joke.percolate.docs.extending

import com.google.testing.compile.Compilation
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * Backs the manual's Extending (SPI) page section on {@code TextForm}. {@link MoneyText} is registered only on this
 * module's test classpath, so the example is compiled through the {@code compile-testing} harness.
 */
@Tag('integration')
class TextFormDocExampleSpec extends Specification {

    def 'a form gives a source, a target and a constant of its type'() {
        def sources = ['Money', 'Order', 'Receipt', 'PriceMapper'].collect {
            JavaFileObjects.forResource("examples/extending/${it}.java")
        }

        when:
        Compilation compilation = PercolateCompiler.compileWith(
                ['-Apercolate.docTags=true'], sources as javax.tools.JavaFileObject[])
        def content = compilation.generatedSourceFile('examples.extending.PriceMapperImpl')
                .get().getCharContent(true).toString()
        def file = new File('build/generated-doc-examples/extending/PriceMapperImpl.java')
        file.parentFile.mkdirs()
        file.text = content

        then:
        0 * _

        expect:
        compilation.errors().empty
        content.contains('Money.parse(order.total)')
        content.contains('order.paid.format()')
        content.contains('Money.parse("5 EUR")')
    }
}
