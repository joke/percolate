package io.github.joke.percolate.processor.internal.stages.generate

import io.github.joke.percolate.lib.javapoet.ClassName
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.processor.internal.graph.Expr
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.code.MemberRequest
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.conversion.Rule
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.SourceVersion
import javax.lang.model.type.TypeMirror
import java.util.function.IntFunction

import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * What the code of one step can ask: its values and bodies by name, its members, names and local variables.
 */
@Tag('unit')
class StepCodeSpec extends Specification {

    MethodBody method = Mock()
    Locals locals = Mock()
    IntFunction<CodeBlock> arguments = Mock()

    Expr mapped = new Expr(type('T'), 'result', Optional.empty())
    Expr variable = new Expr(type('Sub'), 'element', Optional.empty())
    Expr converted = new Expr(type('T'), '', Optional.empty())

    static Premise from(final String name) {
        Premise.from(name, type('A'))
    }

    static Premise each(final String name) {
        Premise.each(name, type('A'), type('B'))
    }

    StepCode code(final List<Premise> premises, final List<Expr.Body> bodies = [], final List<MemberRequest> members = []) {
        def rule = Rule.of(Rule.Kind.CONVERT, 'c', 1, Mock(Codegen), premises).withMemberRequests(members)
        new StepCode(method, locals, mapped, new Expr.Step(rule, [], bodies), arguments)
    }

    def 'the only value is that of the only premise without a body, and is asked one time'() {
        def code = code([each('element'), from('source')], [new Expr.Body(Optional.of(variable), converted)])

        when:
        def values = [code.value(), code.value(), code.value('source')]

        then:
        1 * arguments.apply(0) >> CodeBlock.of('x')
        0 * _

        expect:
        values == [CodeBlock.of('x')] * 3
    }

    def 'a value is found by the name of its premise'() {
        def code = code([from('left'), from('right')])

        when:
        def values = [code.value('right'), code.value('left')]

        then:
        1 * arguments.apply(1) >> CodeBlock.of('r')
        1 * arguments.apply(0) >> CodeBlock.of('l')
        0 * _

        expect:
        values == [CodeBlock.of('r'), CodeBlock.of('l')]
    }

    def 'a question that no premise answers is an error that names the step and its premises: #message'() {
        def code = code(premises)

        when:
        question(code)

        then:
        def error = thrown(IllegalStateException)
        0 * _

        expect:
        error.message == message

        where:
        premises                                 | question                 | message
        []                                       | { it.value() }           | "the step 'c' has no single value. Its premises with a value: none"
        [from('a'), from('b')]                   | { it.value() }           | "the step 'c' has no single value. Its premises with a value: a, b"
        [from('a'), from('b')]                   | { it.value('x') }        | "the step 'c' has no value with the name 'x'. Its premises with a value: a, b"
        [from('a')]                              | { it.body() }            | "the step 'c' has no single body. Its premises with a body: none"
        [each('key'), each('value'), from('a')]  | { it.body() }            | "the step 'c' has no single body. Its premises with a body: key, value"
        [each('key'), from('a')]                 | { it.body('a') }         | "the step 'c' has no body with the name 'a'. Its premises with a body: key"
    }

    def 'a context with another value keeps the values with a name and what it has asked'() {
        def code = code([from('left'), from('right')])

        when:
        def first = code.value('left')
        def replaced = code.with(CodeBlock.of('mapped'))
        def values = [replaced.value(), replaced.value('left')]

        then:
        1 * arguments.apply(0) >> CodeBlock.of('l')
        0 * _

        expect:
        first == CodeBlock.of('l')
        values == [CodeBlock.of('mapped'), CodeBlock.of('l')]
    }

    def 'a body gets a name for its variable and is made one time'() {
        def code = code([each('element')], [new Expr.Body(Optional.of(variable), converted)])

        when:
        def bodies = [code.body(), code.body('element')]

        then:
        1 * locals.declareElement(variable) >> 'sub'
        0 * _

        expect:
        bodies[0].is(bodies[1])
        bodies[0].variable() == 'sub'
    }

    def 'a variable that the code reads itself is bound to its reference and has no name'() {
        def code = code([each('key')], [new Expr.Body(Optional.of(variable), converted)])
        def read = CodeBlock.of('entry.getKey()')

        when:
        code.body('key', read)

        then:
        1 * locals.bind(variable, read)
        0 * _
    }

    def 'a later question reads the variable of a body as the first one does'() {
        def code = code([each('key')], [new Expr.Body(Optional.of(variable), converted)])
        def read = CodeBlock.of('entry.getKey()')

        when:
        def bodies = [code.body('key', read), code.body('key', CodeBlock.of('entry.getKey()')), code.body('key')]

        then:
        1 * locals.bind(variable, read)
        0 * _

        expect:
        bodies*.is(bodies[0]) == [true, true, true]
    }

    def 'a variable that is read in two ways is an error: #name'() {
        def code = code([each('key')], [new Expr.Body(Optional.of(variable), converted)])

        when:
        first(code)
        code.body('key', CodeBlock.of(second))

        then:
        binds * locals.bind(variable, _ as CodeBlock)
        declares * locals.declareElement(variable) >> 'sub'
        def error = thrown(IllegalStateException)
        0 * _

        expect:
        error.message == "the step 'c' reads the variable of the body 'key' in two ways. " +
                'A code states how it is read with its first question for the body'

        where:
        name                  | first                                           | second       | binds | declares
        'a different one'     | { it.body('key', CodeBlock.of('a')) }           | 'b'          | 1     | 0
        'after its own name'  | { it.body('key') }                              | 'b'          | 0     | 1
        'behind a wrap mark'  | { it.body('key', CodeBlock.of('a$Z.b()')) }     | 'a$Z.c()'    | 1     | 0
    }

    def 'a code cannot state how a variable is read that the body does not have'() {
        def code = code([each('otherwise')], [new Expr.Body(Optional.empty(), converted)])

        when:
        code.body('otherwise', CodeBlock.of('x'))

        then:
        def error = thrown(IllegalStateException)
        0 * _

        expect:
        error.message == "the step 'c' has no variable for the body 'otherwise', so a code cannot state how it is read"
    }

    def 'a body without a variable has no name'() {
        def code = code([each('otherwise')], [new Expr.Body(Optional.empty(), converted)])

        when:
        def body = code.body()

        then:
        0 * _

        when:
        body.variable()

        then:
        def error = thrown(IllegalStateException)
        0 * _

        expect:
        error.message == "the step 'c' has no variable with a name of its own for the body 'otherwise'"
    }

    def 'a member is one that the rule of the step requests'() {
        def request = MemberRequest.field(ClassName.get('p', 'F'), CodeBlock.of('null'), 'key')
        def code = code([], [], [request])

        when:
        def reference = code.member('key')

        then:
        1 * method.member('key') >> CodeBlock.of('F')
        0 * _

        expect:
        reference == CodeBlock.of('F')

        when:
        code.member('other')

        then:
        def error = thrown(IllegalStateException)
        0 * _

        expect:
        error.message == 'No member reference for dedup key: other'
    }

    def 'names, local variables and the source version come from the method'() {
        TypeMirror type = Mock()
        def value = CodeBlock.of('v')
        def code = code([])

        when:
        def answers = [code.newName('hint'), code.newName(type), code.local(type, 'n', value), code.sourceVersion()]

        then:
        1 * locals.newName('hint') >> 'hint_'
        1 * locals.lambdaName(type) >> 'x'
        1 * method.local(type, 'n', value) >> CodeBlock.of('var n = v;')
        1 * method.sourceVersion() >> SourceVersion.RELEASE_11
        0 * _

        expect:
        answers == ['hint_', 'x', CodeBlock.of('var n = v;'), SourceVersion.RELEASE_11]
    }
}
