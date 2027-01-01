package io.github.joke.percolate.processor.internal.stages.generate;

import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.NameAllocator;
import io.github.joke.percolate.lib.javapoet.TypeName;
import io.github.joke.percolate.processor.HelperStyle;
import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.internal.graph.Expr;
import io.github.joke.percolate.spi.code.MemberRequest;
import jakarta.inject.Inject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import javax.lang.model.util.Elements;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static io.github.joke.percolate.spi.Subjects.none;
import static java.lang.Character.toLowerCase;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;
import static javax.lang.model.util.ElementFilter.methodsIn;

// Builds a MemberPlan — the class-wide MemberRequest walk, the dedup-key conflict report, and member naming.
// The conflict rule (requests sharing a dedup key must agree on (fieldType, initializer), first-seen wins the field)
// is a decision, so it is here and not in MemberPlan.
// LinkedHashMap for deterministic class-scope field-emission order —
// both single-threaded, no concurrent access.
@RequiredArgsConstructor(onConstructor_ = @Inject)
final class MemberPlanFactory {

    private static final int ONE_DEFINITION = 1;

    private final HelperStyle helperStyle;
    private final Elements elements;

    // Builds the member plan for every MemberRequest of the rules of the method bodies. Requests sharing a dedup key
    // must agree on (fieldType, initializer); a disagreement is reported at the mapper type and the first-seen request
    // wins the field.
    @VisibleForTesting
    MemberPlan forMapper(final List<Expr> results, final MapperContext ctx) {
        final var byDedupKey = new LinkedHashMap<String, List<Attribution>>();
        results.stream().flatMap(Expr::steps).map(Expr.Step::getRule).forEach(rule -> rule.getMemberRequests()
                .forEach(request -> byDedupKey
                        .computeIfAbsent(request.getDedupKey(), key -> new ArrayList<>())
                        .add(new Attribution(rule.getLabel(), request))));
        byDedupKey.forEach((key, attributions) -> reportConflict(ctx, key, attributions));

        final var names = new NameAllocator();
        ctx.getUsedTypes().forEach(used -> names.newName(used.getFieldName()));
        // A helper must not overload or override a method that the mapper has.
        methodNames(ctx).forEach(names::newName);
        final var namesByDedupKey = new LinkedHashMap<String, String>();
        final var requestByDedupKey = new LinkedHashMap<String, MemberRequest>();
        byDedupKey.forEach(
                (key, attributions) -> allocateMember(key, attributions, names, namesByDedupKey, requestByDedupKey));
        return new MemberPlan(namesByDedupKey, requestByDedupKey, helperStyle, names);
    }

    @VisibleForTesting
    Stream<String> methodNames(final MapperContext ctx) {
        return methodsIn(elements.getAllMembers(ctx.getMapperType())).stream()
                .map(method -> method.getSimpleName().toString())
                .distinct();
    }

    // The first attribution wins the key (conflicts were already reported), and allocates the field's name.
    @VisibleForTesting
    void allocateMember(
            final String key,
            final List<Attribution> attributions,
            final NameAllocator names,
            final Map<String, String> namesByDedupKey,
            final Map<String, MemberRequest> requestByDedupKey) {
        final var winner = attributions.get(0).getRequest();
        requestByDedupKey.put(key, winner);
        namesByDedupKey.put(key, names.newName(memberBase(winner)));
    }

    // Reports a mapper-type-positioned error when attributions disagree on the member's content. Two requests of
    // different kinds under one key disagree by construction, since no Field ever equals a Method.
    @VisibleForTesting
    void reportConflict(final MapperContext ctx, final String key, final List<Attribution> attributions) {
        final var distinctRequests =
                attributions.stream().map(Attribution::getRequest).distinct().collect(toUnmodifiableList());
        if (distinctRequests.size() <= ONE_DEFINITION) {
            return;
        }
        final var definitions =
                distinctRequests.stream().map(this::definitionOf).collect(joining("; "));
        final var ruleLabels =
                attributions.stream().map(Attribution::getRuleLabel).distinct().collect(joining(", "));
        ctx.report(error(
                        none(),
                        "conflicting member definitions for '" + key + "': " + definitions + " (requested by "
                                + ruleLabels + ")")
                .asPermanent());
    }

    // The human-readable definition of one request, for the conflict message.
    @VisibleForTesting
    String definitionOf(final MemberRequest request) {
        if (request instanceof MemberRequest.Field) {
            final var field = (MemberRequest.Field) request;
            return field.getFieldType() + " = " + field.getInitializer();
        }
        final var method = (MemberRequest.Method) request;
        return method.getReturnType() + " " + method.getNameHint() + "("
                + method.getParameters().size() + " params)";
    }

    // The base name a request is allocated from: a method's own hint, or a field's lower-camel type name.
    @VisibleForTesting
    String memberBase(final MemberRequest request) {
        if (request instanceof MemberRequest.Method) {
            return ((MemberRequest.Method) request).getNameHint();
        }
        return fieldBase(((MemberRequest.Field) request).getFieldType());
    }

    // A lower-camel base name derived from a class field type's simple name, or "member" when unknown.
    @VisibleForTesting
    String fieldBase(final TypeName fieldType) {
        if (!(fieldType instanceof ClassName)) {
            return "member";
        }
        final var simple = ((ClassName) fieldType).simpleName();
        return toLowerCase(simple.charAt(0)) + simple.substring(1);
    }

    // Pairs a MemberRequest with the label of the rule that requested it.
    @lombok.Value
    private static class Attribution {
        String ruleLabel;
        MemberRequest request;
    }
}
