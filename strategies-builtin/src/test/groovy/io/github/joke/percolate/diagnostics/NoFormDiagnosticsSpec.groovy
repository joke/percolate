package io.github.joke.percolate.diagnostics

import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.test.ErrorText.summary

/** The error for a type without a form names what each form of construction says, also that of a third party. */
@Tag('integration')
class NoFormDiagnosticsSpec extends Specification {

    private static final String PREFIX = 'map(test.Near): percolate cannot create test.'

    private static final String BUILT_IN = 'it is no record and has no accessible constructor; it has no builder'

    def 'the error of the enum #type, which no form builds'() {
        def sources = [
                source('Near', 'public class Near { public String getX() { return "x"; } }'),
                source(type, "public enum ${type} { ONE }"),
                source('TheMapper', '@io.github.joke.percolate.Mapper public interface TheMapper { ' +
                        "@io.github.joke.percolate.Map(target = \"x\", source = \"a.x\") ${type} map(Near a); }")]

        when:
        def errors = PercolateCompiler.compileAll(sources).errors().collect { summary(it.getMessage(Locale.ROOT)) }

        then:
        0 * _

        expect:
        errors == [PREFIX + "${type}: ${reasons}. Add a method of your own that creates it, and remove 'x'" as String]

        where:
        type                | reasons
        'Closed'            | BUILT_IN
        'ClosedFactoryless' | BUILT_IN + '; it has no static method of'
    }

    private static source(String name, String text) {
        JavaFileObjects.forSourceString('test.' + name, "package test; ${text}")
    }
}
