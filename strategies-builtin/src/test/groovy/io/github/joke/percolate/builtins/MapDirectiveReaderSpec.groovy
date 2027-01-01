package io.github.joke.percolate.builtins

import io.github.joke.percolate.spi.directive.Reversal
import io.github.joke.percolate.spi.directive.DirectiveInput
import io.github.joke.percolate.spi.directive.DirectiveSink
import io.github.joke.percolate.spi.conversion.Goal
import io.github.joke.percolate.spi.Subject
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.AnnotationMirror
import javax.lang.model.element.AnnotationValue
import javax.lang.model.element.ExecutableElement

/**
 * The pure helpers of {@link MapDirectiveReader}. The reader as a whole is {@code @CoverageIgnore} and covered
 * end-to-end.
 */
@Tag('unit')
class MapDirectiveReaderSpec extends Specification {

    MapDirectiveReader reader = new MapDirectiveReader()

    def 'the reverse of "#key" is the same input'() {
        def input = DirectiveInput.scalar(key, 'x', Subjects.none())

        expect:
        reader.reversal(input).get() == Reversal.replacedBy(input)

        where:
        key << ['format', 'zone']
    }

    def 'a default value is dropped in the reverse, and a constant states nothing'() {
        expect:
        reader.reversal(DirectiveInput.scalar('defaultValue', 'x', Subjects.none())).get() == Reversal.dropped()
        !reader.reversal(DirectiveInput.scalar('constant', 'x', Subjects.none())).present
    }

    def 'bindArgument binds the source to the argument of #targetPath, not to the target'() {
        Subject subject = Mock()
        DirectiveSink sink = Mock()

        when:
        reader.bindArgument(targetPath, ['person', 'name'], subject, sink)

        then:
        1 * sink.bind(argument, ['person', 'name'], subject)
        0 * _

        where:
        targetPath         | argument
        []                 | [Goal.ARGUMENT]
        ['address', 'zip'] | ['address', 'zip', Goal.ARGUMENT]
    }

    def 'attach offers "#key" of an entry with an argument (#hasArgument) to the target and #argumentInputs arguments'() {
        DirectiveSink sink = Mock()
        def input = DirectiveInput.scalar(key, 'x', Subjects.none())

        when:
        reader.attach(['born'], hasArgument, input, sink)

        then:
        1 * sink.input(['born'], input)
        argumentInputs * sink.input(['born', Goal.ARGUMENT], input)
        0 * _

        where:
        key            | hasArgument | argumentInputs
        'format'       | false       | 0
        'format'       | true        | 1
        'defaultValue' | true        | 0
    }

    def 'toInput carries the member key and its written text, positioned at the annotation value'() {
        ExecutableElement method = Mock()
        AnnotationMirror mirror = Mock()
        AnnotationValue value = Mock()

        when:
        def input = reader.toInput(method, mirror, 'format', value)

        then:
        1 * value.value >> 'yyyy-MM-dd'
        0 * _

        expect:
        input.key == 'format'
        input.value.get() == 'yyyy-MM-dd'
        input.subject.mirror.is(mirror)
        input.subject.value.is(value)
    }

    // @Map's own shape rules: source XOR constant, and defaultValue requires a source. Each violation declines the
    // whole entry — nothing is bound — and rejects the declaration positioned at the member that caused it, which is
    // where the IDE underlines. Covered here rather than only end-to-end, so the positioning is pinned per rule.
    def 'declinesShape rejects an entry declaring both a source and a constant, positioned at the constant'() {
        ExecutableElement method = Mock()
        AnnotationMirror mirror = Mock()
        AnnotationValue target = Mock()
        AnnotationValue source = Mock()
        AnnotationValue constant = Mock()
        DirectiveSink sink = Mock()

        when:
        def declined = reader.declinesShape(method, mirror, [target: target, source: source, constant: constant], sink)

        then:
        1 * sink.reject(
                { Subject it -> positions(it, method, mirror, constant) },
                "@Map declares both 'source' and 'constant'; they are mutually exclusive")
        0 * _

        expect:
        declined
    }

    def 'declinesShape rejects an entry declaring neither a source nor a constant, positioned at the target'() {
        ExecutableElement method = Mock()
        AnnotationMirror mirror = Mock()
        AnnotationValue target = Mock()
        DirectiveSink sink = Mock()

        when:
        def declined = reader.declinesShape(method, mirror, [target: target], sink)

        then:
        1 * sink.reject(
                { Subject it -> positions(it, method, mirror, target) },
                "@Map must declare a 'source' or a 'constant'")
        0 * _

        expect:
        declined
    }

    def 'declinesShape positions a missing source or constant at the annotation if no target is written'() {
        ExecutableElement method = Mock()
        AnnotationMirror mirror = Mock()
        DirectiveSink sink = Mock()

        when:
        def declined = reader.declinesShape(method, mirror, [:], sink)

        then:
        1 * sink.reject(
                { Subject it -> positions(it, method, mirror, null) },
                "@Map must declare a 'source' or a 'constant'")
        0 * _

        expect:
        declined
    }

    def 'declinesShape rejects a defaultValue written without a source, positioned at the defaultValue'() {
        ExecutableElement method = Mock()
        AnnotationMirror mirror = Mock()
        AnnotationValue target = Mock()
        AnnotationValue constant = Mock()
        AnnotationValue defaultValue = Mock()
        DirectiveSink sink = Mock()

        when:
        def declined = reader.declinesShape(
                method, mirror, [target: target, constant: constant, defaultValue: defaultValue], sink)

        then:
        1 * sink.reject(
                { Subject it -> positions(it, method, mirror, defaultValue) },
                "@Map 'defaultValue' requires a 'source'")
        0 * _

        expect:
        declined
    }

    def 'declinesShape rejects a using that names no method call, positioned at the using: #message'() {
        ExecutableElement method = Mock()
        AnnotationMirror mirror = Mock()
        AnnotationValue using = Mock()
        DirectiveSink sink = Mock()

        when:
        def declined = reader.declinesShape(method, mirror, members(using), sink)

        then:
        (1.._) * using.value >> name
        1 * sink.reject({ Subject it -> positions(it, method, mirror, using) }, message)
        0 * _

        expect:
        declined

        where:
        name | members                                                  | message
        ''   | { [source: Mock(AnnotationValue), using: it] }           | "@Map 'using' is empty. Name a method, or remove it"
        'f'  | { [constant: Mock(AnnotationValue), using: it] }         | '@Map declares \'using\' = "f" and \'constant\'. A constant is not converted by a method; remove one of them'
    }

    def 'declinesShape rejects an option that a using without a source cannot have: #option'() {
        ExecutableElement method = Mock()
        AnnotationMirror mirror = Mock()
        AnnotationValue using = Mock()
        DirectiveSink sink = Mock()

        when:
        def declined = reader.declinesShape(method, mirror, [using: using, (option): Mock(AnnotationValue)], sink)

        then:
        1 * using.value >> 'f'
        1 * sink.reject({ Subject it -> positions(it, method, mirror, using) }, "@Map '${option}' requires a 'source'")
        0 * _

        expect:
        declined

        where:
        option << ['defaultValue', 'format', 'zone']
    }

    def 'declinesShape accepts a using without a source and without an option'() {
        ExecutableElement method = Mock()
        AnnotationMirror mirror = Mock()
        AnnotationValue using = Mock()
        DirectiveSink sink = Mock()

        when:
        def declined = reader.declinesShape(method, mirror, [using: using], sink)

        then:
        1 * using.value >> 'f'
        0 * _

        expect:
        !declined
    }

    def 'declinesShape accepts a using with a source'() {
        ExecutableElement method = Mock()
        AnnotationMirror mirror = Mock()
        AnnotationValue using = Mock()
        DirectiveSink sink = Mock()

        when:
        def declined = reader.declinesShape(method, mirror, [source: Mock(AnnotationValue), using: using], sink)

        then:
        1 * using.value >> 'f'
        0 * _

        expect:
        !declined
    }

    def 'declinesShape accepts a using with a source and an option'() {
        ExecutableElement method = Mock()
        AnnotationMirror mirror = Mock()
        AnnotationValue using = Mock()
        DirectiveSink sink = Mock()

        when:
        def declined = reader.declinesShape(method, mirror,
                [source: Mock(AnnotationValue), using: using, defaultValue: Mock(AnnotationValue)], sink)

        then:
        1 * using.value >> 'f'
        0 * _

        expect:
        !declined
    }

    def 'declinesShape accepts a well-shaped entry, rejecting nothing'() {
        ExecutableElement method = Mock()
        AnnotationMirror mirror = Mock()
        DirectiveSink sink = Mock()

        when:
        def declined = reader.declinesShape(method, mirror, written, sink)

        then:
        0 * _

        expect:
        !declined

        where:
        shape                       | written
        'a source alone'            | [target: Mock(AnnotationValue), source: Mock(AnnotationValue)]
        'a constant alone'          | [target: Mock(AnnotationValue), constant: Mock(AnnotationValue)]
        'a source and defaultValue' | [target: Mock(AnnotationValue), source: Mock(AnnotationValue),
                                       defaultValue: Mock(AnnotationValue)]
    }

    def 'a zone that java.time.ZoneId does not know is rejected at its value: #written'() {
        ExecutableElement method = Mock()
        AnnotationMirror mirror = Mock()
        DirectiveSink sink = Mock()
        AnnotationValue value = Mock()

        when:
        reader.rejectUnknownZone(method, mirror, [zone: value], sink)

        then:
        (1.._) * value.value >> written
        rejections * sink.reject(
                { it != null },
                'zone "Nowhere" is not a zone that java.time.ZoneId knows')
        0 * _

        where:
        written         | rejections
        'Nowhere'       | 1
        'Europe/Berlin' | 0
    }

    def 'an entry without a zone is not rejected for one'() {
        DirectiveSink sink = Mock()

        when:
        reader.rejectUnknownZone(Mock(ExecutableElement), Mock(AnnotationMirror), [:], sink)

        then:
        0 * _
    }

    // A subject is opaque and compares by identity, so it is checked through the position the emitter resolves it to.
    private static boolean positions(
            final Subject subject,
            final ExecutableElement method,
            final AnnotationMirror mirror,
            final AnnotationValue value) {
        def position = Subjects.resolve(subject, method)
        position.element.is(method) && position.mirror.is(mirror) && position.value.is(value)
    }
}
