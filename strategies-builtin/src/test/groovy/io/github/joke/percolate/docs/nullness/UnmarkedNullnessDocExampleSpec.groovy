package io.github.joke.percolate.docs.nullness

import com.google.testing.compile.Compilation
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

/**
 * Backs the "Code without null marking" section of the Defaults &amp; nullness page. The same fixture is compiled once
 * for each value of {@code percolate.nullness.default}, which an ordinary single-configuration compile cannot express,
 * and each generated file is materialised to {@code build/generated-doc-examples/nullness/} for the page's
 * {@code include::}s.
 */
@Tag('integration')
class UnmarkedNullnessDocExampleSpec extends Specification {

    private static final JavaFileObject UNMARKED_MAPPER =
            JavaFileObjects.forResource('examples/nullness/UnmarkedMapper.java')

    def 'code without null marking is mapped as percolate.nullness.default=#value says'() {
        when:
        Compilation compilation = PercolateCompiler.compileWith(
                ['-Apercolate.docTags=true', "-Apercolate.nullness.default=${value}".toString()], UNMARKED_MAPPER)
        def content = compilation.generatedSourceFile('examples.nullness.UnmarkedMapperImpl').get()
                .getCharContent(true).toString()
        materialise("unmarked-${value}/UnmarkedMapperImpl.java", content)

        then:
        0 * _

        expect:
        compilation.errors().empty
        content.contains('Optional.ofNullable(order)') == defensive

        where:
        value      || defensive
        'nonnull'  || false
        'nullable' || true
    }

    private void materialise(final String relativePath, final String content) {
        def file = new File("build/generated-doc-examples/nullness/${relativePath}")
        file.parentFile.mkdirs()
        file.text = content
    }
}
