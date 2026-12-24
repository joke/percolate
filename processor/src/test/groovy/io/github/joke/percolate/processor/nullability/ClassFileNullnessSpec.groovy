package io.github.joke.percolate.processor.nullability

import org.jspecify.annotations.Nullable
import spock.lang.Specification
import spock.lang.Tag
import spock.lang.TempDir

import javax.annotation.processing.AbstractProcessor
import javax.annotation.processing.Filer
import javax.annotation.processing.ProcessingEnvironment
import javax.annotation.processing.RoundEnvironment
import javax.lang.model.SourceVersion
import javax.lang.model.element.TypeElement
import javax.lang.model.util.Elements
import javax.tools.ToolProvider
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.atomic.AtomicReference

/** {@link ClassFileNullness} over class files that javac wrote, read through the real {@code Filer}. */
@Tag('unit')
class ClassFileNullnessSpec extends Specification {

    private static final String JSPECIFY = new File(Nullable.protectionDomain.codeSource.location.toURI()).path

    private static final NullabilityAnnotations ANNOTATIONS = new NullabilityAnnotations(
            ['org.jspecify.annotations.Nullable', 'lib.OnMembers', 'lib.OnTypes', 'lib.Nesting.OnTypes'] as Set,
            ['org.jspecify.annotations.NonNull'] as Set,
            ['org.jspecify.annotations.NullMarked'] as Set,
            ['org.jspecify.annotations.NullUnmarked'] as Set)

    private static final Map<String, String> LIBRARY = [
            'lib/OnMembers.java': '''
                package lib;
                @java.lang.annotation.Target(java.lang.annotation.ElementType.METHOD)
                public @interface OnMembers {}''',
            'lib/OnTypes.java'  : '''
                package lib;
                @java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)
                public @interface OnTypes {}''',
            'lib/Nesting.java'  : '''
                package lib;
                public class Nesting {
                    @java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)
                    public @interface OnTypes {}
                }''',
            'lib/Jspecify.java' : '''
                package lib;
                public class Jspecify { public @org.jspecify.annotations.Nullable String get() { return null; } }''',
            'lib/Custom.java'   : 'package lib; public class Custom { public @OnTypes String get() { return null; } }',
            'lib/Member.java'   : 'package lib; public class Member { @OnMembers public String get() { return null; } }',
            'lib/NestedAnnotation.java': '''
                package lib;
                public class NestedAnnotation { public @Nesting.OnTypes String get() { return null; } }''',
            'lib/Plain.java'    : '''
                package lib;
                @org.jspecify.annotations.NullMarked
                public class Plain {
                    public String get() { return ""; }
                    public static class Inner { public @org.jspecify.annotations.Nullable String get() { return null; } }
                }''']

    @TempDir
    Path directory

    def 'the class file of #type names an annotation for nullable: #expected'() {
        compileLibrary()

        expect:
        ask(['-classpath', classpath()], type) == expected

        where:
        type                   || expected
        'lib.Jspecify'         || true
        'lib.Custom'           || true
        'lib.NestedAnnotation' || true
        'lib.Member'           || false
        'lib.Plain'            || false
        'lib.Plain.Inner'      || true
        'java.lang.String'     || false
    }

    def 'a class without a class file names nothing'() {
        compileLibrary()

        expect:
        !ask(['-classpath', classpath()], 'Dummy')
    }

    def 'the class file of a class in a named module is read from the module path'() {
        def classes = directory.resolve('classes')
        compile(['-d', classes.toString()], [
                'module-info.java': 'module libmod { exports lib; }',
                'lib/OnTypes.java': LIBRARY['lib/OnTypes.java'],
                'lib/Custom.java' : LIBRARY['lib/Custom.java']])

        expect:
        ask(['--module-path', classes.toString(), '--add-modules', 'libmod'], 'lib.Custom')
    }

    def 'an annotation that is not on the classpath is searched by its name'() {
        Elements elements = Mock()
        ClassFileNullness subject = Spy(constructorArgs: [Mock(Filer), elements, ANNOTATIONS])

        when:
        def name = subject.typeAnnotationName('gone.Nullable')

        then:
        1 * elements.getTypeElement('gone.Nullable') >> null
        1 * subject.descriptor('gone.Nullable') >> 'Lgone/Nullable;'
        1 * subject._
        0 * _

        expect:
        name == Optional.of('Lgone/Nullable;')
    }

    def 'the descriptor is the field descriptor in the bytes of a class file'() {
        expect:
        new ClassFileNullness(null, null, ANNOTATIONS).descriptor('a.Ü$Inner') ==
                new String('La/Ü$Inner;'.getBytes('UTF-8'), 'ISO-8859-1')
    }

    private String classpath() {
        "${directory.resolve('classes')}${File.pathSeparator}${JSPECIFY}"
    }

    private void compileLibrary() {
        compile(['-classpath', JSPECIFY, '-d', directory.resolve('classes').toString()], LIBRARY)
    }

    private void compile(final List<String> options, final Map<String, String> sources) {
        def files = sources.collect { name, code ->
            def file = directory.resolve('src').resolve(name)
            Files.createDirectories(file.parent)
            Files.writeString(file, code).toString()
        }
        def arguments = options + files
        assert ToolProvider.systemJavaCompiler.run(null, null, null, arguments as String[]) == 0
    }

    // Asks about type during the processing of a source that has nothing to do with the library.
    private boolean ask(final List<String> options, final String type) {
        def dummy = Files.writeString(directory.resolve('Dummy.java'), 'class Dummy {}')
        def answer = new AtomicReference<Boolean>()
        def compiler = ToolProvider.systemJavaCompiler
        def files = compiler.getStandardFileManager(null, null, null)
        def task = compiler.getTask(
                null, files, null, options + '-proc:only', null, files.getJavaFileObjects(dummy.toString()))
        task.processors = [new Asking(type, answer)]
        assert task.call()
        files.close()
        answer.get()
    }

    private static final class Asking extends AbstractProcessor {
        private final String type
        private final AtomicReference<Boolean> answer

        Asking(final String type, final AtomicReference<Boolean> answer) {
            this.type = type
            this.answer = answer
        }

        @Override
        boolean process(final Set<? extends TypeElement> annotations, final RoundEnvironment env) {
            if (!env.processingOver() && answer.get() == null) {
                ProcessingEnvironment environment = processingEnv
                def elements = environment.elementUtils
                def search = new ClassFileNullness(environment.filer, elements, ANNOTATIONS)
                answer.set(search.namesNullableAnnotation(elements.getTypeElement(type)))
            }
            false
        }

        @Override
        Set<String> getSupportedAnnotationTypes() {
            ['*'] as Set
        }

        @Override
        SourceVersion getSupportedSourceVersion() {
            SourceVersion.latestSupported()
        }
    }
}
