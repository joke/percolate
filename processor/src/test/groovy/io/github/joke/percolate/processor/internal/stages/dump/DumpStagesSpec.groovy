package io.github.joke.percolate.processor.internal.stages.dump

import io.github.joke.percolate.processor.Diagnostic
import io.github.joke.percolate.processor.MapperContext
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import java.util.function.Predicate

import static io.github.joke.percolate.processor.test.Graphs.land
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.rule

/**
 * The two views: all rules, and only the selected ones.
 */
@Tag('unit')
class DumpStagesSpec extends Specification {

    GraphDumpWriter writer = Mock()
    MapperContext context = Mock()
    TypeElement mapper = Mock()

    def root = node()
    def winner = land(root, rule('winner'))
    def other = land(root, rule('other', 5))

    def setup() {
        root.settle(winner)
    }

    def 'the full view keeps each rule for a later write'() {
        when:
        new DumpFullGraphStage(writer).run(context)

        then:
        1 * writer.render(context, 'full', { Predicate selected -> selected.test(winner) && selected.test(other) }) >> [
            a: 'b']
        1 * context.keepDebugFiles([a: 'b'])
        0 * _
    }

    def 'the plan view writes only the winners, and reports the warnings'() {
        def warning = Diagnostic.warning(Subjects.none(), 'w')

        when:
        new DumpPlanStage(writer).run(context)

        then:
        1 * writer.render(context, 'plan', { Predicate selected -> selected.test(winner) && !selected.test(other) }) >> [
            a: 'b']
        1 * context.mapperType >> mapper
        1 * writer.write(mapper, [a: 'b']) >> [warning]
        1 * context.report(warning)
        0 * _
    }
}
