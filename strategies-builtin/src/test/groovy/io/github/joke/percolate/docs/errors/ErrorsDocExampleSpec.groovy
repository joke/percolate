package io.github.joke.percolate.docs.errors

import com.google.testing.compile.Compilation
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * Backs the manual's page about errors. Each mapper fails to compile, so it is compiled through the
 * {@code compile-testing} harness, and the page includes the error text that this spec writes.
 */
@Tag('integration')
class ErrorsDocExampleSpec extends Specification {

    def 'the error of #mapper starts with #code and leads to the gap'() {
        when:
        Compilation compilation = PercolateCompiler.compileWith(
                ['--release', '17'], JavaFileObjects.forResource("examples/errors/${mapper}.java"))
        def error = compilation.errors().first().getMessage(null)
        def file = new File("build/generated-doc-examples/errors/${mapper}.txt")
        file.parentFile.mkdirs()
        file.text = "${error}\n"

        then:
        0 * _

        expect:
        compilation.errors().size() == 1
        error.startsWith("[percolate:${code}] ")
        error.contains(gap)

        where:
        mapper         | code            | gap
        'OrderMapper'  | 'no-conversion' | "Add a method such as 'examples.errors.OrderMapper.Money convert(java.lang.String source)'"
        'StatusMapper' | 'refused'       | 'PAUSED'
        'BasketMapper' | 'no-conversion' | "Add a method such as 'examples.errors.BasketMapper.Position convert(examples.errors.BasketMapper.Item source)'"
    }
}
