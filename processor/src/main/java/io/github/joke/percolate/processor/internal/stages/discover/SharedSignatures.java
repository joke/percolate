package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.Diagnostic;
import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.model.Bind;
import io.github.joke.percolate.processor.model.Fill;
import io.github.joke.percolate.processor.model.IgnoredPath;
import io.github.joke.percolate.processor.model.NamedMethod;
import io.github.joke.percolate.processor.model.ReverseDeclaration;
import io.github.joke.percolate.processor.model.ScopeInputOverride;
import io.github.joke.percolate.processor.nullability.NullabilityResolver;
import io.github.joke.percolate.processor.nullability.NullnessRelation;
import io.github.joke.percolate.spi.directive.DirectiveInput;
import io.github.joke.percolate.spi.directive.Reversal;
import io.github.joke.percolate.spi.directive.UnmappedLevel;
import io.github.joke.percolate.spi.directive.UnmappedSide;
import io.github.joke.percolate.spi.method.ResolvedMethod;
import io.github.joke.percolate.spi.type.TypeUse;
import jakarta.inject.Inject;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Stream;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.type.Modifiability.MODIFIABLE;
import static java.lang.String.join;
import static java.util.Comparator.comparing;
import static java.util.function.Function.identity;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;
import static java.util.stream.Stream.concat;

// A type can inherit one method from two supertypes. Both declarations are then one method of the type, and one of
// them must satisfy both: its result fits each declared result, it takes each value that a declaration takes, and it
// throws nothing that a declaration does not let it throw.
// Discovery asks here both for the abstract methods and for the callable ones, so that both keep the same
// declaration.
@RequiredArgsConstructor(onConstructor_ = @Inject)
final class SharedSignatures {

    private final Types types;
    private final NullabilityResolver nullness;
    private final NullnessRelation relation;
    private final Elements elements;
    private final GuardedReaders readers;

    // The methods that are one method, together, in the order of their first declaration.
    @VisibleForTesting
    List<List<ResolvedMethod>> groups(final List<ResolvedMethod> methods) {
        final var groups = new ArrayList<List<ResolvedMethod>>();
        methods.forEach(method -> groups.stream()
                .filter(group -> isSame(group.get(0), method))
                .findFirst()
                .ifPresentOrElse(group -> group.add(method), () -> groups.add(new ArrayList<>(List.of(method)))));
        return groups;
    }

    // Whether two methods of one receiver are one method: the same name and the same parameter types.
    @VisibleForTesting
    boolean isSame(final ResolvedMethod first, final ResolvedMethod second) {
        final var firstParameters = first.getParameterTypes();
        final var secondParameters = second.getParameterTypes();
        return first.getMethod()
                        .getSimpleName()
                        .toString()
                        .equals(second.getMethod().getSimpleName().toString())
                && firstParameters.size() == secondParameters.size()
                && range(0, firstParameters.size())
                        .allMatch(i -> types.isSameType(firstParameters.get(i), secondParameters.get(i)));
    }

    // The declaration that satisfies all of them. The name of the declaring type decides between equal ones, so the
    // order of the declarations has no meaning.
    @VisibleForTesting
    Optional<ResolvedMethod> satisfyingAll(final List<ResolvedMethod> declarations) {
        return declarations.stream()
                .sorted(comparing(method -> String.valueOf(method.getMethod().getEnclosingElement())))
                .filter(candidate -> declarations.stream().allMatch(other -> satisfies(candidate, other)))
                .findFirst();
    }

    @VisibleForTesting
    boolean satisfies(final ResolvedMethod candidate, final ResolvedMethod other) {
        return candidate.equals(other)
                || (hasFittingResult(candidate, other)
                        && takesAllOf(candidate, other)
                        && throwsNoMoreThan(candidate, other));
    }

    // The implementation of both can throw only what both declare, apart from unchecked exceptions.
    @VisibleForTesting
    boolean throwsNoMoreThan(final ResolvedMethod candidate, final ResolvedMethod other) {
        return candidate.getThrownTypes().stream()
                .allMatch(thrown -> isUnchecked(thrown)
                        || other.getThrownTypes().stream().anyMatch(declared -> types.isSubtype(thrown, declared)));
    }

    @VisibleForTesting
    boolean isUnchecked(final TypeMirror thrown) {
        return Stream.of("java.lang.RuntimeException", "java.lang.Error")
                .anyMatch(name ->
                        types.isSubtype(thrown, elements.getTypeElement(name).asType()));
    }

    // Percolate takes what one declaration declares, so a difference between them would be lost.
    @VisibleForTesting
    boolean haveEqualDirectives(final MapperContext ctx, final List<ResolvedMethod> declarations) {
        return declarations.stream()
                        .map(method -> directives(ctx, method))
                        .distinct()
                        .count()
                == 1;
    }

    // What the readers find at a declaration, without the positions. The names of the parameters count only if the
    // readers find something.
    @VisibleForTesting
    String directives(final MapperContext ctx, final ResolvedMethod method) {
        final var sink = readers.read(ctx, method);
        final var parameters = method.getMethod().getParameters();
        final var callable = readers.callable(ctx, method);
        final var declared = Stream.of(
                        sink.getBinds().stream().map(this::bindText),
                        sink.getFills().stream().map(this::fillText),
                        sink.getIgnoredTargets().stream().map(this::ignoredTargetText),
                        sink.getIgnoredSources().stream().map(this::ignoredSourceText),
                        sink.getLevels().entrySet().stream().map(this::levelText),
                        sink.getMethods().entrySet().stream().map(this::methodText),
                        sink.getInputsByTarget().entrySet().stream().flatMap(this::texts),
                        branchTexts(sink.getBranches()),
                        sink.getReverses().stream().map(this::reverseText),
                        sink.getRejections().stream().map(this::rejectionText),
                        callable.getScopeInputs().stream().map(override -> parameterText(override, parameters)),
                        Stream.of("onlyByName").filter(text -> callable.isOnlyByName()))
                .flatMap(identity())
                .sorted()
                .collect(toUnmodifiableList());
        return declared.isEmpty()
                ? ""
                : declared + " "
                        + parameters.stream()
                                .map(parameter -> parameter.getSimpleName().toString())
                                .collect(toUnmodifiableList());
    }

    @VisibleForTesting
    String bindText(final Bind bind) {
        return "bind " + bind.getTargetPath() + " " + bind.getSourcePath();
    }

    @VisibleForTesting
    String fillText(final Fill fill) {
        return "bindAll " + fill.getTargetPath() + " " + fill.getSourcePath() + " " + fill.getOverPath();
    }

    @VisibleForTesting
    String reverseText(final ReverseDeclaration reverse) {
        return "reverse " + reverse.getMethod().orElse("");
    }

    @VisibleForTesting
    String methodText(final Map.Entry<String, NamedMethod> method) {
        return "using " + method.getKey() + " " + method.getValue().getName();
    }

    @VisibleForTesting
    String ignoredTargetText(final IgnoredPath ignored) {
        return "ignore target " + ignored.getPath();
    }

    @VisibleForTesting
    String ignoredSourceText(final IgnoredPath ignored) {
        return "ignore source " + ignored.getPath();
    }

    @VisibleForTesting
    String levelText(final Map.Entry<UnmappedSide, UnmappedLevel> level) {
        return "unmapped " + level.getKey() + " " + level.getValue();
    }

    // Only the declaration that percolate takes reports its rejections, so a different one would be lost.
    @VisibleForTesting
    String rejectionText(final Diagnostic rejection) {
        return "reject " + quoted(rejection.getMessage());
    }

    @VisibleForTesting
    Stream<String> texts(final Map.Entry<String, List<DirectiveInput>> inputs) {
        return inputs.getValue().stream().map(input -> "input " + inputs.getKey() + " " + inputText(input));
    }

    // The order of the branches decides between unrelated types, so each text has its position.
    @VisibleForTesting
    Stream<String> branchTexts(final List<DirectiveInput> branches) {
        return range(0, branches.size()).mapToObj(index -> "branch " + index + " " + inputText(branches.get(index)));
    }

    // Everything but the position, which is never equal for two declarations. The texts that a reader chooses are
    // quoted, so that no such text can look like a different input.
    @VisibleForTesting
    String inputText(final DirectiveInput input) {
        final var members = new TreeMap<>(input.getMembers())
                .entrySet().stream()
                        .map(member -> quoted(member.getKey()) + "=" + quoted(member.getValue()))
                        .collect(joining(", ", "{", "}"));
        return join(
                " ",
                quoted(input.getKey()),
                input.getValue().map(this::quoted).orElse("-"),
                members,
                quoted(input.getSlot()),
                input.getReversal().map(this::reversalText).orElse("-"));
    }

    // A later stage reads this statement at only one of the declarations, so it must be equal at all of them. "-" for
    // no statement differs from the parentheses of a dropped input.
    @VisibleForTesting
    String reversalText(final Reversal reversal) {
        return "(" + reversal.getRefusal().map(this::quoted).orElse("-")
                + " " + quoted(reversal.getSlot())
                + " " + reversal.getReplacement().map(this::inputText).orElse("-")
                + ")";
    }

    @VisibleForTesting
    String quoted(final String text) {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    @VisibleForTesting
    String parameterText(final ScopeInputOverride override, final List<? extends VariableElement> parameters) {
        return "parameter " + parameters.indexOf(override.getParameter()) + " " + override.getName() + " "
                + override.getVisibility();
    }

    // A mark states if a result can be changed, or that a value never changes. Percolate takes the marks of one
    // declaration, so a difference between them would be lost.
    @VisibleForTesting
    boolean haveEqualMarks(final List<ResolvedMethod> declarations) {
        return declarations.stream().map(this::marks).distinct().count() == 1;
    }

    // The marks of the result and of each parameter.
    @VisibleForTesting
    String marks(final ResolvedMethod method) {
        final var parameters = range(0, method.getParameterTypes().size())
                .boxed()
                .flatMap(i -> markTexts("parameter " + i, parameter(method, i)));
        return concat(markTexts("result", result(method)), parameters).collect(joining(", "));
    }

    // Each part of use that is not modifiable, with its position. Also a mark without an effect counts, because only
    // the strategies know which types get a wrapper.
    @VisibleForTesting
    Stream<String> markTexts(final String position, final TypeUse use) {
        final var own = Stream.of(use.getModifiability())
                .filter(modifiability -> modifiability != MODIFIABLE)
                .map(modifiability -> position + " " + modifiability);
        final var parts = range(0, use.getArguments().size())
                .boxed()
                .flatMap(i -> markTexts(position + "." + i, use.argument(i)));
        return concat(own, parts);
    }

    @VisibleForTesting
    boolean hasFittingResult(final ResolvedMethod candidate, final ResolvedMethod other) {
        // Not isAssignable: a raw result is assignable to a parameterised one only with a warning.
        return types.isSubtype(candidate.getReturnType(), other.getReturnType())
                && relation.fits(result(candidate), result(other));
    }

    @VisibleForTesting
    boolean takesAllOf(final ResolvedMethod candidate, final ResolvedMethod other) {
        return range(0, candidate.getParameterTypes().size())
                .allMatch(i -> relation.fits(parameter(other, i), parameter(candidate, i)));
    }

    @VisibleForTesting
    TypeUse result(final ResolvedMethod method) {
        return use(method.getReturnType(), method);
    }

    @VisibleForTesting
    TypeUse parameter(final ResolvedMethod method, final int index) {
        return nullness.resolve(
                method.getParameterTypes().get(index),
                method.getMethod().getParameters().get(index));
    }

    @VisibleForTesting
    TypeUse use(final TypeMirror type, final ResolvedMethod method) {
        return nullness.resolve(type, method.getMethod());
    }
}
