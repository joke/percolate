package io.github.joke.percolate.lombok

import com.google.testing.compile.Compilation
import com.google.testing.compile.Compiler
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.processor.PercolateProcessor
import spock.lang.Specification
import spock.lang.Tag

import javax.annotation.processing.Processor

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

    def 'a misspelled name in a Lombok class is reported one time, with #first first'() {
        when:
        def compilation = compile(first, 'person.nmae')

        then:
        0 * _

        expect:
        compilation.errors()*.getMessage(null) == [
                "map(test.Person): the source 'person.nmae' does not exist. Person has the properties name. " +
                        "Did you mean 'person.name'?"]

        where:
        first << ['lombok', 'percolate']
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
