package io.github.joke.percolate.spi.builtins

import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

/**
 * The implementation of a nested mapper has the names of its outer types in its name, so two nested mappers with one
 * name do not collide.
 */
@Tag('integration')
class NestedMapperSpec extends Specification {

    private static final List<String> HEADER = ['package examples;', 'import io.github.joke.percolate.Mapper;']

    def 'two nested mappers with one name each have an implementation, also as used types'() {
        def first = PercolateCompiler.source('examples.O1', *HEADER,
                'public class O1 { @Mapper public interface In { default String text(Integer i) { return "1"; } } }')
        def second = PercolateCompiler.source('examples.O2', *HEADER,
                'public class O2 { public static class Deeper {',
                '    @Mapper public interface In { String map(Integer i); default String text(Integer i) { return "2"; } }',
                '} }')
        def user = PercolateCompiler.source('examples.User', *HEADER,
                '@Mapper(uses = O1.In.class) public interface User { java.util.List<String> map(java.util.List<Integer> i); }')

        when:
        def compilation = PercolateCompiler.compile(first, second, user)

        then:
        0 * _

        expect:
        compilation.errors().empty
        compilation.generatedSourceFile('examples.O1_InImpl').present
        compilation.generatedSourceFile('examples.O2_Deeper_InImpl').present
        compilation.generatedSourceFile('examples.UserImpl').get().getCharContent(true).contains('new O1_InImpl()')
    }
}
