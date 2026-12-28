package io.github.joke.percolate.spi.builtins.value

import com.google.testing.compile.Compilation
import com.google.testing.compile.Compiler
import io.github.joke.percolate.processor.PercolateProcessor
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Shared
import spock.lang.Specification
import spock.lang.Tag
import spock.lang.TempDir

import javax.tools.JavaFileObject
import javax.tools.ToolProvider
import java.nio.file.Files
import java.nio.file.Path

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * Compiled classes under a compiler that hides their type annotations. The build uses a JDK that hides nothing, so a
 * probe without its annotation comes first on the class path: percolate then takes the compiler for one that hides
 * them. What a hidden annotation really does to the generated code needs a second JDK and is not tested here.
 */
@Tag('integration')
class HiddenAnnotationSpec extends Specification {

    private static final String ERROR = 'cannot read the @Nullable annotations of the compiled class '

    private static final JavaFileObject BLIND_PROBE = PercolateCompiler.source(
            'io.github.joke.percolate.TypeAnnotationProbe',
            'package io.github.joke.percolate;',
            'public interface TypeAnnotationProbe { String probe(); }')

    private static final JavaFileObject OLD_NULLABLE = PercolateCompiler.source(
            'lib.OldNullable',
            'package lib;',
            '@java.lang.annotation.Target(java.lang.annotation.ElementType.METHOD)',
            'public @interface OldNullable {}')

    private static final JavaFileObject PERSON = PercolateCompiler.source(
            'lib.Person',
            'package lib;',
            '@org.jspecify.annotations.NullMarked',
            'public final class Person {',
            '    public @org.jspecify.annotations.Nullable String getName() { return null; }',
            '}')

    private static final JavaFileObject ADDRESS = PercolateCompiler.source(
            'lib.Address',
            'package lib;',
            '@org.jspecify.annotations.NullMarked',
            'public final class Address {',
            '    public @org.jspecify.annotations.Nullable String getStreet() { return null; }',
            '}')

    private static final JavaFileObject PLAIN = PercolateCompiler.source(
            'lib.Plain',
            'package lib;',
            '@org.jspecify.annotations.NullMarked',
            'public final class Plain {',
            '    public String getName() { return ""; }',
            '}')

    private static final JavaFileObject UNMARKED = PercolateCompiler.source(
            'lib.Unmarked',
            'package lib;',
            'import java.util.List;',
            'public final class Unmarked {',
            '    public List<@org.jspecify.annotations.Nullable String> names;',
            '}')

    private static final JavaFileObject LEGACY = PercolateCompiler.source(
            'lib.Legacy',
            'package lib;',
            '@org.jspecify.annotations.NullMarked',
            'public final class Legacy {',
            '    @OldNullable public String getName() { return null; }',
            '}')

    private static final JavaFileObject TARGETS = PercolateCompiler.source(
            'examples.Targets',
            'package examples;',
            'import java.util.List;',
            'import org.jspecify.annotations.NullMarked;',
            'import org.jspecify.annotations.Nullable;',
            '@NullMarked',
            'public final class Targets {',
            '    public static final class Named { public Named(@Nullable String name) {} }',
            '    public static final class Both {',
            '        public Both(@Nullable String name, @Nullable String street) {}',
            '    }',
            '    public static final class Listed { public Listed(List<@Nullable String> names) {} }',
            '}')

    @TempDir
    @Shared
    Path directory

    @Shared
    File blind

    @Shared
    File library

    def setupSpec() {
        blind = write('blind', [BLIND_PROBE])
        library = write('library', [OLD_NULLABLE, PERSON, ADDRESS, PLAIN, UNMARKED, LEGACY])
    }

    def 'a library class with a hidden annotation is an error'() {
        when:
        Compilation compilation = compile([blind, library], [], mapper(
                '@Map(target = "name", source = "person.name")', 'Targets.Named map(lib.Person person);'))

        then:
        0 * _

        expect:
        messages(compilation).size() == 1
        messages(compilation)[0].startsWith(ERROR + 'lib.Person, because this compiler hides them.')
        compilation.errors()[0].source.name.endsWith('PersonMapper.java')
    }

    def 'each class with a hidden annotation has its own error'() {
        when:
        Compilation compilation = compile([blind, library], [], mapper(
                '@Map(target = "name", source = "person.name")',
                '@Map(target = "street", source = "address.street")',
                'Targets.Both map(lib.Person person, lib.Address address);'))

        then:
        0 * _

        expect:
        messages(compilation).collect { it.takeWhile { it != ',' } as String }.sort() ==
                [ERROR + 'lib.Address', ERROR + 'lib.Person']
    }

    def 'a class without an annotation for nullable is no error'() {
        when:
        Compilation compilation = compile([blind, library], [], mapper(
                '@Map(target = "name", source = "plain.name")', 'Targets.Named map(lib.Plain plain);'))

        then:
        0 * _

        expect:
        compilation.errors().empty
    }

    def 'a class without a mark with a hidden element annotation is an error'() {
        when:
        Compilation compilation = compile([blind, library], [], mapper(
                '@Map(target = "names", source = "unmarked.names")', 'Targets.Listed map(lib.Unmarked unmarked);'))

        then:
        0 * _

        expect:
        messages(compilation).any { it.startsWith(ERROR + 'lib.Unmarked,') }
    }

    def 'a compiler that shows the annotations is no error, and the annotation has its effect'() {
        when:
        Compilation compilation = compile([library], [], mapper(
                '@Map(target = "name", source = "person.name")', 'Targets.Named map(lib.@Nullable Person person);'))

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('Optional.ofNullable(person)')
    }

    def 'a class that is compiled in the same build is no error, although an old class file of it exists'() {
        when:
        Compilation compilation = compile([blind, library], [], mapper(
                '@Map(target = "name", source = "person.name")', 'Targets.Named map(lib.Person person);'), PERSON)

        then:
        0 * _

        expect:
        compilation.errors().empty
    }

    def 'a class in a named module is an error'() {
        def modules = module([
                'module-info.java'  : 'module libmod { exports modlib; }',
                'modlib/Item.java'  : '''
                    package modlib;
                    public final class Item {
                        public java.util.List<@Marker String> getNames() { return null; }
                    }''',
                'modlib/Marker.java': '''
                    package modlib;
                    @java.lang.annotation.Target(java.lang.annotation.ElementType.TYPE_USE)
                    public @interface Marker {}'''])

        when:
        Compilation compilation = compile(
                [blind],
                [
                        '--module-path', modules.path,
                        '--add-modules', 'libmod',
                        '-Apercolate.nullness.annotations.nullable=modlib.Marker'],
                mapper('@Map(target = "names", source = "item.names")', 'Targets.Listed map(modlib.Item item);'))

        then:
        0 * _

        expect:
        messages(compilation).any { it.startsWith(ERROR + 'modlib.Item,') }
    }

    def 'an annotation that is permitted only on methods is no error, and has its effect'() {
        when:
        Compilation compilation = compile(
                [blind, library],
                ['-Apercolate.nullness.annotations.nullable=lib.OldNullable'],
                mapper('@Map(target = "name", source = "legacy.name")', 'Targets.Named map(lib.@Nullable Legacy legacy);'))

        then:
        0 * _

        expect:
        compilation.errors().empty
        generated(compilation).contains('Optional.ofNullable(legacy)')
    }

    def 'the value ignore accepts the risk'() {
        when:
        Compilation compilation = compile(
                [blind, library],
                ['-Apercolate.nullness.unreadable=ignore'],
                mapper('@Map(target = "name", source = "person.name")', 'Targets.Named map(lib.Person person);'))

        then:
        0 * _

        expect:
        compilation.errors().empty
    }

    private static Compilation compile(
            final List<File> first, final List<String> options, final JavaFileObject... sources) {
        def classpath = System.getProperty('java.class.path').split(File.pathSeparator).collect { new File(it) }
        Compiler.javac()
                .withProcessors(new PercolateProcessor())
                .withClasspath(first + classpath)
                .withOptions(options)
                .compile(sources.toList() + TARGETS)
    }

    private static JavaFileObject mapper(final String... body) {
        PercolateCompiler.source(
                'examples.PersonMapper',
                [
                        'package examples;',
                        'import io.github.joke.percolate.Map;',
                        'import io.github.joke.percolate.Mapper;',
                        'import org.jspecify.annotations.NullMarked;',
                        'import org.jspecify.annotations.Nullable;',
                        '@NullMarked',
                        '@Mapper',
                        'public interface PersonMapper {',
                        *body,
                        '}'] as String[])
    }

    private static List<String> messages(final Compilation compilation) {
        compilation.errors().collect { summary(it.getMessage(null)) }
    }

    private static String generated(final Compilation compilation) {
        compilation.generatedSourceFile('examples.PersonMapperImpl').get().getCharContent(true).toString()
    }

    private File write(final String name, final List<JavaFileObject> sources) {
        def output = directory.resolve(name)
        def compilation = Compiler.javac().compile(sources)
        assert compilation.errors().empty
        compilation.generatedFiles().each {
            def file = output.resolve(it.toUri().path.replaceFirst('^/CLASS_OUTPUT/', ''))
            Files.createDirectories(file.parent)
            Files.write(file, it.openInputStream().readAllBytes())
        }
        output.toFile()
    }

    // The in-memory files of compile-testing cannot hold a module declaration.
    private File module(final Map<String, String> sources) {
        def output = directory.resolve('modules')
        def files = sources.collect { name, code ->
            def file = directory.resolve('module-sources').resolve(name)
            Files.createDirectories(file.parent)
            Files.writeString(file, code).toString()
        }
        def arguments = ['-d', output.toString()] + files
        assert ToolProvider.systemJavaCompiler.run(null, null, null, arguments as String[]) == 0
        output.toFile()
    }
}
