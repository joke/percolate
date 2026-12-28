package io.github.joke.percolate.diagnostics

import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/** The error of a member that the generated class cannot use, with its complete text. */
@Tag('integration')
class MemberDiagnosticsSpec extends Specification {

    private static final String NEAR = 'public class Near { String x; public String getX() { return x; } ' +
            'public void setX(String x) { this.x = x; } }'

    def 'the error of #cause as a target'() {
        expect:
        errors('@Map(target = "x", source = "a.x") dto.Far map(test.Near a);', target) == [expected]

        where:
        cause                  | target                                                  | expected
        'a setter'             | 'void setX(String x) {}'                                | "map(test.Near): the target 'x' cannot be set: setX(java.lang.String) of dto.Far is not accessible from the generated class"
        'a constructor'        | 'Far(String x) {}'                                      | "map(test.Near): percolate cannot create dto.Far: the constructor Far(java.lang.String) of dto.Far is not accessible from the generated class. Add a method of your own that creates it, and remove 'x'"
        'a checked exception'  | 'public Far(String x) throws Exception {}'              | "map(test.Near): percolate cannot create dto.Far: the constructor Far(java.lang.String) of dto.Far declares throws java.lang.Exception. Add a method of your own that creates it, and remove 'x'"
    }

    def 'the error of #cause as a source'() {
        expect:
        errors('@Map(target = "x", source = "a.x") test.Near map(dto.Far a);', source) == [expected]

        where:
        cause                 | source                                                                  | expected
        'a getter'            | 'String getX() { return "1"; }'                                         | "map(dto.Far): the source 'a.x' cannot be read: getX() of dto.Far is not accessible from the generated class"
        'a checked exception' | 'public String getX() throws java.io.IOException { return "1"; }'       | "map(dto.Far): the source 'a.x' cannot be read: getX() of dto.Far declares throws java.io.IOException"
    }

    def 'the error of a target that is #kind'() {
        expect:
        errors('@Map(target = "x", source = "a.x") Outer.Target map(test.Near a);', '',
                "public class Outer { ${declaration} }") == [expected]

        where:
        kind                | declaration                                                    | expected
        'an abstract class' | 'public static abstract class Target { public Target(String x) {} }' | "map(test.Near): percolate cannot create test.Outer.Target: it is an abstract class without a builder. Add a method of your own that creates it, and remove 'x'"
        'an inner class'    | 'public class Target { public Target(String x) {} }'           | "map(test.Near): percolate cannot create test.Outer.Target: it is an inner class, so it needs an instance of Outer. Add a method of your own that creates it, and remove 'x'"
    }

    def 'two setters that the source does not tell apart are an error'() {
        expect:
        errors('@Map(target = "x", source = "a.x") Outer.Target map(test.Near a);', '',
                'public class Outer { public static class Target { public void setX(Integer x) {} public void setX(Long x) {} } }') ==
                ["map(test.Near): the target 'x' accepts java.lang.Integer and java.lang.Long, and the source type java.lang.String does not select one of them. Add a method of your own that gives one of these types, or one that creates the object"]
    }

    def 'the error of a member with a type that the mapper cannot write'() {
        expect:
        errors('@Map(target = "x", source = "a.x") test.Near map(dto.Far a);',
                'public Hidden[] getX() { return null; } } class Hidden {') ==
                ["map(dto.Far): the source 'a.x' cannot be read: getX() of dto.Far has a type that is not accessible from the generated class"]
    }

    private static List<String> errors(String method, String far, String... others) {
        def sources = [
                source('test.Near', NEAR),
                source('dto.Far', "public class Far { ${far} }"),
                source('test.TheMapper', "@io.github.joke.percolate.Mapper public interface TheMapper { ${method.replace('@Map(', '@io.github.joke.percolate.Map(')} }")]
        others.each { sources << source('test.Outer', it) }
        PercolateCompiler.compileAll(sources).errors().collect { summary(it.getMessage(Locale.ROOT)) }
    }

    private static source(String name, String text) {
        JavaFileObjects.forSourceString(name, "package ${name.tokenize('.').first()}; ${text}")
    }
}
