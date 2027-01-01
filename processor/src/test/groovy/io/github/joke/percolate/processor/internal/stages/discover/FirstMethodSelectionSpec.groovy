package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.processor.model.ReverseDeclaration
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.spi.Subjects
import javax.lang.model.element.ExecutableElement
import javax.lang.model.element.Name
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror
import javax.lang.model.util.Types

import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.internal.stages.discover.ReverseFixtures.directives

/** The types select the first method, and a name selects between those. */
@Tag('unit')
class FirstMethodSelectionSpec extends Specification {

    Types types = Stub()
    MethodSources sources = Stub()
    CallableMethodIndexer indexer = Mock()
    CallableMethodFilter filter = Mock()
    FirstMethodSelection selection = new FirstMethodSelection(types, sources, indexer, filter)

    TypeMirror entity = Mock()
    TypeMirror dto = Mock()
    TypeElement mapperType = Mock()
    MapperContext ctx = new MapperContext(mapperType)

    def setup() {
        types.isSameType(entity, entity) >> true
        types.isSameType(dto, dto) >> true
    }

    // A method with one source parameter.
    ReadMethod method(String name, TypeMirror takes, TypeMirror gives, Map values = [:]) {
        ExecutableElement element = Stub()
        Name simple = Stub()
        element.simpleName >> simple
        simple.toString() >> name
        def resolved = new ResolvedMethod(element, gives, [takes], [])
        def given = directives(resolved)
        sources.types(given) >> (values.sources == null ? [takes] : values.sources)
        new ReadMethod(given, values.reverse ? [new ReverseDeclaration(Optional.empty(), Subjects.none())] : [])
    }

    ReadMethod back() {
        method('back', dto, entity, [reverse: true])
    }

    def select(ReadMethod reverse, String name, List<ReadMethod> all) {
        selection.select(reverse, new ReverseDeclaration(Optional.ofNullable(name), Subjects.none()), all, ctx)
    }

    def 'the one method with the opposite types is the first one'() {
        def reverse = back()
        def to = method('to', entity, dto)
        def unrelated = method('other', entity, entity)

        expect:
        select(reverse, null, [reverse, to, unrelated]).first.get().is(to)
    }

    def 'no candidate is an error that says the types'() {
        def reverse = back()

        expect:
        select(reverse, null, [reverse]).error.get() == 'no method can be the first one. It is an abstract method of ' +
                "the mapper without @Reverse that takes ${entity} and returns ${dto}"
    }

    def 'two candidates need a name'() {
        def reverse = back()

        expect:
        select(reverse, null, [method('toA', entity, dto), method('toB', entity, dto)]).error.get() ==
                "more than one method can be the first one: 'toA(${entity})' and 'toB(${entity})'. Name one, such as " +
                '@Reverse("toA")'
    }

    def 'a name selects between the candidates'() {
        def reverse = back()
        def toB = method('toB', entity, dto)

        expect:
        select(reverse, 'toB', [method('toA', entity, dto), toB]).first.get().is(toB)
    }

    def 'two candidates with the name are an error'() {
        def reverse = back()

        expect:
        select(reverse, 'to', [method('to', entity, dto), method('to', entity, dto)]).error.get()
                .startsWith("more than one method 'to' can be the first one")
    }

    def 'a named method that is a reverse is no candidate'() {
        def reverse = back()
        def named = method('to', entity, dto, [reverse: true])

        expect:
        select(reverse, 'to', [named]).error.get() == "'to(${entity})' is a reverse itself"
    }

    def 'a named method with different types is no candidate'() {
        def reverse = back()

        expect:
        select(reverse, 'to', [method('to', entity, entity)]).error.get() ==
                "'to(${entity})' does not take ${entity} and return ${dto}"
    }

    def 'a named method without exactly one source parameter is no candidate'() {
        def reverse = back()

        expect:
        select(reverse, 'to', [method('to', entity, dto, [sources: []])]).error.get()
                .endsWith('does not have exactly one parameter that is not @Ambient')
    }

    def 'a reverse needs one source parameter'() {
        def reverse = method('back', dto, entity, [sources: [dto, dto]])

        expect:
        select(reverse, null, []).error.get() ==
                'a method that is a reverse needs exactly one parameter that is not @Ambient'
    }

    def 'a name that no abstract method has says whether a method with a body has it: #implemented'() {
        def reverse = back()
        def other = method('other', entity, dto)
        def found = [method(implemented, entity, dto).directives.method]

        when:
        def result = select(reverse, 'to', [other])

        then:
        1 * indexer.index(mapperType, []) >> []
        1 * filter.implemented([]) >> found
        0 * _

        expect:
        result.error.get() == text

        where:
        implemented | text
        'to'        | "'to' has a body, so it declares nothing that can be reversed"
        'else'      | "the mapper has no abstract method 'to'"
    }
}
