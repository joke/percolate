package io.github.joke.percolate.matrix

import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag
import spock.lang.TempDir

import javax.tools.JavaFileObject
import javax.tools.ToolProvider
import java.nio.file.Files
import java.nio.file.Path

import static io.github.joke.percolate.matrix.Compilations.compile
import static io.github.joke.percolate.matrix.Compilations.errors

/**
 * Which properties of a source percolate asks for: the ones that a path can read and that are data. Each row reads the
 * property {@code key} only, so the error names all others that are asked for.
 */
@Tag('integration')
class UnmappedSourceDataSpec extends Specification {

    private static final String MAPPER = '@Mapper public interface TheMapper { ' +
            '@Unmapped(source = Unmapped.Level.ERROR) @Map(target = "key", source = "person.key") ' +
            'Out map(Person person); }'

    private static final String OUT = 'public record Out(@Nullable String key) {}'

    @TempDir
    Path directory

    def '#source is asked for #asked'() {
        expect:
        names([MAPPER, OUT] + declarations) == asked

        where:
        source | declarations | asked
        'a record' | ['public record Person(String key, String name) { public String label() { return name; } }'] |
                ['person.name']
        'a class with getters' | ['public class Person { private String key; private String first; private String last; ' +
                'public String getKey() { return key; } public String getFirst() { return first; } ' +
                'public String getLast() { return last; } public String getFullName() { return first + last; } ' +
                'public boolean isAdult() { return true; } public Person copy() { return this; } ' +
                'public Object toBuilder() { return this; } }'] | ['person.first', 'person.last']
        'a class with public fields' | ['public class Person { public String key; public String name; ' +
                'public transient String cache; public static String shared; }'] | ['person.name']
        'a field without an accessor' | ['public class Person { private String secret; private String key; ' +
                'public String getKey() { return key; } }'] | []
        'a field whose accessor has another case' | ['public class Person { public String key; private String uRL; ' +
                'public String getURL() { return uRL; } }'] | ['person.URL']
        'an interface' | ['public interface Person { String getKey(); String getName(); ' +
                'default String getLabel() { return "l"; } Person copy(); }'] | ['person.name']
        'an interface with a boolean' | ['public interface Person { String getKey(); boolean isActive(); }'] |
                ['person.active']
        'an abstract class' | ['public abstract class Person { public abstract String getKey(); ' +
                'public abstract String name(); public String getLabel() { return "l"; } }'] | ['person.name']
        'a generic class' | ['public class Box<T> { public T key; public T value; }',
                             'public class Person extends Box<String> {}'] | ['person.value']
        'a class with a superclass' | ['public class Base { private String id; public String getId() { return id; } }',
                                       'public class Person extends Base { public String key; }'] | ['person.id']
    }

    def 'an Optional source is asked for the data of its value'() {
        def mapper = '@Mapper public interface TheMapper { @Unmapped(source = Unmapped.Level.ERROR) ' +
                '@Map(target = "key", source = "person.key") Out map(Optional<Person> person); }'

        expect:
        names([mapper, OUT, 'public record Person(String key, String name) {}']) == ['person.name']
    }

    def 'a compiled library is asked for the private field of a superclass that has an accessor'() {
        def library = compiled([
                'lib/Base.java' : 'package lib; public class Base { private String id; private String hidden; ' +
                        'public String getId() { return id; } }',
                'lib/Person.java' : 'package lib; public class Person extends Base { private String key; ' +
                        'public String getKey() { return key; } }',
        ])
        def classpath = System.getProperty('java.class.path') + File.pathSeparator + library

        when:
        def compilation = compile(['-classpath', classpath],
                [MAPPER.replace('Person person', 'lib.Person person'), OUT])

        then:
        0 * _

        expect:
        errors(compilation).size() == 1
        errors(compilation).first().contains('nothing reads \'person.id\' of Person.')
    }

    def 'a superclass in a different package is asked for its package-private field that has an accessor'() {
        def library = compiled([
                'lib/Base.java': 'package lib; public class Base { String id; String hidden; ' +
                        'public String getId() { return id; } }',
        ])
        def classpath = System.getProperty('java.class.path') + File.pathSeparator + library

        when:
        def compilation = compile(['-classpath', classpath],
                [MAPPER, OUT, 'public class Person extends lib.Base { public String key; }'])

        then:
        0 * _

        expect:
        errors(compilation).size() == 1
        errors(compilation).first().contains('nothing reads \'person.id\' of Person.')
    }

    def 'a private field of a class of the JDK is asked for only without --release: #options'() {
        def mapper = '@Mapper public interface TheMapper { @Unmapped(source = Unmapped.Level.ERROR) ' +
                '@Map(target = "key", source = "date.year") Out map(java.time.LocalDate date); }'
        def sources = [
                PercolateCompiler.source('m.TheMapper', 'package m; import io.github.joke.percolate.*; ' +
                        'import io.github.joke.percolate.Map; ' + mapper),
                PercolateCompiler.source('m.Out', 'package m; public record Out(int key) {}'),
        ]

        when:
        def compilation = PercolateCompiler.compileWith(options, sources as JavaFileObject[])

        then:
        0 * _

        expect:
        errors(compilation)*.find(/nothing reads '[^ ]*'/) == reported

        where:
        options             | reported
        ['--release', '17'] | []
        []                  | ['nothing reads \'date.month\'']
    }

    private static List<String> names(List<String> declarations) {
        def messages = errors(compile([], declarations))
        if (messages.empty) {
            return []
        }
        assert messages.size() == 1
        def listed = (messages.first() =~ /nothing reads (.*?) of \w+\./)[0][1]
        listed.split(', ')*.replace('\'', '')
    }

    private String compiled(Map<String, String> sources) {
        def output = Files.createDirectory(directory.resolve('classes'))
        def files = sources.collect { String name, String text ->
            def file = directory.resolve(name)
            Files.createDirectories(file.parent)
            Files.writeString(file, text)
            file.toString()
        }
        def status = ToolProvider.systemJavaCompiler.run(
                null, null, null, *(['--release', '17', '-d', output.toString()] + files))
        assert status == 0
        output.toString()
    }
}
