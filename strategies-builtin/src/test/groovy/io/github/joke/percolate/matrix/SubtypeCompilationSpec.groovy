package io.github.joke.percolate.matrix

import com.google.testing.compile.Compilation
import com.google.testing.compile.Compiler
import io.github.joke.percolate.processor.PercolateProcessor
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.annotation.processing.AbstractProcessor
import javax.annotation.processing.RoundEnvironment
import javax.lang.model.SourceVersion
import javax.lang.model.element.TypeElement
import javax.tools.JavaFileObject

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * {@code @MapSubtype} where the result depends on more than one compilation, on a different processor or on checked
 * exceptions.
 */
@Tag('integration')
class SubtypeCompilationSpec extends Specification {

    private static final String SEALED = 'package m; public sealed interface Shape permits %s {}'

    private static final String MAPPER_HEADER = 'package m;\n' +
            'import io.github.joke.percolate.*;\n' +
            'import io.github.joke.percolate.Map;\n'

    static JavaFileObject source(final String name, final String text) {
        PercolateCompiler.source("m.${name}", text)
    }

    static JavaFileObject shape(final String name) {
        source(name, "package m; public final class ${name} implements Shape {}")
    }

    static List<JavaFileObject> shapes(final List<String> names) {
        [source('Shape', String.format(SEALED, names.join(', ')))] + names.collect { shape(it) }
    }

    static JavaFileObject mapper(final String body) {
        source('TheMapper', MAPPER_HEADER + "@Mapper public interface TheMapper { ${body} }")
    }

    static Compilation compile(final List<JavaFileObject> sources, final List<String> options = []) {
        PercolateCompiler.compileWith(options, sources as JavaFileObject[])
    }

    static List<String> errors(final Compilation compilation) {
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) }
    }

    static Map<String, byte[]> classes(final Compilation compilation) {
        compilation.generatedFiles().findAll { it.kind == JavaFileObject.Kind.CLASS }.collectEntries {
            def name = it.toUri().path.replaceFirst('^/CLASS_OUTPUT/', '').replaceFirst(/\.class$/, '').replace('/', '.')
            [(name): it.openInputStream().withStream { stream -> stream.readAllBytes() }]
        }
    }

    static ClassLoader loader(final Map<String, byte[]> classes) {
        new ClassLoader(Thread.currentThread().contextClassLoader) {
            @Override
            protected Class<?> findClass(final String name) throws ClassNotFoundException {
                if (!classes.containsKey(name)) {
                    throw new ClassNotFoundException(name)
                }
                defineClass(name, classes[name], 0, classes[name].length)
            }
        }
    }

    def 'a covered sealed type at release #release with the style #style is #form'() {
        def mapper = mapper('default String one(One o) { return "one"; } ' +
                '@MapSubtype(source = One.class, target = String.class) String map(Shape shape);')

        when:
        def compilation = compile(shapes(['One']) + [mapper],
                ['--release', release, "-Apercolate.switch.style=${style}".toString()])
        def generated = compilation.generatedSourceFiles().first().getCharContent(true).toString()

        then:
        0 * _

        expect:
        errors(compilation) == []
        generated.contains(expected)
        !generated.contains('default')

        where:
        release | style     | form                         | expected
        '17'    | 'AUTO'    | 'instanceof with a variable' | 'if (shape instanceof One one) {'
        '17'    | 'ARROW'   | 'instanceof with a variable' | 'if (shape instanceof One one) {'
        '21'    | 'AUTO'    | 'a switch'                   | 'return switch (shape) {'
        '21'    | 'ARROW'   | 'a switch'                   | 'case One one -> this.one(one);'
        '21'    | 'CLASSIC' | 'instanceof with a variable' | 'if (shape instanceof One one) {'
    }

    def 'a source with a declaration for other values at release #release is #form'() {
        def mapper = mapper('default String one(One o) { return "one"; } ' +
                'default String other(Shape s) { return "y"; } ' +
                '@MapSubtype(source = One.class, target = String.class) ' +
                '@Map(source = "shape", using = "other") String map(Shape shape);')
        def sources = [source('Shape', 'package m; public interface Shape {}'), shape('One'), mapper]

        when:
        def compilation = compile(sources, ['--release', release])
        def generated = compilation.generatedSourceFiles().first().getCharContent(true).toString()

        then:
        0 * _

        expect:
        errors(compilation) == []
        generated.contains(expected)

        where:
        release | form                         | expected
        '11'    | 'instanceof with a cast'     | 'One one = (One) shape;'
        '17'    | 'instanceof with a variable' | 'if (shape instanceof One one) {'
        '21'    | 'a switch with a default'    | 'default -> this.other(shape);'
    }

    def 'a subtype that is added after the mapper was compiled gives an exception at release #release'() {
        def branches = 'default String one(One o) { return "one"; } ' +
                '@MapSubtype(source = One.class, target = String.class) String map(Shape shape);'
        def old = compile(shapes(['One']) + [mapper(branches)], ['--release', release])
        def added = compile(shapes(['One', 'Two']), ['--release', release])
        def loaded = loader(classes(old) + classes(added))
        def implementation = loaded.loadClass('m.TheMapperImpl')

        when:
        implementation.getMethod('map', loaded.loadClass('m.Shape'))
                .invoke(implementation.declaredConstructors.first().newInstance(),
                        loaded.loadClass('m.Two').declaredConstructors.first().newInstance())

        then:
        def thrown = thrown(java.lang.reflect.InvocationTargetException)
        0 * _

        expect:
        thrown.cause.class.name == exception

        where:
        release | exception
        '17'    | 'java.lang.IllegalStateException'
        '21'    | 'java.lang.MatchException'
    }

    def 'a sealed type of a library is not sealed for a source level without sealed types'() {
        def library = compile(shapes(['One']), ['--release', '17'])
        def directory = File.createTempDir()
        classes(library).each { name, bytes ->
            def file = new File(directory, name.replace('.', '/') + '.class')
            file.parentFile.mkdirs()
            file.bytes = bytes
        }
        def mapper = mapper('default String one(One o) { return "one"; } ' +
                '@MapSubtype(source = One.class, target = String.class) String map(Shape shape);')

        when:
        def compilation = Compiler.javac()
                .withProcessors(new PercolateProcessor())
                .withClasspath(System.getProperty('java.class.path').split(File.pathSeparator)
                        .collect { new File(it) } + directory)
                .withOptions('--release', '11')
                .compile(mapper)

        then:
        0 * _

        expect:
        errors(compilation).size() == 1
        errors(compilation)[0].contains('can arrive that no @MapSubtype covers: Shape itself')

        cleanup:
        directory.deleteDir()
    }

    def 'a branch can name a class that a different annotation processor generates'() {
        def generator = new AbstractProcessor() {
            private boolean done

            @Override
            Set<String> getSupportedAnnotationTypes() {
                ['*'] as Set
            }

            @Override
            SourceVersion getSupportedSourceVersion() {
                SourceVersion.latest()
            }

            @Override
            boolean process(final Set<? extends TypeElement> annotations, final RoundEnvironment round) {
                if (!done) {
                    done = true
                    processingEnv.filer.createSourceFile('m.Generated').openWriter().withWriter {
                        it.write('package m; public final class Generated implements Shape {}')
                    }
                }
                false
            }
        }
        def sources = [
                source('Shape', 'package m; public interface Shape {}'),
                mapper('default String generated(Generated g) { return "x"; } ' +
                        'default String other(Shape s) { return "y"; } ' +
                        '@MapSubtype(source = Generated.class, target = String.class) ' +
                        '@Map(source = "shape", using = "other") String map(Shape shape);'),
        ]

        when:
        def compilation = Compiler.javac()
                .withProcessors(new PercolateProcessor(), generator)
                .compile(sources)

        then:
        0 * _

        expect:
        errors(compilation) == []
        compilation.generatedSourceFiles()
                .find { it.name.endsWith('TheMapperImpl.java') }
                .getCharContent(true).toString().contains('case Generated generated')
    }

    def 'a checked exception of a branch: #place'() {
        def throwing = 'default String one(One o) throws java.io.IOException { return "one"; } ' +
                'default String other(Shape s) { return "y"; } ' +
                '@MapSubtype(source = One.class, target = String.class) ' +
                '@Map(source = "shape", using = "other") '

        when:
        def compilation = compile(
                [source('Shape', 'package m; public interface Shape {}'), shape('One'), mapper(throwing + method)])

        then:
        0 * _

        expect:
        errors(compilation).empty == compiles
        compiles || errors(compilation)[0].contains('java.io.IOException')

        where:
        place                        | method                                                              | compiles
        'declared'                   | 'String map(Shape shape) throws java.io.IOException;'              | true
        'not declared'               | 'String map(Shape shape);'                                          | false
        'declared, null-safe mapping' | '@org.jspecify.annotations.Nullable String map(@org.jspecify.annotations.Nullable Shape shape) throws java.io.IOException;' | false
    }

    def 'the error stands at the method: #problem'() {
        def lines = [
                'package m;',
                'import io.github.joke.percolate.*;',
                'import io.github.joke.percolate.Map;',
                '@Mapper public interface TheMapper {',
                '    default String one(One o) { return "one"; }',
                '    default String two(Two o) { return "two"; }',
                '    default String other(Shape s) { return "y"; }',
        ] + declaration + ['}']

        when:
        def compilation = compile(
                shapes(['One', 'Two']) + [source('TheMapper', lines.join('\n'))], ['--release', '17'])

        then:
        0 * _

        expect:
        errors(compilation).size() == 1
        errors(compilation)[0].contains(problem)
        compilation.errors()[0].lineNumber == 7 + declaration.size()

        where:
        problem                                    | declaration
        'no @MapSubtype covers Two of the sealed type Shape' |
                ['    @MapSubtype(source = One.class, target = String.class)', '    String map(Shape shape);']
        'no value reaches using = "other"'         |
                ['    @MapSubtype(source = One.class, target = String.class)',
                 '    @MapSubtype(source = Two.class, target = String.class)',
                 '    @Map(source = "shape", using = "other") String map(Shape shape);']
    }

    def 'a value without a branch is not mapped by a rule that the author did not declare'() {
        def sources = [
                source('Animal', 'package m; public class Animal {}'),
                source('Dog', 'package m; public class Dog extends Animal {}'),
                mapper('default Dog dog(Dog d) { return d; } ' +
                        '@MapSubtype(source = Dog.class, target = Dog.class) Animal copy(Animal animal);'),
        ]

        when:
        def compilation = compile(sources)

        then:
        0 * _

        expect:
        errors(compilation).size() == 1
        errors(compilation)[0].contains('can arrive that no @MapSubtype covers: Animal itself')
    }

    def 'a sealed class that is not abstract needs a declaration'() {
        def sources = [
                source('Base', 'package m; public sealed class Base permits Leaf {}'),
                source('Leaf', 'package m; public final class Leaf extends Base {}'),
                mapper('default String leaf(Leaf l) { return "l"; } ' +
                        '@MapSubtype(source = Leaf.class, target = String.class) String map(Base base);'),
        ]

        when:
        def compilation = compile(sources, ['--release', '17'])

        then:
        0 * _

        expect:
        errors(compilation)[0].contains('can arrive that no @MapSubtype covers: Base itself')
    }

    def 'absence is decided before the branches, and a branch keeps the nullness of the target: #place'() {
        def declared = shapes(['One']) + [
                source('package-info', '@org.jspecify.annotations.NullMarked package m;'),
                mapper("default ${result} one(One o) { return \"one\"; } " +
                        '@MapSubtype(source = One.class, target = String.class) ' + method),
        ]

        when:
        def compilation = compile(declared, ['--release', '17'])

        then:
        0 * _

        expect:
        errors(compilation).any { it.contains('@Nullable') }

        where:
        place             | result                                      | method
        'null source'     | 'String'                                    | 'String map(@org.jspecify.annotations.Nullable Shape shape);'
        'nullable result' | '@org.jspecify.annotations.Nullable String' | 'String map(Shape shape);'
    }

    def 'a used method for the pair of the method does not replace the branches, and a name does not clash'() {
        def sources = shapes(['One']) + [
                source('Shared', 'package m; public class Shared { public String map(Shape shape) { return "no"; } }'),
                source('TheMapper', MAPPER_HEADER + '@Mapper(uses = Shared.class) public interface TheMapper { ' +
                        'default String one(One o, @Ambient String one) { return one; } ' +
                        '@MapSubtype(source = One.class, target = String.class) ' +
                        'String map(Shape shape, @Ambient String one); }'),
        ]

        when:
        def compilation = compile(sources, ['--release', '17'])

        then:
        0 * _

        expect:
        errors(compilation) == []
        compilation.generatedSourceFiles().first().getCharContent(true).toString().contains('instanceof One one_')
    }
}
