package io.github.joke.percolate.processor

import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.SourceVersion

@Tag('unit')
class ProcessorOptionsReaderSpec extends Specification {

    ProcessorOptionsReader reader = new ProcessorOptionsReader()

    def 'absent percolate.nullable.annotations yields empty set'() {
        when:
        def options = reader.from([:])

        then:
        0 * _

        expect:
        options.customNullableAnnotations == [] as Set
    }

    def 'single FQN parses to singleton set'() {
        when:
        def options = reader.from([
                'percolate.nullable.annotations': 'com.example.Nullable'
        ])

        then:
        0 * _

        expect:
        options.customNullableAnnotations == ['com.example.Nullable'] as Set
    }

    def 'comma-separated FQNs yield each entry'() {
        when:
        def options = reader.from([
                'percolate.nullable.annotations': 'com.example.Nullable,org.foo.Optional'
        ])

        then:
        0 * _

        expect:
        options.customNullableAnnotations == ['com.example.Nullable', 'org.foo.Optional'] as Set
    }

    def 'empty value yields empty set'() {
        when:
        def options = reader.from(['percolate.nullable.annotations': ''])

        then:
        0 * _

        expect:
        options.customNullableAnnotations == [] as Set
    }

    def 'blank entries between and after commas are dropped'() {
        when:
        def options = reader.from(['percolate.nullable.annotations': 'a,,b,'])

        then:
        0 * _

        expect:
        options.customNullableAnnotations == ['a', 'b'] as Set
    }

    def 'the custom nullable set is an immutable copy decoupled from the caller-supplied set'() {
        def input = ['com.example.Nullable'] as Set
        def options = ProcessorOptions.builder()
                .debugGraphs(false)
                .customNullableAnnotations(input)
                .localsFinal(false)
                .localsVar(false)
                .parametersFinal(false)
                .methodsFinal(false)
                .classesFinal(false)
                .docTags(false)
                .raw([:])
                .build()

        when:
        input << 'added.after.construction'

        then:
        0 * _

        expect:
        options.customNullableAnnotations == ['com.example.Nullable'] as Set

        when:
        options.customNullableAnnotations << 'x'

        then:
        def error = thrown(UnsupportedOperationException)
        0 * _

        expect:
        error instanceof UnsupportedOperationException
    }

    def 'debug.graphs and docTags default to false when absent'() {
        when:
        def options = reader.from([:])

        then:
        0 * _

        expect:
        !options.debugGraphs
        !options.docTags
    }

    def 'percolate.debug.graphs and percolate.docTags parse the true flag'() {
        when:
        def options = reader.from([
                'percolate.debug.graphs': 'true',
                'percolate.docTags'     : 'true'
        ])

        then:
        0 * _

        expect:
        options.debugGraphs
        options.docTags
    }

    def 'flags parse case-insensitively'() {
        when:
        def finalLocals = reader.from(['percolate.locals.final': 'TRUE']).localsFinal
        def docTags = reader.from(['percolate.docTags': 'True']).docTags

        then:
        0 * _

        expect:
        finalLocals
        docTags
    }

    def 'an unrecognised flag value is treated as false'() {
        when:
        def debugGraphs = reader.from(['percolate.debug.graphs': 'yes']).debugGraphs

        then:
        0 * _

        expect:
        !debugGraphs
    }

    def 'locals.final and locals.var default to false when absent'() {
        when:
        def options = reader.from([:])

        then:
        0 * _

        expect:
        !options.localsFinal
        !options.localsVar
    }

    def 'percolate.locals.final and percolate.locals.var parse the true flag'() {
        when:
        def options = reader.from([
                'percolate.locals.final': 'true',
                'percolate.locals.var'  : 'true'
        ])

        then:
        0 * _

        expect:
        options.localsFinal
        options.localsVar
    }

    def 'absent helper options default to private and static'() {
        when:
        def style = reader.helperStyle([:])

        then:
        0 * _

        expect:
        style.visibility == MemberVisibility.PRIVATE
        style.membersStatic
    }

    def 'percolate.helpers.visibility parses case-insensitively'() {
        when:
        def style = reader.helperStyle(['percolate.helpers.visibility': raw])

        then:
        0 * _

        expect:
        style.visibility == parsed

        where:
        raw         | parsed
        'private'   | MemberVisibility.PRIVATE
        'package'   | MemberVisibility.PACKAGE
        'protected' | MemberVisibility.PROTECTED
        'public'    | MemberVisibility.PUBLIC
        'PROTECTED' | MemberVisibility.PROTECTED
        'Public'    | MemberVisibility.PUBLIC
    }

    def 'an unrecognised percolate.helpers.visibility degrades to private rather than failing the round'() {
        when:
        def style = reader.helperStyle(['percolate.helpers.visibility': raw])

        then:
        0 * _

        expect:
        style.visibility == MemberVisibility.PRIVATE

        where:
        raw << ['wombat', '', 'PRIVATE_ACCESS', null]
    }

    def 'percolate.helpers.static is on unless explicitly set to something other than true'() {
        when:
        def style = reader.helperStyle(['percolate.helpers.static': raw])

        then:
        0 * _

        expect:
        style.membersStatic == expected

        where:
        raw     | expected
        'true'  | true
        'TRUE'  | true
        'True'  | true
        'false' | false
        'no'    | false
        ''      | false
    }

    def 'a strategy-consumed option is carried raw rather than parsed into a field'() {
        when:
        def options = reader.from(['percolate.switch.style': 'classic', 'percolate.time.zone': 'Europe/Berlin'])

        then:
        0 * _

        expect:
        options.raw['percolate.switch.style'] == 'classic'
        options.raw['percolate.time.zone'] == 'Europe/Berlin'
    }

    def 'parameters.final, methods.final and classes.final default to false when absent'() {
        when:
        def options = reader.from([:])

        then:
        0 * _

        expect:
        !options.parametersFinal
        !options.methodsFinal
        !options.classesFinal
    }

    def 'percolate.parameters.final, percolate.methods.final and percolate.classes.final parse the true flag'() {
        when:
        def options = reader.from([
                'percolate.parameters.final': 'true',
                'percolate.methods.final'   : 'true',
                'percolate.classes.final'   : 'true'
        ])

        then:
        0 * _

        expect:
        options.parametersFinal
        options.methodsFinal
        options.classesFinal
    }

    def 'an absent strategy-consumed option is simply missing from the raw map'() {
        when:
        def options = reader.from([:])

        then:
        0 * _

        expect:
        !options.raw.containsKey('percolate.time.zone')
    }

    def 'PercolateProcessor supports the latest source version the compiler offers'() {
        when:
        def supported = new PercolateProcessor().supportedSourceVersion

        then:
        0 * _

        expect:
        supported == SourceVersion.latestSupported()
    }

    def 'nullableAnnotations drops empty segments so a trailing comma is harmless'() {
        when:
        def annotations = reader.nullableAnnotations(['percolate.nullable.annotations': 'a,,b,'])

        then:
        0 * _

        expect:
        annotations == ['a', 'b'] as Set
    }

    def 'nullableAnnotations is empty when the option is absent or blank'() {
        when:
        def absent = reader.nullableAnnotations([:])
        def blank = reader.nullableAnnotations(['percolate.nullable.annotations': ''])

        then:
        0 * _

        expect:
        absent.empty
        blank.empty
    }

    def 'flag is true only for the literal true, case-insensitively'() {
        when:
        def actual = reader.flag(['k': raw], 'k')

        then:
        0 * _

        expect:
        actual == parsed

        where:
        raw     | parsed
        'true'  | true
        'TRUE'  | true
        'false' | false
        'yes'   | false
        ''      | false
    }

    def 'flag defaults to false for an absent key'() {
        when:
        def actual = reader.flag([:], 'k')

        then:
        0 * _

        expect:
        !actual
    }

    def 'componentModel strips surrounding spaces and ignores case'() {
        when:
        def token = reader.componentModel(['percolate.component.model': raw])

        then:
        0 * _

        expect:
        token == parsed

        where:
        raw         | parsed
        'spring'    | 'spring'
        ' Spring '  | 'spring'
        'CDI'       | 'cdi'
        'sprnig'    | 'sprnig'
        ''          | 'default'
        '   '       | 'default'
        null        | 'default'
    }

    def 'componentModel is default when the option is absent'() {
        when:
        def token = reader.componentModel([:])

        then:
        0 * _

        expect:
        token == 'default'
    }

    def 'withValues drops an option that javac hands over without a value'() {
        when:
        def options = reader.withValues(['percolate.component.model': null, 'percolate.time.zone': 'UTC'])

        then:
        0 * _

        expect:
        options == ['percolate.time.zone': 'UTC']
    }
}
