package io.github.joke.percolate.spi.builtins.methodcall

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.JavaFileObject

/**
 * A conversion method inherited from a generic base type is callable with the type arguments of the mapper.
 */
@Tag('integration')
class InheritedConversionSpec extends Specification {

    private static final JavaFileObject TYPES = PercolateCompiler.source(
            'examples.Types',
            'package examples;',
            'public final class Types {',
            '    public static final class Customer {}',
            '    public static final class CustomerView {',
            '        private CustomerView() {}',
            '    }',
            '    public static final class Order {',
            '        public Customer getCustomer() { return new Customer(); }',
            '    }',
            '    public static final class OrderView {',
            '        public OrderView(CustomerView customer) {}',
            '    }',
            '}')

    def 'a conversion method inherited from a #kind is called'() {
        def base = PercolateCompiler.source(
                'examples.Base',
                'package examples;',
                "public ${declaration} Base<S, T> {",
                "    ${modifier} T conv(S source) { return null; }",
                '}')
        def mapper = PercolateCompiler.source(
                'examples.OrderMapper',
                'package examples;',
                'import examples.Types.*;',
                '@io.github.joke.percolate.Mapper',
                "public ${mapperDeclaration} Base<Customer, CustomerView> {",
                '    @io.github.joke.percolate.Map(target = "customer", source = "order.customer")',
                "    ${abstractModifier} OrderView map(Order order);",
                '}')

        when:
        Compilation compilation = PercolateCompiler.compile(TYPES, base, mapper)

        then:
        0 * _

        expect:
        compilation.errors().empty
        compilation.generatedSourceFile('examples.OrderMapperImpl').get().getCharContent(true)
                .contains('conv(order.getCustomer())')

        where:
        kind                 | declaration      | modifier  | mapperDeclaration                 | abstractModifier
        'generic superclass' | 'abstract class' | 'public'  | 'abstract class OrderMapper extends' | 'public abstract'
        'generic interface'  | 'interface'      | 'default' | 'interface OrderMapper extends'   | ''
    }
}
