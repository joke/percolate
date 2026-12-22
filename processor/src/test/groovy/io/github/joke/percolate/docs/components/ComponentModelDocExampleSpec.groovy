package io.github.joke.percolate.docs.components

import com.google.testing.compile.Compilation
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.processor.PercolateProcessor
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag
import spock.lang.TempDir

import javax.tools.Diagnostic
import javax.tools.DiagnosticCollector
import javax.tools.JavaFileObject
import javax.tools.ToolProvider
import java.nio.file.Path

/**
 * The component models end to end: the real processor, the real annotation types of each framework, and the
 * generated source the manual's dependency injection page includes. No test starts a DI framework.
 */
@Tag('integration')
class ComponentModelDocExampleSpec extends Specification {

    private static final JavaFileObject PRODUCT_MAPPER =
            JavaFileObjects.forResource('examples/switches/ProductMapper.java')
    private static final String PRODUCT_MAPPER_IMPL = 'examples.switches.ProductMapperImpl'

    @TempDir
    Path output

    def 'the #model model annotates the class and the constructor'() {
        when:
        Compilation compilation = compile(model)
        def content = sourceOf(compilation, PRODUCT_MAPPER_IMPL)

        then:
        0 * _

        expect:
        compilation.errors().empty
        content.readLines().findAll { it.startsWith('import ') && !it.startsWith('import java.lang.') } as Set ==
                imports.collect { "import ${it};".toString() } as Set
        content.contains("\"io.github.joke.percolate\")\n${classAnnotations}public class ProductMapperImpl")
        content.contains("\n${constructorAnnotations}  public ProductMapperImpl()")

        and:
        materialise("${model}/ProductMapperImpl.java", content)

        where:
        model     | classAnnotations | constructorAnnotations | imports
        'spring'  | '@Component\n'   | ''                     | ['javax.annotation.processing.Generated',
                                                                 'org.springframework.stereotype.Component']
        'jakarta' | '@Singleton\n'   | '  @Inject\n'          | ['javax.annotation.processing.Generated',
                                                                 'jakarta.inject.Inject', 'jakarta.inject.Singleton']
        'javax'   | '@Singleton\n'   | '  @Inject\n'          | ['javax.annotation.processing.Generated',
                                                                 'javax.inject.Inject', 'javax.inject.Singleton']
        'cdi'     | '@Dependent\n'   | '  @Inject\n'          | ['javax.annotation.processing.Generated',
                                                                 'jakarta.enterprise.context.Dependent',
                                                                 'jakarta.inject.Inject']
    }

    def 'a DI model injects the used types through one constructor'() {
        when:
        Compilation compilation = PercolateCompiler.compileWith(
                ['-Apercolate.component.model=jakarta'], JavaFileObjects.forResource('examples/used/OrderMapper.java'))
        def content = sourceOf(compilation, 'examples.used.OrderMapperImpl')

        then:
        0 * _

        expect:
        compilation.errors().empty
        content.contains('@Inject\n  public OrderMapperImpl(DateHelper dateHelper)')
        !content.contains('public OrderMapperImpl()')

        and:
        materialise('used/OrderMapperImpl.java', content)
    }

    def 'the output without the option equals the output of the default model, for #options'() {
        when:
        Compilation absent = PercolateCompiler.compile(PRODUCT_MAPPER)
        Compilation selected = PercolateCompiler.compileWith(options, PRODUCT_MAPPER)
        def content = sourceOf(selected, PRODUCT_MAPPER_IMPL)

        then:
        0 * _

        expect:
        content == sourceOf(absent, PRODUCT_MAPPER_IMPL)
        content.count('@Generated') == 1
        !content.contains('@Inject')

        where:
        options << [['-Apercolate.component.model=default'], ['-Apercolate.component.model=']]
    }

    def 'the selection applies to each mapper of the compilation'() {
        when:
        Compilation compilation = PercolateCompiler.compileWith(
                ['-Apercolate.component.model=Spring'], PRODUCT_MAPPER, secondMapper())

        then:
        0 * _

        expect:
        compilation.errors().empty
        sourceOf(compilation, PRODUCT_MAPPER_IMPL).contains('@Component')
        sourceOf(compilation, 'examples.second.SecondMapperImpl').contains('@Component')
    }

    def 'an unknown token fails the compilation and writes no mapper'() {
        when:
        def errors = errorsWritingTo(classpath(), '-Apercolate.component.model=sprnig')

        then:
        0 * _

        expect:
        errors == [
                "unknown component model 'sprnig' in option percolate.component.model: " +
                        'accepted values are default, spring, jakarta, javax, cdi'
        ]
        !output.resolve('examples/switches/ProductMapperImpl.java').toFile().exists()
    }

    def 'an annotation that is not on the classpath fails the compilation and writes no mapper'() {
        when:
        def errors = errorsWritingTo(
                classpath().findAll { !it.contains('spring-') }, '-Apercolate.component.model=spring')

        then:
        0 * _

        expect:
        errors == [
                "component model 'spring' needs org.springframework.stereotype.Component, " +
                        'which is not on the compile classpath'
        ]
        !output.resolve('examples/switches/ProductMapperImpl.java').toFile().exists()
    }

    private static List<String> classpath() {
        System.getProperty('java.class.path').split(File.pathSeparator) as List
    }

    private static Compilation compile(final String model) {
        PercolateCompiler.compileWith(["-Apercolate.component.model=${model}".toString()], PRODUCT_MAPPER)
    }

    private static JavaFileObject secondMapper() {
        PercolateCompiler.source(
                'examples.second.SecondMapper',
                'package examples.second;',
                '',
                '@io.github.joke.percolate.Mapper',
                'public interface SecondMapper {',
                '    String map(String value);',
                '}')
    }

    private static String sourceOf(final Compilation compilation, final String qualifiedName) {
        def generated = compilation.generatedSourceFile(qualifiedName)
        assert generated.present
        generated.get().getCharContent(true).toString()
    }

    private static void materialise(final String relativePath, final String content) {
        def file = new File("build/generated-doc-examples/components/${relativePath}")
        file.parentFile.mkdirs()
        file.text = content
    }

    // javac directly, not compile-testing: that one hides the generated files of a failed compilation.
    private List<String> errorsWritingTo(final List<String> classpath, final String option) {
        def diagnostics = new DiagnosticCollector<JavaFileObject>()
        def task = ToolProvider.systemJavaCompiler.getTask(
                null, null, diagnostics,
                ['-classpath', classpath.join(File.pathSeparator), '-s', output.toString(), '-d', output.toString(),
                 option],
                null, [PRODUCT_MAPPER])
        task.processors = [new PercolateProcessor()]
        task.call()
        diagnostics.diagnostics.findAll { it.kind == Diagnostic.Kind.ERROR }*.getMessage(Locale.ROOT)
    }
}
