package io.github.joke.percolate.processor.test

import io.github.joke.percolate.spi.conversion.Answer
import io.github.joke.percolate.spi.conversion.Goal
import io.github.joke.percolate.spi.ResolveCtx
import java.util.stream.Stream
import io.github.joke.percolate.lib.javapoet.CodeBlock
import io.github.joke.percolate.processor.internal.graph.Binding
import io.github.joke.percolate.processor.internal.graph.GoalKey
import io.github.joke.percolate.processor.internal.graph.GoalNode
import io.github.joke.percolate.processor.internal.graph.Input
import io.github.joke.percolate.processor.internal.graph.MethodInputs
import io.github.joke.percolate.processor.internal.graph.MethodPlan
import io.github.joke.percolate.processor.internal.graph.Operand
import io.github.joke.percolate.processor.internal.graph.RuleNode
import io.github.joke.percolate.processor.internal.stages.resolve.SourcePath
import io.github.joke.percolate.spi.conversion.RuleStrategy
import io.github.joke.percolate.spi.Extension
import io.github.joke.percolate.spi.method.MethodCandidate
import io.github.joke.percolate.spi.type.Nullability
import io.github.joke.percolate.spi.code.CodeContext
import io.github.joke.percolate.spi.code.Codegen
import io.github.joke.percolate.spi.conversion.Premise
import io.github.joke.percolate.spi.method.Receiver
import io.github.joke.percolate.spi.conversion.Rule
import io.github.joke.percolate.spi.method.ThisReceiver
import io.github.joke.percolate.spi.type.TypeUse

import javax.lang.model.element.Element

/**
 * Small builders for the values of the search: types, goals, rules and their nodes. All of them are real values, so a
 * spec mocks only the collaborators that it talks to.
 */
class Graphs {

    static final Codegen CODE = { CodeContext code -> CodeBlock.of('code') } as Codegen

    static class FirstStrategy implements RuleStrategy {
        @Override
        Stream<Answer> rules(final Goal goal, final ResolveCtx ctx) { Stream.empty() }
    }

    static class SecondStrategy implements RuleStrategy {
        @Override
        Stream<Answer> rules(final Goal goal, final ResolveCtx ctx) { Stream.empty() }
    }

    static TypeUse type(final String name, final Object... arguments) {
        FakeType.use(FakeType.declared(name, arguments*.type as javax.lang.model.type.TypeMirror[]))
    }

    static TypeUse nullable(final String name) {
        type(name).withNullness(Nullability.NULLABLE)
    }

    static Binding binding(final Map values = [:]) {
        new Binding(values.options ?: [], values.members ?: [:], values.path ?: [], values.bound ?: false, (values.ignored ?: []) as Set)
    }

    /** A resolved source path: each segment with the members that {@code members} names for it. */
    static SourcePath sourcePath(final String dotted, final List<TypeUse> types = [],
                                 final Map<String, Element> members = [:]) {
        new SourcePath(dotted.split('\\.').collect { String name ->
            new SourcePath.Segment(name, members.containsKey(name) ? [members[name]] as Set : [] as Set)
        }, types)
    }

    static Input input(final String parameter, final TypeUse type, final boolean ambient = false) {
        new Input(parameter, parameter, type, ambient, Optional.empty())
    }

    static MethodInputs inputs(final Input... inputs) {
        new MethodInputs(inputs.toList())
    }

    static GoalKey key(final Map values = [:]) {
        GoalKey.builder()
                .source(Optional.ofNullable(values.source as TypeUse))
                .path(values.path ?: [])
                .target((values.target ?: type('Target')) as TypeUse)
                .binding((values.binding ?: Binding.NONE) as Binding)
                .inputs((values.inputs ?: inputs()) as MethodInputs)
                .chain((values.chain ?: GoalKey.Chain.NO_STEP) as GoalKey.Chain)
                .caller(Optional.ofNullable(values.caller))
                .ceiling((values.ceiling ?: 1) as int)
                .defaulted((values.defaulted ?: false) as boolean)
                .build()
    }

    static GoalNode node(final Map values = [:]) {
        new GoalNode((values.number ?: 0) as int, key(values))
    }

    static Rule rule(final String label, final int weight = 1, final Premise... premises) {
        Rule.of(Rule.Kind.CONVERT, label, weight, CODE, premises)
    }

    static Rule rule(final String label) {
        rule(label, 1)
    }

    static MethodCandidate call(final def method, final Receiver receiver = ThisReceiver.INSTANCE) {
        new MethodCandidate(
                FakeElements.resolved(method), receiver, [], TypeUse.nonNull(method.returnType), Optional.empty())
    }

    /** Adds a rule to {@code goal}; each entry of {@code needed} is the goal of one premise, or {@code null}. */
    static RuleNode land(
            final GoalNode goal,
            final Rule rule,
            final List<GoalNode> needed = [],
            final Class<? extends Extension> strategy = FirstStrategy) {
        def operands = []
        rule.premises.eachWithIndex { premise, index ->
            operands << new Operand(premise, Optional.ofNullable(needed[index]))
        }
        def landed = new RuleNode(goal, strategy, rule, operands)
        goal.rules.add(landed)
        landed.needs().forEach { it.users.add(landed) }
        landed
    }

    static MethodPlan plan(final def method, final GoalNode root, final Map values = [:]) {
        new MethodPlan(
                FakeElements.resolved(method),
                (values.binding ?: Binding.NONE) as Binding,
                (values.inputs ?: inputs()) as MethodInputs,
                root)
    }
}
