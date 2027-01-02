package io.github.joke.percolate.lombok

import com.google.testing.compile.Compilation
import com.google.testing.compile.Compiler
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.processor.PercolateProcessor
import spock.lang.Specification
import spock.lang.Tag

import javax.annotation.processing.Processor
import javax.tools.JavaFileObject

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * A mapper of a Lombok class of the same compilation: Lombok adds the members while percolate runs, so percolate has to
 * wait for them.
 */
@Tag('integration')
class SameModuleLombokSpec extends Specification {

    def 'a mapper of a Lombok builder compiles, with #first first'() {
        when:
        def compilation = compile(first, 'person.name')

        then:
        0 * _

        expect:
        compilation.errors() == []
        compilation.generatedSourceFile('test.TheMapperImpl').present

        where:
        first << ['lombok', 'percolate']
    }

    def 'a generic class gets its builder from Lombok, with #first first'() {
        def lombok = lombok()
        def percolate = new PercolateProcessor()

        when:
        def compilation = Compiler.javac()
                .withProcessors(first == 'lombok' ? [lombok, percolate] : [percolate, lombok])
                .compile(
                        JavaFileObjects.forSourceLines('test.Box',
                                'package test;',
                                '@lombok.Value @lombok.Builder public class Box<T> { T content; }'),
                        JavaFileObjects.forSourceLines('test.A', 'package test;', 'public class A {}'),
                        JavaFileObjects.forSourceLines('test.C', 'package test;', 'public class C {}'),
                        JavaFileObjects.forSourceLines('test.TheMapper',
                                'package test;',
                                '@io.github.joke.percolate.Mapper',
                                'public interface TheMapper {',
                                '    @io.github.joke.percolate.Map(target = "content", source = "box.content")',
                                '    Box<C> map(Box<A> box);',
                                '    default C convert(A a) { return new C(); }',
                                '}'))

        then:
        0 * _

        expect:
        compilation.errors() == []
        compilation.generatedSourceFile('test.TheMapperImpl').get().getCharContent(true).contains('Box.<C>builder()')

        where:
        first << ['lombok', 'percolate']
    }

    def 'a misspelled name in a Lombok class is reported one time, with #first first'() {
        when:
        def compilation = compile(first, 'person.nmae')

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(null)) } == [
                "map(test.Person): the source 'person.nmae' does not exist. Person has the properties name. " +
                        "Did you mean 'person.name'?"]

        where:
        first << ['lombok', 'percolate']
    }

    def 'the method of a @Singular field that adds one element is no property, with getters=#getters'() {
        expect:
        errorsOf(['tags'], "@lombok.Builder ${getters} public class Target { @lombok.Singular java.util.List<String> tags; }") == []

        where:
        getters << ['@lombok.Value', '']
    }

    def 'a forgotten property of a builder without getters is still an error'() {
        expect:
        errorsOf(['tags'], '@lombok.Builder public class Target { ' +
                '@lombok.Singular java.util.List<String> tags; String name; }') == [
                'map(test.Source): nothing sets \'name\' of Target. Add @Map(target = "name", ...), or keep the default of '
                        + 'the class with @Ignore(target = "name")']
    }

    def 'an inherited property of a @SuperBuilder needs a supply too'() {
        expect:
        errorsOf(declared,
                '@lombok.experimental.SuperBuilder public class Target extends Base { String name; }',
                '@lombok.experimental.SuperBuilder public class Base { java.util.List<String> tags; }') == errors

        where:
        declared         | errors
        ['name', 'tags'] | []
        ['name']         | [
                'map(test.Source): nothing sets \'tags\' of Target. Add @Map(target = "tags", ...), or keep the default of '
                        + 'the class with @Ignore(target = "tags")']
    }

    def 'a builder of a class in a different package is used, because its constructor is not accessible'() {
        when:
        def compilation = Compiler.javac().withProcessors(lombok(), new PercolateProcessor()).compile(
                JavaFileObjects.forSourceLines('other.Target',
                        'package other;',
                        '@lombok.Value @lombok.Builder public class Target { String name; }'),
                JavaFileObjects.forSourceLines('test.Source',
                        'package test;',
                        '@lombok.Value public class Source { String name; }'),
                JavaFileObjects.forSourceLines('test.TheMapper',
                        'package test;',
                        '@io.github.joke.percolate.Mapper',
                        'public interface TheMapper {',
                        '    @io.github.joke.percolate.Map(target = "name", source = "source.name")',
                        '    other.Target map(Source source);',
                        '}'))

        then:
        0 * _

        expect:
        compilation.errors() == []
        compilation.generatedSourceFile('test.TheMapperImpl').get().getCharContent(true).contains('.builder()')
    }

    def 'a patch waits for an accessor of Lombok, and does not take the current value, with #first first'() {
        def lombok = lombok()
        def percolate = new PercolateProcessor()

        when:
        def compilation = Compiler.javac()
                .withProcessors(first == 'lombok' ? [lombok, percolate] : [percolate, lombok])
                .compile(
                        JavaFileObjects.forSourceLines('test.Person',
                                'package test;',
                                'public class Person { public String getName() { return "old"; } ' +
                                        'public String getId() { return "i"; } }'),
                        JavaFileObjects.forSourceLines('test.Patch',
                                'package test;',
                                'public class Patch { @lombok.Getter private String name; ' +
                                        'public String getNote() { return "n"; } }'),
                        JavaFileObjects.forSourceLines('test.Human',
                                'package test;',
                                'public class Human { public Human(String name, String id, String note) {} }'),
                        JavaFileObjects.forSourceLines('test.TheMapper',
                                'package test;',
                                '@io.github.joke.percolate.Mapper',
                                'public interface TheMapper {',
                                '    @io.github.joke.percolate.MapAll(source = "patch", over = "person")',
                                '    Human map(Person person, Patch patch);',
                                '}'))

        then:
        0 * _

        expect:
        compilation.errors() == []
        verifyAll(compilation.generatedSourceFile('test.TheMapperImpl').get().getCharContent(true).toString()) {
            it.contains('patch.getName()')
            it.contains('person.getId()')
            !it.contains('person.getName()')
        }

        where:
        first << ['lombok', 'percolate']
    }

    def 'a value of a patch with a different name is reported if #patch, with #first first'() {
        expect:
        patchErrors(first, type) == [
                'map(test.Person,test.Patch): nothing reads \'patch.surname\' of Patch. Map it with ' +
                        '@Map(target = "...", source = "patch.surname"), or leave it out with ' +
                        '@Ignore(source = "patch.surname")']

        where:
        [first, row] << [['lombok', 'percolate'], [
                ['Lombok creates each accessor',
                 '@lombok.Getter public class Patch { private String name; private String surname; }'],
                ['the patch is a @Value', '@lombok.Value public class Patch { String name; String surname; }'],
                ['only the property with a different name is from Lombok',
                 'public class Patch { public String getName() { return "new"; } ' +
                         '@lombok.Getter private String surname; }'],
        ]].combinations()
        patch = row[0]
        type = row[1]
    }

    def 'a setter of Lombok is used beside a handwritten one, with #first first'() {
        when:
        def compilation = compileIn(first,
                JavaFileObjects.forSourceLines('test.Source',
                        'package test;',
                        'public class Source { public String getName() { return "n"; } ' +
                                'public String getSurname() { return "s"; } }'),
                JavaFileObjects.forSourceLines('test.Target',
                        'package test;',
                        'public class Target { public void setName(String name) {} ' +
                                '@lombok.Setter private String surname; }'),
                JavaFileObjects.forSourceLines('test.TheMapper',
                        'package test;',
                        '@io.github.joke.percolate.Mapper',
                        'public interface TheMapper {',
                        '    @io.github.joke.percolate.MapAll(source = "source")',
                        '    Target map(Source source);',
                        '}'))

        then:
        0 * _

        expect:
        compilation.errors() == []
        verifyAll(compilation.generatedSourceFile('test.TheMapperImpl').get().getCharContent(true).toString()) {
            it.contains('source.getSurname()')
            it.contains('result.setName(name)')
            it.contains('result.setSurname(surname)')
        }

        where:
        first << ['lombok', 'percolate']
    }

    def 'a getter from a delegate is a second supplier as a handwritten one is, with #first first'() {
        when:
        def compilation = compileIn(first,
                JavaFileObjects.forSourceLines('test.Surname',
                        'package test;',
                        'public interface Surname { String getSurname(); }'),
                JavaFileObjects.forSourceLines('test.A',
                        'package test;',
                        'public class A { @lombok.experimental.Delegate private Surname surname; ' +
                                'public String getName() { return "n"; } }'),
                JavaFileObjects.forSourceLines('test.B',
                        'package test;',
                        'public class B { public String getSurname() { return "s"; } }'),
                JavaFileObjects.forSourceLines('test.Target',
                        'package test;',
                        'public class Target { public Target(String name, String surname) {} }'),
                JavaFileObjects.forSourceLines('test.TheMapper',
                        'package test;',
                        '@io.github.joke.percolate.Mapper',
                        'public interface TheMapper {',
                        '    @io.github.joke.percolate.MapAll(source = "a")',
                        '    @io.github.joke.percolate.MapAll(source = "b")',
                        '    Target map(A a, B b);',
                        '}'))
        def errors = compilation.errors().collect { summary(it.getMessage(null)) }

        then:
        0 * _

        expect:
        errors.size() == 1
        errors.first().startsWith(
                'map(test.A,test.B): more than one @MapAll supplies \'surname\' (a.surname, b.surname)')

        where:
        first << ['lombok', 'percolate']
    }

    def 'a nullable mark that Lombok puts on a getter is read, with #first first'() {
        when:
        def compilation = compileIn(first,
                JavaFileObjects.forSourceLines('test.Source',
                        'package test;',
                        'public class Source { ' +
                                '@lombok.Getter(onMethod_ = @org.jspecify.annotations.Nullable) ' +
                                'private String name; }'),
                JavaFileObjects.forSourceLines('test.Target',
                        'package test;',
                        'public class Target { public Target(String name) {} }'),
                JavaFileObjects.forSourceLines('test.TheMapper',
                        'package test;',
                        '@io.github.joke.percolate.Mapper',
                        'public interface TheMapper {',
                        '    @io.github.joke.percolate.Map(target = "name", source = "source.name")',
                        '    Target map(Source source);',
                        '}'))
        def errors = compilation.errors().collect { summary(it.getMessage(null)) }

        then:
        0 * _

        expect:
        errors.size() == 1
        errors.first().startsWith(
                'the source of the target \'name\' in map(test.Source) can be null, but the target is not @Nullable')

        where:
        first << ['lombok', 'percolate']
    }

    private static List<String> patchErrors(final String first, final String patch) {
        def lombok = lombok()
        def percolate = new PercolateProcessor()
        def processors = first == 'lombok' ? [lombok, percolate] : [percolate, lombok]
        Compiler.javac().withProcessors(processors).compile(
                JavaFileObjects.forSourceLines('test.Person',
                        'package test;',
                        'public class Person { public String getName() { return "old"; } ' +
                                'public String getLast() { return "l"; } }'),
                JavaFileObjects.forSourceLines('test.Patch', 'package test;', patch),
                JavaFileObjects.forSourceLines('test.Human',
                        'package test;',
                        'public class Human { public Human(String name, String last) {} }'),
                JavaFileObjects.forSourceLines('test.TheMapper',
                        'package test;',
                        '@io.github.joke.percolate.Mapper',
                        'public interface TheMapper {',
                        '    @io.github.joke.percolate.MapAll(source = "patch", over = "person")',
                        '    Human map(Person person, Patch patch);',
                        '}')).errors().collect { summary(it.getMessage(null)) }
    }

    private static Compilation compileIn(final String first, final JavaFileObject... sources) {
        def lombok = lombok()
        def percolate = new PercolateProcessor()
        Compiler.javac()
                .withProcessors(first == 'lombok' ? [lombok, percolate] : [percolate, lombok])
                .compile(sources)
    }

    private static List<String> errorsOf(final List<String> targets, final String... types) {
        def maps = targets.collect { "@io.github.joke.percolate.Map(target = \"${it}\", source = \"source.${it}\")" }
        def sources = [
                JavaFileObjects.forSourceLines('test.Source',
                        'package test;',
                        '@lombok.Value public class Source { java.util.List<String> tags; String name; }'),
                JavaFileObjects.forSourceLines('test.TheMapper',
                        'package test;',
                        '@io.github.joke.percolate.Mapper',
                        'public interface TheMapper {',
                        *maps,
                        '    Target map(Source source);',
                        '}')]
        types.each { type ->
            def name = (type =~ /class (\w+)/)[0][1]
            sources << JavaFileObjects.forSourceLines("test.${name}", 'package test;', type)
        }
        Compiler.javac().withProcessors(lombok(), new PercolateProcessor()).compile(sources).errors().collect { summary(it.getMessage(null)) }
    }

    private static Compilation compile(final String first, final String source) {
        def lombok = lombok()
        def percolate = new PercolateProcessor()
        def processors = first == 'lombok' ? [lombok, percolate] : [percolate, lombok]
        Compiler.javac().withProcessors(processors).compile(
                JavaFileObjects.forSourceLines('test.Person',
                        'package test;',
                        '@lombok.Value public class Person { String name; }'),
                JavaFileObjects.forSourceLines('test.Human',
                        'package test;',
                        '@lombok.Value @lombok.Builder public class Human { String name; }'),
                JavaFileObjects.forSourceLines('test.TheMapper',
                        'package test;',
                        '@io.github.joke.percolate.Mapper',
                        'public interface TheMapper {',
                        "    @io.github.joke.percolate.Map(target = \"name\", source = \"${source}\")",
                        '    Human map(Person person);',
                        '}'))
    }

    // Lombok exports no processor class. The build tools find this one through the service file of its jar.
    private static Processor lombok() {
        def type = Class.forName('lombok.launch.AnnotationProcessorHider$AnnotationProcessor')
        def constructor = type.declaredConstructors.first()
        constructor.accessible = true
        constructor.newInstance() as Processor
    }
}
