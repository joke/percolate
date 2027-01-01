package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.model.MethodDirectives
import io.github.joke.percolate.processor.model.ReverseDeclaration
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.spi.Subject
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.directives

/** Which declarations a method gets, and where the errors of a reverse stand. */
@Tag('unit')
class ReverseMappingSpec extends Specification {

    FirstMethodSelection selection = Mock()
    ReverseDerivation derivation = Mock()
    ReverseMapping mapping = new ReverseMapping(selection, derivation)

    Subject first = Mock()
    Subject second = Mock()
    ExecutableElement element = Stub()
    Name name = Stub()
    def setup() {
        element.simpleName >> name
        name.toString() >> 'map'
    }

    ResolvedMethod method = new ResolvedMethod(element, null, [], [])
    MethodDirectives own = directives(method)
    ReadMethod to = new ReadMethod(directives(method), [])
    MapperContext ctx = new MapperContext(Mock(TypeElement))

    ReadMethod reverse(Subject... subjects) {
        new ReadMethod(own, subjects.collect { new ReverseDeclaration(Optional.empty(), it) })
    }

    def 'a method that is no reverse keeps its directives'() {
        when:
        def result = mapping.apply(reverse(), [], ctx)

        then:
        0 * _

        expect:
        result.is(own)
    }

    def 'a second reverse declaration is an error at it'() {
        when:
        def result = mapping.apply(reverse(first, second), [], ctx)

        then:
        0 * _

        expect:
        result.is(own)
        ctx.diagnostics*.position == [second]
        ctx.diagnostics*.message == ['map(): the method is declared as a reverse two times. Remove one of the declarations']
        ctx.isBroken(element)
    }

    def 'the first method gives the derived directives, and each of their errors stands at the reverse'() {
        def method = reverse(first)
        def derived = new Derived()
        derived.errors << 'wrong'
        def merged = directives(this.method)
        ReverseMapping spied = Spy(constructorArgs: [selection, derivation])

        when:
        def result = spied.apply(method, [to], ctx)

        then:
        1 * selection.select(method, method.reverses[0], [to], ctx) >>
                new FirstMethodSelection.Selection(Optional.of(to), Optional.empty())
        1 * derivation.derive(to.directives, own, first) >> derived
        1 * derivation.merged(own, derived) >> merged
        1 * spied.report(ctx, method, first, 'wrong') >> { }
        1 * spied.derived(method, method.reverses[0], [to], ctx) >> { callRealMethod() }
        1 * spied.derive(method, to, first, ctx) >> { callRealMethod() }
        1 * spied._
        0 * _

        expect:
        result.is(merged)
    }

    def 'without a first method the error is reported and the own directives stay'() {
        def method = reverse(first)

        when:
        def result = mapping.derived(method, method.reverses[0], [to], ctx)

        then:
        1 * selection.select(method, method.reverses[0], [to], ctx) >>
                new FirstMethodSelection.Selection(Optional.empty(), Optional.of('none'))
        0 * _

        expect:
        result.is(own)
        ctx.diagnostics*.message == ['map(): none']
        ctx.diagnostics*.position == [first]
    }
}
