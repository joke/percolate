package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.processor.model.Fill
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subject
import io.github.joke.percolate.spi.directive.UnmappedLevel
import spock.lang.Specification
import spock.lang.Tag

import static io.github.joke.percolate.processor.internal.stages.resolve.EqualNames.Role.BELOW
import static io.github.joke.percolate.processor.internal.stages.resolve.EqualNames.Role.ONLY
import static io.github.joke.percolate.processor.internal.stages.resolve.EqualNames.Role.TOP
import static io.github.joke.percolate.processor.test.Graphs.input
import static io.github.joke.percolate.processor.test.Graphs.inputs
import static io.github.joke.percolate.processor.test.Graphs.type

/** The objects that a mapping of equal names reads, each with its path and its types. */
@Tag('unit')
class MappingSourcesSpec extends Specification {

    ResolveCtx ctx = Mock()
    SourceReads reads = Mock()
    SourcePathCheck sourcePaths = Mock()
    SourcePaths paths = Mock()
    CreationCheck creation = Mock()
    MappingSources sources = new MappingSources(reads, sourcePaths, paths, creation)

    Subject method = Mock()
    Subject declared = Mock()
    List<NameError> errors = []

    TargetCheck.Scope scope(final Map values = [:]) {
        new TargetCheck.Scope(ctx, [:], method, errors, false,
                values.inputs ?: inputs(input('person', type('Person'))), UnmappedLevel.ERROR, [])
    }

    EqualNames.Source found(final String path, final EqualNames.Role role = ONLY) {
        new EqualNames.Source(path.split('\\.') as List, [type('Person')], declared, role)
    }

    Fill fill(final List<String> source, final List<String> over = []) {
        new Fill([], source, over, declared)
    }

    def 'a mapping without a source takes the one parameter that is not ambient'() {
        expect:
        sources.pathOf(scope(inputs: inputs(input('person', type('Person')), input('locale', type('L'), true))),
                fill([])) == ['person']
        sources.pathOf(scope(), fill(['a', 'b'])) == ['a', 'b']
        sources.pathOf(scope(inputs: inputs(input('a', type('A')), input('b', type('B')))), fill([])) == []
        sources.pathOf(scope(inputs: inputs(input('a', type('A'), true))), fill([])) == []
        sources.pathOf(scope(inputs: inputs(input('a', type('A'), true))), fill(['a'])) == ['a']
    }

    def 'a method without one such parameter needs a source'() {
        expect:
        sources.noSource(scope(inputs: inputs(input('a', type('A')), input('b', type('B')), input('c', type('C'), true))))
                == '@MapAll needs a source, because the method has more than one parameter: a, b'
        sources.noSource(scope(inputs: inputs(input('c', type('C'), true))))
                == '@MapAll needs a source, because the method has no parameter without @Ambient'
    }

    def 'a mapping without a source in a method with two parameters is an error'() {
        def two = scope(inputs: inputs(input('a', type('A')), input('b', type('B'))))

        when:
        def result = sources.source(two, fill([]), ONLY)

        then:
        0 * _

        expect:
        result.empty
        errors*.message == ['@MapAll needs a source, because the method has more than one parameter: a, b']
        errors*.subject.every { it.is(declared) }
    }

    def 'a wrong path is the error of a declared source path'() {
        def target = scope()

        when:
        def result = sources.object(target, ['person', 'adress'], declared, ONLY)

        then:
        1 * sourcePaths.text(['person', 'adress'], target.inputs, ctx) >> Optional.of('wrong')
        0 * _

        expect:
        result.empty
        errors*.message == ['wrong']
        errors*.subject.every { it.is(declared) }
    }

    def 'a path to a sequence is an error that names the sequence'() {
        def target = scope()

        when:
        def result = sources.object(target, ['person', 'pets'], declared, ONLY)

        then:
        1 * sourcePaths.text(['person', 'pets'], target.inputs, ctx) >> Optional.empty()
        1 * paths.resolve(['person', 'pets'], target.inputs, ctx) >> new SourcePath([], [type('Optional')])
        1 * creation.peeled(type('Optional'), ctx) >> type('List')
        1 * reads.isSequence(type('List'), ctx) >> true
        0 * _

        expect:
        result.empty
        errors*.message == ["the source 'person.pets' is a " + type('Optional').text() + ', and @MapAll reads the'
                + ' properties of one object. Declare @MapAll on a method that converts one element']
    }

    def 'a correct path gives the object with its types and its role'() {
        def target = scope()

        when:
        def result = sources.object(target, ['person'], declared, BELOW)

        then:
        1 * sourcePaths.text(['person'], target.inputs, ctx) >> Optional.empty()
        1 * paths.resolve(['person'], target.inputs, ctx) >> new SourcePath([], [type('Person')])
        1 * creation.peeled(type('Person'), ctx) >> type('Person')
        1 * reads.isSequence(type('Person'), ctx) >> false
        0 * _

        expect:
        result.get() == found('person', BELOW)
        errors.empty
    }

    def 'a mapping without an over has its source only'() {
        MappingSources spied = Spy(constructorArgs: [reads, sourcePaths, paths, creation])
        def target = scope()
        def declaration = fill(['person'])

        when:
        def result = spied.mapping(target, declaration)

        then:
        1 * spied.source(target, declaration, ONLY) >> Optional.of(found('person'))
        1 * spied._
        0 * _

        expect:
        result.get() == new EqualNames.Mapping(found('person'), Optional.empty())
    }

    def 'a mapping with an over has two objects, and needs both: #source, #over'() {
        MappingSources spied = Spy(constructorArgs: [reads, sourcePaths, paths, creation])
        def target = scope()
        def declaration = fill(['patch'], ['current'])

        when:
        def result = spied.mapping(target, declaration)

        then:
        1 * spied.source(target, declaration, TOP) >> Optional.ofNullable(source ? found('patch', TOP) : null)
        1 * spied.object(target, ['current'], declared, BELOW) >>
                Optional.ofNullable(over ? found('current', BELOW) : null)
        1 * spied._
        0 * _

        expect:
        result == Optional.ofNullable(source && over
                ? new EqualNames.Mapping(found('patch', TOP), Optional.of(found('current', BELOW))) : null)

        where:
        source | over
        true   | true
        false  | true
        true   | false
    }

    def 'a derived mapping keeps its mark and its excluded names'() {
        MappingSources spied = Spy(constructorArgs: [reads, sourcePaths, paths, creation])
        def target = scope()
        def declaration = new Fill([], ['person'], [], declared, true, ['name'] as Set)

        when:
        def result = spied.mapping(target, declaration)

        then:
        1 * spied.source(target, declaration, ONLY) >> Optional.of(found('person'))
        1 * spied._
        0 * _

        expect:
        result.get() == new EqualNames.Mapping(found('person'), Optional.empty(), true, ['name'] as Set)
    }
}
