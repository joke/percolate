package io.github.joke.percolate.processor.internal.stages.dump

import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.conversion.Refusal
import io.github.joke.percolate.spi.Subjects
import spock.lang.Specification
import spock.lang.Subject
import spock.lang.Tag

import static io.github.joke.percolate.processor.test.FakeElements.method
import static io.github.joke.percolate.processor.test.Graphs.land
import static io.github.joke.percolate.processor.test.Graphs.node
import static io.github.joke.percolate.processor.test.Graphs.plan
import static io.github.joke.percolate.processor.test.Graphs.rule
import static io.github.joke.percolate.processor.test.Graphs.type

/**
 * The GraphViz text of the goals of one method.
 */
@Tag('unit')
class DotRendererSpec extends Specification {

    @Subject
    DotRenderer renderer = new DotRenderer()

    def 'goals are ellipses, rules are boxes, what no plan reaches is grey, and a refusal is a note'() {
        def root = node()
        def missing = node(number: 1, target: type('C'))
        def leaf = land(root, rule('leaf', 2))
        land(root, rule('needs', 1, Premise.member('x', type('C'))), [missing])
        root.settle(leaf)
        missing.refusals.add(Refusal.of(Subjects.none(), 'no "C"'))

        when:
        def dot = renderer.render(plan(method('map', null), root)) { true }

        then:
        0 * _

        expect:
        dot == '''digraph G {
  label="map()";
  g0 [label="() → Target", shape="ellipse", fillcolor="#D7F0D0"];
'''.replace('shape="ellipse", ', 'shape="ellipse", style="filled", ') + '''  r0_0 [label="leaf (2)", shape="box", style="filled", fillcolor="#EEEEEE"];
  r0_0 -> g0;
  r0_1 [label="needs (1)", shape="box", style="filled", fillcolor="#DDDDDD"];
  r0_1 -> g0;
  g1 [label="() → C", shape="ellipse", style="filled", fillcolor="#DDDDDD"];
  x1_0 [label="no \\"C\\"", shape="note", style="filled", fillcolor="#F8C8C8"];
  x1_0 -> g1;
  g1 -> r0_1;
}
'''
    }

    def 'only the selected rules are drawn, and a goal is drawn one time'() {
        def root = node()
        def shared = node(number: 1)
        def chosen = land(root, rule('two', 1, Premise.member('x', type('A')), Premise.member('y', type('A'))), [shared, shared])
        land(root, rule('other'))

        when:
        def dot = renderer.render(plan(method('map', null), root)) { it.is(chosen) }

        then:
        0 * _

        expect:
        !dot.contains('other')
        dot.count('g1 [label=') == 1
        dot.count('g1 -> r0_0;') == 2
    }

    def 'a refusal without a text at the place is not drawn'() {
        def root = node()
        root.refusals.add(Refusal.at { Optional.empty() })

        expect:
        !renderer.render(plan(method('map', null), root)) { true }.contains('note')
    }

    def 'quotes and backslashes are escaped'() {
        expect:
        renderer.quote('a\\b"c') == '"a\\\\b\\"c"'
    }
}
