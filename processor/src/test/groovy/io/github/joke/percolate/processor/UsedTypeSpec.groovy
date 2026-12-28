package io.github.joke.percolate.processor

import com.google.testing.compile.Compilation
import com.google.testing.compile.Compiler
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag
import spock.lang.TempDir

import javax.tools.JavaFileObject
import java.nio.file.Files
import java.nio.file.Path

import static io.github.joke.percolate.test.ErrorText.summary

/**
 * The {@code uses} declaration of {@code @Mapper} through a real compile: the fields and constructors of the
 * generated class, and the diagnostics for a declaration that percolate cannot use.
 */
@Tag('integration')
class UsedTypeSpec extends Specification {

    private static final JavaFileObject CUSTOMER = source(
            'Customer', 'public class Customer {', '    public String getName() { return "name"; }', '}')

    private static final JavaFileObject CUSTOMER_VIEW = source(
            'CustomerView', 'public class CustomerView {', '    public CustomerView(String name) {}', '}')

    private static final JavaFileObject ORDER = source(
            'Order', 'public class Order {', '    public Customer getCustomer() { return new Customer(); }', '}')

    private static final JavaFileObject ORDER_VIEW = source(
            'OrderView', 'public class OrderView {', '    public OrderView(CustomerView customer) {}', '}')

    private static final JavaFileObject HELPER = source(
            'Helper',
            'public class Helper {',
            '    public CustomerView view(Customer customer) { return new CustomerView("helper"); }',
            '}')

    @TempDir
    Path library

    def 'the #model model takes each used type through its one constructor'() {
        def mapper = mapper('OrderMapper', 'Helper.class')

        when:
        Compilation compilation = PercolateCompiler.compileWith(
                ["-Apercolate.component.model=${model}".toString()], CUSTOMER, CUSTOMER_VIEW, ORDER, ORDER_VIEW, HELPER, mapper)

        then:
        0 * _

        expect:
        compilation.errors().empty
        with(sourceOf(compilation, 'examples.OrderMapperImpl')) {
            contains('private final Helper helper;')
            contains('public OrderMapperImpl(Helper helper) {')
            contains('this.helper = helper;')
            contains('this.helper.view(source.getCustomer())')
            !contains('public OrderMapperImpl()')
            count('@Inject') == injects
        }

        where:
        model     | injects
        'spring'  | 0
        'jakarta' | 1
        'javax'   | 1
        'cdi'     | 1
    }

    def 'the default model also creates the used types, a mapper through its implementation'() {
        def customerMapper = source(
                'CustomerMapper',
                '@io.github.joke.percolate.Mapper(uses = Helper.class)',
                'public interface CustomerMapper {',
                '    @io.github.joke.percolate.Map(target = "name", source = "source.name")',
                '    CustomerView map(Customer source);',
                '}')
        def mapper = mapper('OrderMapper', 'CustomerMapper.class, Helper.class, Helper.class')

        when:
        Compilation compilation = PercolateCompiler.compileWith(
                ['-Apercolate.parameters.final=true'], CUSTOMER, CUSTOMER_VIEW, ORDER, ORDER_VIEW, HELPER, customerMapper, mapper)

        then:
        0 * _

        expect:
        compilation.errors().empty
        with(sourceOf(compilation, 'examples.OrderMapperImpl').replaceAll(/\s+/, ' ')) {
            contains('public OrderMapperImpl() { this(new CustomerMapperImpl(), new Helper()); }')
            contains('public OrderMapperImpl(final CustomerMapper customerMapper, final Helper helper)')
            contains('this.customerMapper.map(source.getCustomer())')
        }
    }

    def 'two used types with one simple name get different fields'() {
        def first = PercolateCompiler.source('a.Helper', 'package a;', 'public class Helper {}')
        def second = PercolateCompiler.source('b.Helper', 'package b;', 'public class Helper {}')
        def mapper = mapper('OrderMapper', 'Helper.class, a.Helper.class, b.Helper.class')

        when:
        Compilation compilation = PercolateCompiler.compile(CUSTOMER, CUSTOMER_VIEW, ORDER, ORDER_VIEW, HELPER, first, second, mapper)

        then:
        0 * _

        expect:
        compilation.errors().empty
        with(sourceOf(compilation, 'examples.OrderMapperImpl')) {
            contains('private final Helper helper;')
            contains('private final a.Helper helper_;')
            contains('private final b.Helper helper__;')
        }
    }

    def 'a used type that is #cause is rejected at the declaration'() {
        def mapper = mapper('OrderMapper', used)

        when:
        Compilation compilation = PercolateCompiler.compile(
                CUSTOMER,
                CUSTOMER_VIEW,
                ORDER,
                ORDER_VIEW,
                source('Generic', 'public class Generic<T> {}'),
                mapper)

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(null)) }.any { it.contains(message) }

        where:
        cause                  | used                      | message
        'a primitive'          | 'int.class'               | 'used type int is not a class or an interface'
        'an array'             | 'String[].class'          | 'used type java.lang.String[] is not a class or an interface'
        'generic'              | 'Generic.class'           | 'used type examples.Generic declares type parameters'
    }

    def 'a used type that the generated class cannot name fails the compilation'() {
        def internal = PercolateCompiler.source('other.Internal', 'package other;', 'class Internal {}')

        when:
        Compilation compilation = PercolateCompiler.compile(
                CUSTOMER, CUSTOMER_VIEW, ORDER, ORDER_VIEW, internal, mapper('OrderMapper', 'other.Internal.class'))

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(null)) }.any { it.contains('other.Internal is not public in other') }
    }

    def 'the default model rejects a used type that is #cause'() {
        def mapper = mapper('OrderMapper', 'Used.class, Helper.class')

        when:
        Compilation compilation = PercolateCompiler.compile(CUSTOMER, CUSTOMER_VIEW, ORDER, ORDER_VIEW, HELPER, source('Used', declaration), mapper)

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(null)) }.any {
            it.contains("cannot create used type examples.Used: ${message}")
        }

        where:
        cause                  | declaration                                   | message
        'without a no-arg'     | 'public class Used { public Used(int i) {} }' | 'examples.Used has no accessible constructor'
        'private to construct' | 'public class Used { private Used() {} }'     | 'examples.Used has no accessible constructor'
        'an interface'         | 'public interface Used {}'                    | 'it is an interface or an abstract class'
        'abstract'             | 'public abstract class Used {}'               | 'it is an interface or an abstract class'
    }

    def 'the default model rejects an inner class'() {
        def holder = source('Holder', 'public class Holder {', '    public class Inner {}', '}')
        def mapper = mapper('OrderMapper', 'Holder.Inner.class, Helper.class')

        when:
        Compilation compilation = PercolateCompiler.compile(CUSTOMER, CUSTOMER_VIEW, ORDER, ORDER_VIEW, HELPER, holder, mapper)

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(null)) }.any { it.contains('Holder.Inner: it is an inner class') }
    }

    def 'a container supplies what the default model cannot create'() {
        def used = source('Used', 'public interface Used {}')
        def mapper = mapper('OrderMapper', 'Used.class, Helper.class')

        when:
        Compilation compilation = PercolateCompiler.compileWith(
                ['-Apercolate.component.model=spring'], CUSTOMER, CUSTOMER_VIEW, ORDER, ORDER_VIEW, HELPER, used, mapper)

        then:
        0 * _

        expect:
        compilation.errors().empty
    }

    def 'the default model rejects a compiled mapper that only a container can create'() {
        def used = source(
                'LibraryMapper',
                '@io.github.joke.percolate.Mapper(uses = Helper.class)',
                'public interface LibraryMapper {',
                '    @io.github.joke.percolate.Map(target = "name", source = "source.name")',
                '    CustomerView map(Customer source);',
                '}')
        def compiled = PercolateCompiler.compileWith(
                ['-Apercolate.component.model=spring'], CUSTOMER, CUSTOMER_VIEW, ORDER, ORDER_VIEW, HELPER, used)
        compiled.generatedFiles().findAll { it.name.endsWith('.class') }.each {
            def target = library.resolve(it.toUri().path.replaceFirst('^/CLASS_OUTPUT/', ''))
            Files.createDirectories(target.parent)
            Files.write(target, it.openInputStream().readAllBytes())
        }
        def classpath = System.getProperty('java.class.path').split(File.pathSeparator).collect { new File(it) }

        when:
        Compilation compilation = Compiler.javac()
                .withProcessors(new PercolateProcessor())
                .withClasspath(classpath + library.toFile())
                .compile(ORDER, ORDER_VIEW, mapper('OrderMapper', 'LibraryMapper.class'))

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(null)) }.any {
            it.contains('cannot create used type examples.LibraryMapper: examples.LibraryMapperImpl has no accessible')
        }
    }

    def 'a mapper that uses itself is rejected'() {
        def mapper = mapper('OrderMapper', 'OrderMapper.class')

        when:
        Compilation compilation = PercolateCompiler.compile(CUSTOMER, CUSTOMER_VIEW, ORDER, ORDER_VIEW, mapper)

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(null)) }.any {
            it.contains('cyclic uses declaration between examples.OrderMapper')
        }
    }

    def 'a cycle of #size mappers is rejected'() {
        def sources = mappers.collect { name, uses -> mapper(name, "${uses}.class") }

        when:
        Compilation compilation = PercolateCompiler.compileWith(
                ['-Apercolate.component.model=spring'], ([CUSTOMER, CUSTOMER_VIEW, ORDER, ORDER_VIEW] + sources) as JavaFileObject[])

        then:
        0 * _

        expect:
        compilation.errors().collect { summary(it.getMessage(null)) }.any {
            it.contains("cyclic uses declaration between ${mappers.keySet().collect { "examples.$it" }.join(', ')}")
        }

        where:
        size | mappers
        2    | [AMapper: 'BMapper', BMapper: 'AMapper']
        3    | [AMapper: 'BMapper', BMapper: 'CMapper', CMapper: 'AMapper']
    }

    def 'two paths to one mapper are no cycle'() {
        def price = source(
                'PriceMapper',
                '@io.github.joke.percolate.Mapper',
                'public interface PriceMapper {',
                '    @io.github.joke.percolate.Map(target = "name", source = "source.name")',
                '    CustomerView price(Customer source);',
                '}')

        when:
        Compilation compilation = PercolateCompiler.compile(
                CUSTOMER,
                CUSTOMER_VIEW,
                ORDER,
                ORDER_VIEW,
                price,
                nested('LeftMapper', 'PriceMapper.class'),
                nested('RightMapper', 'PriceMapper.class'),
                mapper('OrderMapper', 'LeftMapper.class, RightMapper.class'))

        then:
        0 * _

        expect:
        compilation.errors().empty
    }

    def 'a missing ambient value for a used method is reported at the mapper'() {
        def helper = source(
                'Zoned',
                'public class Zoned {',
                '    public CustomerView view(Customer customer, @io.github.joke.percolate.Ambient String zone) {',
                '        return new CustomerView();',
                '    }',
                '}')
        def mapper = mapper('OrderMapper', 'Zoned.class')

        when:
        Compilation compilation = PercolateCompiler.compile(CUSTOMER, CUSTOMER_VIEW, ORDER, ORDER_VIEW, helper, mapper)

        then:
        0 * _

        expect:
        def error = compilation.errors().find { it.getMessage(null).contains("needs the ambient value 'zone'") }
        error.getMessage(null).contains('(required by view(…))')
        error.source.name.endsWith('OrderMapper.java')
    }

    private static JavaFileObject mapper(String name, String uses) {
        source(
                name,
                "@io.github.joke.percolate.Mapper(uses = {${uses}})",
                "public interface ${name} {",
                '    @io.github.joke.percolate.Map(target = "customer", source = "source.customer")',
                '    OrderView map(Order source);',
                '}')
    }

    // A used mapper with a signature of its own.
    private static JavaFileObject nested(String name, String uses) {
        source(
                name,
                "@io.github.joke.percolate.Mapper(uses = {${uses}})",
                "public interface ${name} {",
                '    @io.github.joke.percolate.Map(target = "name", source = "source.name")',
                "    CustomerView ${name.uncapitalize()}(Customer source);",
                '}')
    }

    private static JavaFileObject source(String name, String... lines) {
        PercolateCompiler.source("examples.${name}", (['package examples;'] + lines.toList()) as String[])
    }

    private static String sourceOf(Compilation compilation, String qualifiedName) {
        compilation.generatedSourceFile(qualifiedName).get().getCharContent(true)
    }
}
