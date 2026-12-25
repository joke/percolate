package io.github.joke.percolate.processor.internal.stages.dump;

import io.github.joke.percolate.processor.internal.graph.GoalNode;
import io.github.joke.percolate.processor.internal.graph.MethodPlan;
import io.github.joke.percolate.processor.internal.graph.RuleNode;
import io.github.joke.percolate.processor.internal.graph.Spot;
import jakarta.inject.Inject;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;
import lombok.NoArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

// The GraphViz text of the goals below one method. A goal is an ellipse and a rule is a box; what no plan reaches is
// grey, and a note states a refusal. The text depends only on the goals, so it is the same in each run.
@NoArgsConstructor(onConstructor_ = @Inject)
public class DotRenderer {

    static final String GREY = "#DDDDDD";

    // The text with each rule of each goal that selected accepts.
    public String render(final MethodPlan plan, final Predicate<RuleNode> selected) {
        final var text = new StringBuilder(256)
                .append("digraph G {\n  label=")
                .append(quote(plan.signature()))
                .append(";\n");
        final var drawing = new Drawing(text, Spot.root(plan.signature()), selected, new LinkedHashMap<>());
        goal(drawing, plan.getRoot());
        return text.append("}\n").toString();
    }

    @VisibleForTesting
    void vertex(final Drawing drawing, final Box box) {
        drawing.getText()
                .append("  ")
                .append(box.getId())
                .append(" [label=")
                .append(quote(box.getLabel()))
                .append(", shape=\"")
                .append(box.getShape())
                .append("\", style=\"filled\", fillcolor=\"")
                .append(box.getColor())
                .append("\"];\n");
    }

    @VisibleForTesting
    void edge(final Drawing drawing, final Box from, final Box to) {
        drawing.getText()
                .append("  ")
                .append(from.getId())
                .append(" -> ")
                .append(to.getId())
                .append(";\n");
    }

    @VisibleForTesting
    String quote(final String text) {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    @VisibleForTesting
    Box goal(final Drawing drawing, final GoalNode goal) {
        final var known = drawing.getDrawn().get(goal);
        if (known != null) {
            return known;
        }
        final var color = goal.isReached() ? "#D7F0D0" : GREY;
        final var box = new Box("g" + goal.getNumber(), goal.getGoal().text(), "ellipse", color);
        vertex(drawing, box);
        drawing.getDrawn().put(goal, box);
        refusals(drawing, goal, box);
        rules(drawing, goal, box);
        return box;
    }

    @VisibleForTesting
    void refusals(final Drawing drawing, final GoalNode goal, final Box box) {
        final var refusals = goal.getRefusals();
        for (var index = 0; index < refusals.size(); index++) {
            final var id = "x" + goal.getNumber() + "_" + index;
            refusals.get(index).getText().apply(drawing.getSpot()).ifPresent(text -> note(drawing, id, text, box));
        }
    }

    @VisibleForTesting
    void note(final Drawing drawing, final String id, final String text, final Box box) {
        final var note = new Box(id, text, "note", "#F8C8C8");
        vertex(drawing, note);
        edge(drawing, note, box);
    }

    @VisibleForTesting
    void rules(final Drawing drawing, final GoalNode goal, final Box box) {
        final var rules = goal.getRules();
        for (var index = 0; index < rules.size(); index++) {
            final var rule = rules.get(index);
            if (drawing.getSelected().test(rule)) {
                rule(drawing, rule, box(rule, "r" + goal.getNumber() + "_" + index), box);
            }
        }
    }

    @VisibleForTesting
    void rule(final Drawing drawing, final RuleNode rule, final Box box, final Box goal) {
        vertex(drawing, box);
        edge(drawing, box, goal);
        rule.needs().forEach(needed -> edge(drawing, goal(drawing, needed), box));
    }

    @VisibleForTesting
    Box box(final RuleNode rule, final String id) {
        final var text = rule.getRule().getLabel() + " (" + rule.getRule().getWeight() + ")";
        return new Box(id, text, "box", rule.isReached() ? "#EEEEEE" : GREY);
    }

    // One vertex of the drawing.
    @Value
    static class Box {
        String id;
        String label;
        String shape;
        String color;
    }

    // One drawing that is being made.
    @Value
    static class Drawing {
        StringBuilder text;
        Spot spot;
        Predicate<RuleNode> selected;
        Map<GoalNode, Box> drawn;
    }
}
