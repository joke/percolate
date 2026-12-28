package io.github.joke.percolate.diagnostics

import com.google.testing.compile.Compilation
import io.github.joke.percolate.test.PercolateCompiler
import spock.lang.Specification
import spock.lang.Tag

import javax.tools.Diagnostic

/**
 * What an error of the search tells the author: its code, a complete first line, the chain to the gap, the routes, the
 * corrections and the locations.
 */
@Tag('integration')
class FailureReportSpec extends Specification {

    private static final List<String> NESTED = [
            'class Money {}',
            'class Total { public Total(Money amount) {} }',
            'class Order { public Order(Total total) {} }',
            'class Line { public String getAmount() { return "1"; } }',
            'class Request { public Line getTotal() { return new Line(); } }',
    ]

    def 'a missing conversion deep in a target names the method, the types, the place and the chain to it'() {
        when:
        def compilation = compile(['@Map(target = "total.amount", source = "r.total.amount") Order map(Request r);'],
                NESTED)
        def lines = lines(compilation.errors().first())

        then:
        0 * _

        expect:
        compilation.errors().size() == 1
        lines[0] == '[percolate:no-conversion] map(test.Request): no conversion from java.lang.String to test.Money ' +
                'for the target \'total.amount\' (source \'r.total.amount\')'
        lines.tail().every { it.startsWith('| ') }
        lines.findAll { it.startsWith('| chain: ') } == [
                '| chain: the return value: test.Order from test.Request, built by new Order(Total)',
                '| chain: the target \'total\': test.Total, built by new Total(Money)',
                '| chain: the target \'total.amount\': test.Money from java.lang.String',
        ]
        lines.contains('| route: a method of the mapper: no method takes java.lang.String and returns test.Money')
        lines.contains('| fix: Add a method such as \'test.Money convert(java.lang.String source)\'')
        lines.contains('| at: test.TheMapper#map(test.Request)')
        lines.contains('| at: test.Total#amount')
        lines.contains('| at: test.Line#getAmount()')
    }

    def 'a gap in an element names the declaration of the list and its property'() {
        when:
        def compilation = compile(['@Map(target = "items", source = "a.items") B map(A a);'], [
                'class X {}',
                'class Money {}',
                'class A { public java.util.List<X> getItems() { return null; } }',
                'class B { public B(java.util.List<Money> items) {} }'])
        def lines = lines(compilation.errors().first())

        then:
        0 * _

        expect:
        compilation.errors().first().lineNumber == 7
        lines.contains('| at: @Map on test.TheMapper#map(test.A)')
        lines.contains('| at: test.B#items')
        lines.contains('| at: test.A#getItems()')
    }

    def 'one constructor that needs two conversions is one error that names both, behind the call of itself'() {
        when:
        def compilation = compile(
                ['@Map(target = "p", source = "a.p") @Map(target = "q", source = "a.q") B map(A a);'], [
                        'class X {}',
                        'class Money {}',
                        'class Cents {}',
                        'class A { public X getP() { return null; } public X getQ() { return null; } }',
                        'class B { public B(Money p, Cents q) {} }'])
        def lines = lines(compilation.errors().first())

        then:
        0 * _

        expect:
        compilation.errors().size() == 1
        lines[0] == '[percolate:no-conversion] map(test.A): no conversion from test.A to test.B: ' +
                'no conversion from test.X to test.Money for the target \'p\' (source \'a.p\'); no conversion from test.X to test.Cents for the target \'q\' (source \'a.q\')'
        lines.contains('| chain: the target \'p\': test.Money from test.X')
        lines.contains('| chain: the target \'q\': test.Cents from test.X')
        lines.contains('| route: new B(Money, Cents): it needs a conversion from test.X to test.Money for the target ' +
                '\'p\' and from test.X to test.Cents for the target \'q\', and nothing gives it')
    }

    def 'a method that only calls itself is a missing conversion'() {
        when:
        def compilation = compile(['Money map(String s);'], ['class Money {}'])

        then:
        0 * _

        expect:
        lines(compilation.errors().first())[0] ==
                '[percolate:no-conversion] map(java.lang.String): no conversion from java.lang.String to test.Money'
    }

    def 'the content of a presence type and a branch are places of their own in the chain'() {
        when:
        def compilation = compile(['@Map(target = "price", source = "a.price") B map(A a);'], [
                'class X {}',
                'class Money {}',
                'class A { public java.util.Optional<X> getPrice() { return null; } }',
                'class B { public B(java.util.Optional<Money> price) {} }'])
        def chain = lines(compilation.errors().first()).findAll { it.startsWith('| chain: ') }

        then:
        0 * _

        expect:
        chain.size() == 3
        chain[1] == '| chain: the target \'price\': java.util.Optional<test.Money> from java.util.Optional<test.X>, ' +
                'built from the value inside'
    }

    def 'two methods that could be completed are both shown, whatever their order: #methods'() {
        when:
        def compilation = compile(methods + ['Money map(String s);'], ['class Money {}', 'class A {}', 'class B {}'])
        def routes = lines(compilation.errors().first()).findAll { it.startsWith('| route: ') && !it.endsWith(' stopped') }

        then:
        0 * _

        expect:
        compilation.errors().size() == 1
        routes == [
                '| route: a(test.A): it needs a conversion from java.lang.String to test.A for the return value, and ' +
                        'nothing gives it',
                '| route: b(test.B): it needs a conversion from java.lang.String to test.B for the return value, and ' +
                        'nothing gives it',
        ]

        where:
        methods << [
                ['default Money a(A a) { return null; }', 'default Money b(B b) { return null; }'],
                ['default Money b(B b) { return null; }', 'default Money a(A a) { return null; }'],
        ]
    }

    def 'a method of the mapper whose parameter cannot be made is shown with what is missing'() {
        when:
        def compilation = compile(['default Money price(Cents cents) { return null; }', 'Money map(String s);'],
                ['class Money {}', 'class Cents {}'])
        def error = compilation.errors().first()
        def lines = lines(error)

        then:
        0 * _

        expect:
        lines.contains('| route: price(test.Cents): it needs a conversion from java.lang.String to test.Cents for the ' +
                'return value, and nothing gives it')
        lines.contains('| at: test.TheMapper#price(test.Cents)')
        notes(compilation).any { it.endsWith('test.TheMapper#price(test.Cents)') }
    }

    def 'a decline for a goal that a different rule reaches gives no diagnostic'() {
        when:
        def compilation = compile(['java.math.BigInteger map(int value);'], [])

        then:
        0 * _

        expect:
        compilation.errors().empty
        compilation.warnings().empty
        compilation.notes().empty
    }

    def 'a constant that cannot be converted shows the reason, and the correction on a line of its own'() {
        when:
        def compilation = compile(['@Map(target = "amount", constant = "abc") Total map(String s);'],
                ['class Total { public Total(int amount) {} }'])
        def lines = lines(compilation.errors().first())

        then:
        0 * _

        expect:
        lines[0] == '[percolate:refused] map(java.lang.String): cannot coerce \'abc\' to int (at the target \'amount\')'
    }

    def 'a refusal with a correction puts it on a line of its own'() {
        when:
        def compilation = compile(['@Map(target = "amount", source = "s") Total map(@Nullable String s);'],
                ['class Total { public Total(String amount) {} }'])
        def lines = lines(compilation.errors().first())

        then:
        0 * _

        expect:
        lines[0].endsWith('can be null, but the target is not @Nullable')
        lines.any { it.startsWith('| fix: Make the target @Nullable, ') }
    }

    def 'a source property in a source file has a note at its declaration'() {
        when:
        def compilation = compile(['@Map(target = "total.amount", source = "r.total.amount") Order map(Request r);'],
                NESTED)
        def note = compilation.notes().find { it.getMessage(null).endsWith('test.Line#getAmount()') }

        then:
        0 * _

        expect:
        note.getMessage(null) == '[percolate:no-conversion] test.Line#getAmount()'
        note.lineNumber != Diagnostic.NOPOS
        note.source.name.endsWith('TheMapper.java')
    }

    def 'a class that is not a source of the compilation is named, and has no note: #type'() {
        when:
        def compilation = compile(["@Map(target = \"amount\", source = \"from.port\") Total map(${type} from);".toString()],
                ['class Money {}', 'class Total { public Total(Money amount) {} }'])
        def lines = lines(compilation.errors().first())

        then:
        0 * _

        expect:
        lines.contains("| at: ${type}#getPort()".toString())
        !notes(compilation).any { it.contains(type) }
        notes(compilation).any { it.endsWith('test.Total#amount') }

        where:
        type << ['java.net.URI', 'com.google.common.net.HostAndPort']
    }

    def 'without notes the error still names each location'() {
        when:
        def compilation = PercolateCompiler.compileWith(['-nowarn'],
                source(['@Map(target = "total.amount", source = "r.total.amount") Order map(Request r);'], NESTED))
        def lines = lines(compilation.errors().first())

        then:
        0 * _

        expect:
        compilation.notes().empty
        lines.findAll { it.startsWith('| at: ') }.containsAll(
                ['| at: test.Line#getAmount()', '| at: test.Request#getTotal()', '| at: test.Total#amount'])
    }

    def 'an error with more than eight locations has eight notes, and its text names them all'() {
        def depth = 6
        def types = (0..<depth).collectMany { level ->
            [
                    "class S${level} { public S${level + 1} getNext() { return null; } }".toString(),
                    "class T${level} { public T${level}(T${level + 1} next) {} }".toString(),
            ]
        } + ["class S${depth} {}".toString(), "class T${depth} {}".toString()]
        def path = (['next'] * depth).join('.')

        when:
        def compilation = compile(["@Map(target = \"${path}\", source = \"s.${path}\") T0 map(S0 s);".toString()], types)
        def named = lines(compilation.errors().first()).findAll { it.startsWith('| at: ') }

        then:
        0 * _

        expect:
        compilation.errors().size() == 1
        compilation.notes().size() == 8
        named.size() >= 12
    }

    private static List<String> lines(final Diagnostic<?> diagnostic) {
        diagnostic.getMessage(null).readLines()*.strip()
    }

    private static List<String> notes(final Compilation compilation) {
        compilation.notes()*.getMessage(null)
    }

    private static Compilation compile(final List<String> methods, final List<String> types) {
        PercolateCompiler.compile(source(methods, types))
    }

    private static javax.tools.JavaFileObject source(final List<String> methods, final List<String> types) {
        def lines = [
                'package test;',
                'import io.github.joke.percolate.Map;',
                'import io.github.joke.percolate.Mapper;',
                'import org.jspecify.annotations.Nullable;',
                '@org.jspecify.annotations.NullMarked @Mapper',
                'interface TheMapper {',
                *methods,
                '}',
                *types]
        PercolateCompiler.source('test.TheMapper', lines as String[])
    }
}
