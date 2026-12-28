package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.PercolateCompiler
import com.google.testing.compile.Compiler
import io.github.joke.percolate.processor.PercolateProcessor
import javax.annotation.processing.Processor
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * What is wrong with {@code @MapSubtype} declarations, and where the compiler says it.
 */
@Tag('integration')
class SubtypeErrorSpec extends Specification {

    private static final Map<String, String> TYPES = [
            Pet: 'public interface Pet {}',
            DogDto: 'public class DogDto implements Pet {}',
            CatDto: 'public class CatDto implements Pet {}',
            CarDto: 'public class CarDto {}',
            Box: 'public class Box<T> implements Pet {}',
            Dog: 'public class Dog {}',
            Cat: 'public class Cat {}',
            Hard: 'public class Hard { public Hard(int size) {} }',
            Stone: 'public class Stone { public Stone(int size) {} }',
            Sealed: 'public sealed interface Sealed permits One, Two, Three {}',
            One: 'public final class One implements Sealed {}',
            Two: 'public final class Two implements Sealed {}',
            Three: 'public final class Three implements Sealed {}',
    ]

    static compile(final String mapper, final List<String> options = []) {
        def sources = TYPES.collect { name, body -> PercolateCompiler.source("m.${name}", 'package m;', body) }
        sources << PercolateCompiler.source(
                'm.M',
                'package m;',
                'import io.github.joke.percolate.*;',
                'import io.github.joke.percolate.Map;',
                'import java.util.*;',
                '@Mapper public interface M {',
                mapper,
                '}')
        PercolateCompiler.compileWith(options, sources as javax.tools.JavaFileObject[])
    }

    static List<String> errors(final compilation) {
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) }
    }

    static String branch(final String source, final String target) {
        "@MapSubtype(source = ${source}.class, target = ${target}.class) "
    }

    private static final String METHODS = 'default Dog dog(DogDto d) { return new Dog(); }\n' +
            'default Dog cat(CatDto c) { return new Dog(); }\n' +
            'default Dog other(Pet p) { return new Dog(); }\n'

    // The class path of the processor, with a list of strategies that does not name `leftOut`.
    static URLClassLoader withoutStrategy(final String leftOut) {
        def list = 'META-INF/services/io.github.joke.percolate.spi.ExpansionStrategy'
        def filtered = File.createTempFile('strategies', '.txt')
        filtered.deleteOnExit()
        filtered.text = Thread.currentThread().contextClassLoader.getResources(list).toList()
                .collectMany { it.text.readLines() }
                .findAll { it != leftOut }
                .join('\n')
        def path = PercolateCompiler.processorPath([]).URLs
        new URLClassLoader(path, ClassLoader.platformClassLoader) {
            @Override
            Enumeration<URL> getResources(final String name) throws IOException {
                name == list ? Collections.enumeration([filtered.toURI().toURL()]) : super.getResources(name)
            }
        }
    }

    def 'a wrong branch is an error: #problem'() {
        def compilation = compile(METHODS + branches + '@Map(source = "pet", using = "other") Dog map(Pet pet);')

        expect:
        errors(compilation).any { it.contains(problem) }

        where:
        branches                                      | problem
        branch('CarDto', 'Dog')                       | 'the source CarDto, which is no subtype of m.Pet'
        branch('Pet', 'Dog')                          | 'the source Pet, which is the source itself'
        branch('DogDto', 'Cat')                       | 'the target Cat, which is neither m.Dog nor a subtype of it'
        branch('DogDto', 'Dog') * 2                   | 'declares the source m.DogDto two times'
        branch('Box', 'Dog')                          | 'a generic class cannot be a branch'
        branch('DogDto', 'int')                       | 'which is no class or interface'
    }

    def 'the branches of a method for a container are declared for one element'() {
        def compilation = compile(METHODS + branch('DogDto', 'Dog') + 'List<Dog> all(List<Pet> pets);')

        expect:
        errors(compilation).any { it.contains('Declare the branches on a method for one element') }
    }

    def 'two parameters and no source for the return value: the branches need one source'() {
        def compilation = compile(METHODS + branch('DogDto', 'Dog') + 'Dog map(Pet pet, Pet second);')

        expect:
        errors(compilation).any { it.contains('the branches need one source') }
    }

    def 'a default or a constant for the return value is not permitted with branches: #declaration'() {
        def methods = 'default String dog(DogDto d) { return "d"; }\n' +
                'default String other(Pet p) { return "o"; }\n'
        def compilation = compile(methods + branch('DogDto', 'String') + "@Map(${declaration}) String map(Pet pet);")

        expect:
        errors(compilation).size() == 1
        errors(compilation)[0].contains('a defaultValue or constant for the return value cannot be used with @MapSubtype')

        where:
        declaration << [
                'source = "pet", using = "other", defaultValue = "x"',
                'source = "pet", defaultValue = "x"',
                'constant = "x"',
        ]
    }

    def 'each branch without a conversion is reported'() {
        def compilation = compile('default Object other(Pet p) { return p; }\n' +
                branch('DogDto', 'Hard') + branch('CatDto', 'Stone') +
                '@Map(source = "pet", using = "other") Object map(Pet pet);')

        expect:
        errors(compilation).any { it.contains('no conversion from m.DogDto to m.Hard') }
        errors(compilation).any { it.contains('no conversion from m.CatDto to m.Stone') }
    }

    def 'a missing subtype of a sealed source is named at the method'() {
        def compilation = compile('default Dog one(One o) { return new Dog(); }\n' +
                branch('One', 'Dog') + 'Dog map(Sealed value);', ['--release', '17'])

        expect:
        errors(compilation).size() == 1
        errors(compilation)[0].contains('no @MapSubtype covers Two, Three of the sealed type Sealed')
        compilation.errors()[0].lineNumber > 0
    }

    def 'a missing otherwise is an error, also if a different rule could convert the value'() {
        def compilation = compile(METHODS + branch('DogDto', 'DogDto') + 'Pet copy(Pet pet);')

        expect:
        errors(compilation).size() == 1
        errors(compilation)[0].contains('can arrive that no @MapSubtype covers: Pet itself')
        errors(compilation)[0].contains('using = "..."')
    }

    def 'an otherwise that no value reaches is an error'() {
        def compilation = compile('default Dog one(One o) { return new Dog(); }\n' +
                'default Dog other(Sealed s) { return new Dog(); }\n' +
                'default Dog two(Two o) { return new Dog(); }\n' +
                'default Dog three(Three o) { return new Dog(); }\n' +
                branch('One', 'Dog') + branch('Two', 'Dog') + branch('Three', 'Dog') +
                '@Map(source = "value", using = "other") Dog map(Sealed value);', ['--release', '17'])

        expect:
        errors(compilation).size() == 1
        errors(compilation)[0].contains('no value reaches using = "other"')
    }

    def 'two methods that call each other through their branches are an error'() {
        def compilation = compile(
                'default Dog dog(DogDto d) { return new Dog(); }\n' +
                branch('DogDto', 'Dog') + '@Map(source = "pet", using = "second") Dog first(Pet pet);\n' +
                branch('DogDto', 'Dog') + '@Map(source = "pet", using = "first") Dog second(Pet pet);')

        expect:
        errors(compilation).any { it.contains('call each other without an end') }
    }

    def 'a branch that no strategy uses is an error: #found'() {
        def sources = TYPES.collect { name, body -> PercolateCompiler.source("m.${name}", 'package m;', body) }
        sources << PercolateCompiler.source(
                'm.M',
                'package m;',
                'import io.github.joke.percolate.*;',
                'import io.github.joke.percolate.Map;',
                '@Mapper public interface M {',
                'default Dog dog(DogDto d) { return new Dog(); }',
                'default Dog other(Pet p) { return new Dog(); }',
                branch('DogDto', 'Dog') + '@Map(source = "pet", using = "other") Dog map(Pet pet);',
                '}')
        def processor = withoutStrategy(leftOut).loadClass(PercolateProcessor.name).newInstance()

        when:
        def compilation = Compiler.javac().withProcessors(processor as Processor).compile(sources)

        then:
        0 * _

        expect:
        compilation.errors().empty == found
        found || errors(compilation).any { it.contains('no conversion from m.Pet to m.Dog') }

        where:
        leftOut                                                        | found
        'none'                                                         | true
        'io.github.joke.percolate.spi.builtins.subtype.SubtypeDispatch' | false
    }
}
