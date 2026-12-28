package io.github.joke.percolate.docs.setters

import com.google.testing.compile.Compilation
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * Backs the compile-time-switches page's
 * {@code percolate.helpers.*} entries. The options are about the <em>shape of what is emitted</em> rather than
 * about runtime behaviour, so they need the same fixture compiled more than once — which an ordinary
 * single-configuration compile cannot express. The real processor therefore runs through the
 * {@code compile-testing} harness once per setting, and each real generated file is materialised to
 * {@code build/generated-doc-examples/setters/} for the pages' {@code include::}s.
 */
@Tag('integration')
class SetterOptionDocExampleSpec extends Specification {

    private static final JavaFileObject HELPER_STYLE_MAPPER =
            JavaFileObjects.forResource('examples/setters/HelperStyleMapper.java')

    def 'the default helper style emits a private static helper'() {
        when:
        Compilation compilation = PercolateCompiler.compileWith(['-Apercolate.docTags=true'], HELPER_STYLE_MAPPER)
        def content = sourceOf(compilation, 'examples.setters.HelperStyleMapperImpl')
        materialise('helpers-default/HelperStyleMapperImpl.java', content)

        then:
        0 * _

        expect:
        compilation.errors().empty
        content.contains('private static Badge assembleBadge(')
    }

    def 'percolate.helpers.visibility sets the helper access modifier'() {
        when:
        Compilation compilation = PercolateCompiler.compileWith(
                ['-Apercolate.docTags=true', '-Apercolate.helpers.visibility=protected'], HELPER_STYLE_MAPPER)
        def content = sourceOf(compilation, 'examples.setters.HelperStyleMapperImpl')
        materialise('helpers-protected/HelperStyleMapperImpl.java', content)

        then:
        0 * _

        expect:
        compilation.errors().empty
        content.contains('protected static Badge assembleBadge(')
    }

    def 'percolate.helpers.visibility=package emits no access modifier at all'() {
        when:
        Compilation compilation = PercolateCompiler.compileWith(
                ['-Apercolate.helpers.visibility=package'], HELPER_STYLE_MAPPER)
        def content = sourceOf(compilation, 'examples.setters.HelperStyleMapperImpl')

        then:
        0 * _

        expect:
        compilation.errors().empty
        content.contains('static Badge assembleBadge(')
    }

    def 'percolate.helpers.static=false drops static from the helper'() {
        when:
        Compilation compilation = PercolateCompiler.compileWith(
                ['-Apercolate.docTags=true', '-Apercolate.helpers.static=false'], HELPER_STYLE_MAPPER)
        def content = sourceOf(compilation, 'examples.setters.HelperStyleMapperImpl')
        materialise('helpers-instance/HelperStyleMapperImpl.java', content)

        then:
        0 * _

        expect:
        compilation.errors().empty
        content.contains('private Badge assembleBadge(')
    }

    def 'the two helper options compose'() {
        when:
        Compilation compilation = PercolateCompiler.compileWith(
                ['-Apercolate.helpers.visibility=public', '-Apercolate.helpers.static=false'], HELPER_STYLE_MAPPER)
        def content = sourceOf(compilation, 'examples.setters.HelperStyleMapperImpl')

        then:
        0 * _

        expect:
        compilation.errors().empty
        content.contains('public Badge assembleBadge(')
    }

    def 'an unrecognised helper visibility is an error that names the permitted values'() {
        when:
        Compilation compilation = PercolateCompiler.compileWith(
                ['-Apercolate.helpers.visibility=wombat'], HELPER_STYLE_MAPPER)

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) } == [
                "the option percolate.helpers.visibility has the value 'wombat'. It takes private, package, protected or public",
        ]
    }

    private static String sourceOf(final Compilation compilation, final String qualifiedName) {
        def generated = compilation.generatedSourceFile(qualifiedName)
        assert generated.present
        generated.get().getCharContent(true).toString()
    }

    private static void materialise(final String relativePath, final String content) {
        def file = new File("build/generated-doc-examples/setters/${relativePath}")
        file.parentFile.mkdirs()
        file.text = content
    }
}
