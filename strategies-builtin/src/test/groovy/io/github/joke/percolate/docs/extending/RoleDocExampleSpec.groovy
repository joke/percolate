package io.github.joke.percolate.docs.extending

import com.google.testing.compile.Compilation
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * Backs the manual's Extending (SPI) page sections on {@code Conversion} and {@code Accessor}. {@link DurationSeconds}
 * and {@link FetchAccessor} are registered only on this module's test classpath.
 */
@Tag('integration')
class RoleDocExampleSpec extends Specification {

    def 'an accessor reads the segment and a conversion converts it'() {
        def sources = ['Timer', 'Timing', 'TimingMapper'].collect {
            JavaFileObjects.forResource("examples/extending/${it}.java")
        }

        when:
        Compilation compilation = PercolateCompiler.compileWith(
                ['-Apercolate.docTags=true'], sources as javax.tools.JavaFileObject[])
        def content = compilation.generatedSourceFile('examples.extending.TimingMapperImpl')
                .get().getCharContent(true).toString()
        def file = new File('build/generated-doc-examples/extending/TimingMapperImpl.java')
        file.parentFile.mkdirs()
        file.text = content

        then:
        0 * _

        expect:
        compilation.errors().empty
        content.contains('fetchTimeout()')
        content.contains('getSeconds()')
    }
}
