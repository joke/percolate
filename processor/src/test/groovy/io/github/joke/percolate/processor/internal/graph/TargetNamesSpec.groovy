package io.github.joke.percolate.processor.internal.graph

import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.processor.test.FakeElements
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.Codegen
import io.github.joke.percolate.spi.Port
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/**
 * {@link TargetNames} on a real in-memory graph: the words for a value, and which values the author declared.
 */
@Tag('unit')
class TargetNamesSpec extends Specification {

    TypeMirror type = FakeType.declared('T')
    MapperGraph graph = new MapperGraph()
    MethodScope scope = new MethodScope(FakeElements.resolved(FakeElements.method('map', type)))

    @Subject
    TargetNames names = new TargetNames()

    def 'the place of #location is "#expected"'() {
        def value = graph.valueFor(scope, location, TypeUse.nonNull(type))

        when:
        def place = names.place(value)

        then:
        0 * _

        expect:
        place == expected

        where:
        location                                                      | expected
        new TargetLocation(new TargetPath([]))                        | 'the return value'
        new TargetLocation(new TargetPath([Port.ARGUMENT]))           | 'the return value'
        new TargetLocation(new TargetPath(['a', 'b']))                | "the target 'a.b'"
        new TargetLocation(new TargetPath(['a', 'b', Port.ARGUMENT])) | "the target 'a.b'"
        new SourceLocation(new AccessPath(['p', 'zip']))              | "the source 'zip'"
    }

    def 'an element is described with the target of its scope and the method'() {
        def element = mapping(target('names'), false)

        when:
        def description = names.describe(element)

        then:
        0 * _

        expect:
        description == "an element of the target 'names' in ${scope.encode()}"
    }

    def 'the value of a null-safe mapping is described as the target itself'() {
        def value = mapping(target('names'), true)

        when:
        def description = names.describe(value)

        then:
        0 * _

        expect:
        description == "the target 'names' in ${scope.encode()}"
    }

    def 'a nested element is described with each level'() {
        def inner = mapping(mapping(target('names'), false), false)

        when:
        def description = names.describe(inner)

        then:
        0 * _

        expect:
        description == "an element of an element of the target 'names' in ${scope.encode()}"
    }

    def 'the return value and a member are declared, also with no operation that uses them'() {
        when:
        def declared = ['', 'name'].collect { names.declaredTarget(target(it)) }

        then:
        0 * _

        expect:
        declared*.get() == ["the return value in ${scope.encode()}", "the target 'name' in ${scope.encode()}"]*.toString()
    }

    def '#what is not declared'() {
        when:
        def declared = names.declaredTarget(graph.valueFor(scope, location, TypeUse.nonNull(type)))

        then:
        0 * _

        expect:
        declared.empty

        where:
        what                           | location
        'a step to a member'           | new TargetLocation(TargetPath.of('name')).asStep()
        'a step to the return value'   | new TargetLocation(TargetPath.of('')).asStep()
        'a source'                     | new SourceLocation(AccessPath.of('p'))
    }

    def 'an element of a container is declared'() {
        def element = mapping(target('names'), false)

        when:
        def declared = names.declaredTarget(element)

        then:
        0 * _

        expect:
        declared.get() == "an element of the target 'names' in ${scope.encode()}"
    }

    def 'an element of a container is an element, also as the value of a null-safe mapping in it'() {
        def element = mapping(target('names'), false)

        when:
        def elements = [element, mapping(element, true)].collect { names.isElement(it) }

        then:
        0 * _

        expect:
        elements == [true, true]
    }

    def 'a target is no element, also as the value of a null-safe mapping'() {
        when:
        def elements = [target('names'), mapping(target('names'), true)].collect { names.isElement(it) }

        then:
        0 * _

        expect:
        elements == [false, false]
    }

    private Value target(final String path) {
        graph.valueFor(scope, new TargetLocation(TargetPath.of(path)), TypeUse.nonNull(type))
    }

    private AddValue add(final Value value) {
        new AddValue(value.scope, value.loc, value.use)
    }

    // The result for each element of a mapping that makes output.
    private Value mapping(final Value output, final boolean ownerBinding) {
        def child = new ChildScopeDecl(TypeUse.nonNull(type), TypeUse.nonNull(type), ownerBinding)
        def source = add(graph.valueFor(output.scope, new SourceLocation(AccessPath.of('p')), TypeUse.nonNull(type)))
        def port = new PortBinding(Port.byType('source', TypeUse.nonNull(type)), source)
        def operation = graph.apply(new AddOperation('map', Stub(Codegen), 1, false, [port], add(output),
                Optional.of(child), [] as Set, [], Optional.empty()))
        graph.elementResultOf(operation).get()
    }
}
