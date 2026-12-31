package io.github.joke.percolate.spi.builtins.subtype;

import com.google.auto.service.AutoService;
import io.github.joke.percolate.spi.Answer;
import io.github.joke.percolate.spi.CompilerOption;
import io.github.joke.percolate.spi.DirectiveInput;
import io.github.joke.percolate.spi.Extension;
import io.github.joke.percolate.spi.Goal;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Refusal;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.RuleStrategy;
import io.github.joke.percolate.spi.TypeUse;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import lombok.NoArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import static io.github.joke.percolate.spi.Codegen.statements;
import static io.github.joke.percolate.spi.Premise.otherwise;
import static io.github.joke.percolate.spi.Rule.Kind.BRANCH;
import static io.github.joke.percolate.spi.TypeUse.nonNull;
import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.builtins.Labels.ARROW;
import static io.github.joke.percolate.spi.builtins.Labels.simple;
import static io.github.joke.percolate.spi.builtins.SwitchStyles.option;
import static io.github.joke.percolate.spi.builtins.subtype.MapSubtypeDirectiveReader.SOURCE;
import static io.github.joke.percolate.spi.builtins.subtype.MapSubtypeDirectiveReader.SUBTYPE_KEY;
import static io.github.joke.percolate.spi.builtins.subtype.MapSubtypeDirectiveReader.TARGET;
import static java.lang.String.join;
import static java.util.stream.Collectors.toList;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Collectors.toUnmodifiableSet;
import static javax.lang.model.element.ElementKind.INTERFACE;
import static javax.lang.model.element.Modifier.ABSTRACT;

// Selects the mapping by the subtype of the source, for a goal with @MapSubtype branches. Each branch is a goal of its
// own, from the subtype to the declared type, so this strategy decides nothing about how a value is mapped. It checks
// the branches, orders them (a subtype before its supertype, else as declared), and states whether a value without a
// branch can arrive. If it can, the author has to declare what happens with it. The code is a switch over the types, or
// instanceof tests, as the source level and percolate.switch.style say.
//
// A source that can be absent gets no answer: the rules for absence come first, and ask again for the present value.
@AutoService(Extension.class)
@NoArgsConstructor
public final class SubtypeDispatch implements RuleStrategy {

    private final SubtypeRendering rendering = new SubtypeRendering();

    @Override
    public Stream<Answer> rules(final Goal goal, final ResolveCtx ctx) {
        final var branches = goal.branches().stream()
                .filter(input -> SUBTYPE_KEY.equals(input.getKey()))
                .collect(toUnmodifiableList());
        if (branches.isEmpty()) {
            return Stream.empty();
        }
        return goal.source().filter(source -> !source.canBeAbsent(ctx)).stream()
                .flatMap(source -> answers(source, goal.target(), branches, ctx));
    }

    @Override
    public Stream<CompilerOption> options() {
        return Stream.of(option());
    }

    // The rule, or what is wrong with the declarations.
    @VisibleForTesting
    Stream<Answer> answers(
            final TypeUse source, final TypeUse target, final List<DirectiveInput> branches, final ResolveCtx ctx) {
        if (ctx.containerOf(source).isPresent()) {
            return Stream.of(container(source, branches.get(0)));
        }
        final var found = new ArrayList<Declared>();
        final var refusals = new ArrayList<Answer>();
        final var seen = new HashSet<String>();
        branches.forEach(branch -> check(branch, source, target, seen, ctx, found, refusals));
        return refusals.isEmpty() ? Stream.of(rule(source, target, ordered(found, ctx), ctx)) : refusals.stream();
    }

    @VisibleForTesting
    Answer container(final TypeUse source, final DirectiveInput first) {
        return Refusal.of(first.getSubject(), "@MapSubtype needs one value, and " + source.text() + " is a container")
                .correcting("Declare the branches on a method for one element, and percolate uses it for each element");
    }

    // Adds the branch to found, or each reason why it is wrong to refusals.
    @VisibleForTesting
    void check(
            final DirectiveInput branch,
            final TypeUse source,
            final TypeUse target,
            final Set<String> seen,
            final ResolveCtx ctx,
            final List<Declared> found,
            final List<Answer> refusals) {
        final var sourceName = branch.member(SOURCE).orElseThrow();
        final var targetName = branch.member(TARGET).orElseThrow();
        final var subtype = ctx.typeElementNamed(sourceName);
        final var narrowed = ctx.typeElementNamed(targetName);
        final var problems = Stream.of(unusable(sourceName, subtype, ctx), unusable(targetName, narrowed, ctx))
                .flatMap(Optional::stream)
                .collect(toList());
        final var from = Optional.ofNullable(subtype).map(TypeElement::asType);
        final var to = Optional.ofNullable(narrowed).map(TypeElement::asType);
        if (problems.isEmpty()) {
            from.ifPresent(below ->
                    to.ifPresent(result -> accept(branch, below, result, source, target, ctx, problems, found)));
        }
        if (!seen.add(sourceName)) {
            problems.add("@MapSubtype declares the source " + sourceName + " two times. Remove one of them");
        }
        problems.forEach(problem -> refusals.add(Refusal.of(branch.getSubject(), problem)));
    }

    // Both classes can be used. The branch is found if they also fit the types of the method.
    @VisibleForTesting
    void accept(
            final DirectiveInput branch,
            final TypeMirror subtype,
            final TypeMirror narrowed,
            final TypeUse source,
            final TypeUse target,
            final ResolveCtx ctx,
            final List<String> problems,
            final List<Declared> found) {
        problems.addAll(wrong(subtype, narrowed, source, target, ctx));
        declare(problems, new Declared(branch, subtype, declared(narrowed, target, ctx)), found);
    }

    // Why the two classes do not fit the types of the method.
    @VisibleForTesting
    List<String> wrong(
            final TypeMirror subtype,
            final TypeMirror narrowed,
            final TypeUse source,
            final TypeUse target,
            final ResolveCtx ctx) {
        return Stream.of(wrongSource(subtype, source, ctx), wrongTarget(narrowed, target, ctx))
                .flatMap(Optional::stream)
                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    void declare(final List<String> problems, final Declared branch, final List<Declared> found) {
        if (problems.isEmpty()) {
            found.add(branch);
        }
    }

    // Why the type of this name cannot be a part of a branch.
    @VisibleForTesting
    Optional<String> unusable(final String name, final @Nullable TypeElement element, final ResolveCtx ctx) {
        if (element == null) {
            return Optional.of("@MapSubtype names " + name + ", which is no class or interface");
        }
        if (!element.getTypeParameters().isEmpty()) {
            return Optional.of("@MapSubtype names " + name + ", and a generic class cannot be a branch");
        }
        return ctx.isNameable(element.asType())
                ? Optional.empty()
                : Optional.of("@MapSubtype names " + name + ", which the generated class cannot use");
    }

    @VisibleForTesting
    Optional<String> wrongSource(final TypeMirror subtype, final TypeUse source, final ResolveCtx ctx) {
        final var name = ctx.simpleName(subtype);
        if (ctx.isSameType(subtype, source.getType())) {
            return Optional.of("@MapSubtype has the source " + name + ", which is the source itself. For each value"
                    + " without a branch, declare @Map for the return value or for the parts of the target");
        }
        return ctx.isAssignableType(subtype, source.getType())
                ? Optional.empty()
                : Optional.of("@MapSubtype has the source " + name + ", which is no subtype of " + source.text());
    }

    @VisibleForTesting
    Optional<String> wrongTarget(final TypeMirror narrowed, final TypeUse target, final ResolveCtx ctx) {
        return ctx.isAssignableType(narrowed, target.getType())
                ? Optional.empty()
                : Optional.of("@MapSubtype has the target " + ctx.simpleName(narrowed) + ", which is neither "
                        + target.text() + " nor a subtype of it");
    }

    // The target of the method keeps its type arguments.
    @VisibleForTesting
    TypeUse declared(final TypeMirror narrowed, final TypeUse target, final ResolveCtx ctx) {
        return ctx.isSameType(narrowed, target.getType()) ? target : nonNull(narrowed);
    }

    // Each branch goes before the first one whose source is a supertype of its own, else to the end.
    @VisibleForTesting
    List<Declared> ordered(final List<Declared> declared, final ResolveCtx ctx) {
        final var ordered = new ArrayList<Declared>();
        declared.forEach(branch -> ordered.add(position(branch, ordered, ctx), branch));
        return ordered;
    }

    @VisibleForTesting
    int position(final Declared branch, final List<Declared> ordered, final ResolveCtx ctx) {
        var position = 0;
        while (position < ordered.size()
                && !ctx.isAssignableType(
                        branch.getSource(), ordered.get(position).getSource())) {
            position++;
        }
        return position;
    }

    @VisibleForTesting
    Rule rule(final TypeUse source, final TypeUse target, final List<Declared> branches, final ResolveCtx ctx) {
        final var premises = new ArrayList<Premise>();
        premises.add(Premise.source(source));
        final var named = new LinkedHashMap<String, TypeMirror>();
        for (final var branch : branches) {
            final var name = "branch" + (named.size() + 1);
            named.put(name, branch.getSource());
            premises.add(Premise.branch(name, nonNull(branch.getSource()), branch.getTarget()));
        }
        final var sources = branches.stream().map(Declared::getSource).collect(toUnmodifiableList());
        final var missing = missing(source.getType(), sources, ctx);
        if (!missing.isEmpty()) {
            premises.add(otherwise(target, reason(source, missing, ctx)));
        }
        final var hasOtherwise = !missing.isEmpty();
        return Rule.of(
                        BRANCH,
                        "subtype" + ARROW + simple(target.getType()),
                        STEP,
                        statements(code -> rendering.render(code, named, hasOtherwise, ctx)),
                        premises)
                .withConsumed(branches.stream().map(Declared::getInput).collect(toUnmodifiableSet()));
    }

    @VisibleForTesting
    List<TypeMirror> missing(final TypeMirror type, final List<TypeMirror> sources, final ResolveCtx ctx) {
        if (sources.stream().anyMatch(source -> ctx.isAssignableType(ctx.erasure(type), ctx.erasure(source)))) {
            return List.of();
        }
        final var permitted = ctx.permittedSubtypes(type);
        return permitted.isEmpty() || !isAbstract(type, ctx)
                ? List.of(type)
                : permitted.stream()
                        .flatMap(subtype -> missing(subtype, sources, ctx).stream())
                        .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    boolean isAbstract(final TypeMirror type, final ResolveCtx ctx) {
        return ctx.asTypeElement(type)
                .filter(element ->
                        element.getKind() == INTERFACE || element.getModifiers().contains(ABSTRACT))
                .isPresent();
    }

    // Why the author has to declare what happens with a value without a branch.
    @VisibleForTesting
    String reason(final TypeUse source, final List<TypeMirror> missing, final ResolveCtx ctx) {
        final var declare = "declare what happens with such a value, for example with @Map(source = \"...\", using ="
                + " \"...\") that names a method for it";
        final var type = ctx.simpleName(source.getType());
        if (missing.stream().anyMatch(found -> ctx.isSameType(found, source.getType()))) {
            return "a value of " + source.text() + " can arrive that no @MapSubtype covers: " + type
                    + " itself, or a subtype of it without a branch. Add a @MapSubtype for each subtype of a sealed"
                    + " type, or " + declare;
        }
        final var names = missing.stream().map(ctx::simpleName).collect(toUnmodifiableList());
        return "no @MapSubtype covers " + join(", ", names) + " of the sealed type " + type
                + ". Add a @MapSubtype for each, or " + declare;
    }

    // One branch with the types that its names stand for.
    @Value
    static class Declared {
        DirectiveInput input;
        TypeMirror source;
        TypeUse target;
    }
}
