package io.github.joke.percolate.processor;

import com.google.auto.common.BasicAnnotationProcessor.Step;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSetMultimap;
import io.github.joke.percolate.Mapper;
import io.github.joke.percolate.processor.internal.stages.dump.GraphDumpWriter;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static com.google.auto.common.SuperficialValidation.validateElement;
import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.toUnmodifiableList;

// The single Step for @Mapper types and the sole round-aware component (stages stay round-agnostic). For each
// mapper it runs the Pipeline and classifies the outcome:
//
//   contract error (the mapper is scarred — bad @Map, duplicate target, unknown source): consume; never
//           defer, since a typo is wrong in every round
//   realised (empty recorded outcome): consume — GenerateStage already emitted
//   unsatisfied realisation (a pure no-producer outcome): defer
//
// The step defers a mapper itself and resolves it again by name in a later round, so BasicAnnotationProcessor never
// reports its own second error for a mapper that has no solution. Such a round occurs while an AST-modifying upstream
// processor (e.g. Lombok in the same compilation unit) is still working; by then the injected members are visible and
// the mapper realises and is consumed. A mapper that is still deferred when processing ends is genuinely
// un-realisable: PercolateProcessor.postRound runs it one last time and emits what it records (the Step itself is not
// invoked at processingOver). So each error has the position of the declaration in the round that reports it.
//
// The only cross-round state is .deferred, which holds fully-qualified names only — never elements, annotations or
// types, which go stale across rounds.
@Singleton
@RequiredArgsConstructor(onConstructor_ = @Inject)
final class MapperStep implements Step {

    private static final String MAPPER_FQN = Mapper.class.getCanonicalName();

    private final Pipeline pipeline;
    private final DiagnosticEmitter diagnosticEmitter;
    private final Elements elements;
    private final HiddenAnnotationCheck hiddenAnnotationCheck;
    private final GraphDumpWriter graphDumpWriter;

    // The mappers that have no solution yet, by qualified name.
    private final Set<String> deferred = new LinkedHashSet<>();

    // The mappers that were deferred in the present round. The next try is in a later one.
    private final Set<String> deferredNow = new HashSet<>();

    // The classes that each mapper read and that the end of the round still has to check, by qualified name.
    @SuppressWarnings("PMD.UseConcurrentHashMap") // single-threaded: processing rounds run sequentially
    private final Map<String, Set<String>> unchecked = new LinkedHashMap<>();

    // The types that were a root type of a round, and thus come from source.
    private final Set<String> sourceTypes = new HashSet<>();

    @Override
    public Set<String> annotations() {
        return ImmutableSet.of(MAPPER_FQN);
    }

    // Gives nothing back to BasicAnnotationProcessor: this step keeps what it defers.
    @Override
    public Set<? extends Element> process(final ImmutableSetMultimap<String, Element> elementsByAnnotation) {
        elementsByAnnotation.get(MAPPER_FQN).stream()
                .filter(TypeElement.class::isInstance)
                .map(TypeElement.class::cast)
                .forEach(this::processMapper);
        return ImmutableSet.of();
    }

    // Runs the pipeline for one mapper. It is deferred to a later round if it recorded at least one error and every
    // recorded error is transient (design D14). Consuming it (whether realised, scarred, or warning-only) flushes every
    // collected diagnostic immediately.
    @VisibleForTesting
    void processMapper(final TypeElement mapperType) {
        final var ctx = run(mapperType);
        final var fqn = mapperType.getQualifiedName().toString();
        final var errors = ctx.getDiagnostics().stream()
                .filter(diagnostic -> diagnostic.getSeverity() == Diagnostic.Severity.ERROR)
                .collect(toUnmodifiableList());

        if (!errors.isEmpty() && errors.stream().noneMatch(Diagnostic::isPermanent)) {
            deferred.add(fqn);
            deferredNow.add(fqn);
            return;
        }
        deferred.remove(fqn);
        emit(mapperType, ctx);
    }

    @VisibleForTesting
    MapperContext run(final TypeElement mapperType) {
        final var ctx = pipeline.process(mapperType);
        unchecked.put(mapperType.getQualifiedName().toString(), ctx.getReadClasses());
        return ctx;
    }

    @VisibleForTesting
    void emit(final TypeElement mapperType, final MapperContext ctx) {
        graphDumpWriter.write(mapperType, ctx.getDebugFiles()).forEach(ctx::report);
        diagnosticEmitter.flush(mapperType, ctx.getDiagnostics());
    }

    // Tries each mapper again that an earlier round deferred, once its types are complete.
    @VisibleForTesting
    void retryDeferred() {
        deferred.stream().filter(fqn -> !deferredNow.contains(fqn)).collect(toUnmodifiableList()).stream()
                .map(elements::getTypeElement)
                .filter(type -> type != null && isComplete(type))
                .forEach(this::processMapper);
        deferredNow.clear();
    }

    @VisibleForTesting
    boolean isComplete(final TypeElement type) {
        return validateElement(type);
    }

    // Ends the round: tries the deferred mappers again, and checks, for each mapper that is not deferred, the classes
    // that it read. The types that come from source are known only when a round ends (design D6 of change
    // align-nullness-with-jspecify).
    @VisibleForTesting
    void endRound(final Set<TypeElement> rootTypes) {
        rootTypes.forEach(type -> sourceTypes.add(type.getQualifiedName().toString()));
        retryDeferred();
        final var finished = unchecked.keySet().stream()
                .filter(fqn -> !deferred.contains(fqn))
                .collect(toUnmodifiableList());
        finished.forEach(this::checkReadClasses);
    }

    // Emits one error for each class of the mapper fqn whose annotations the compiler hides.
    @VisibleForTesting
    void checkReadClasses(final String fqn) {
        final var errors = hiddenAnnotationCheck.errors(requireNonNull(unchecked.remove(fqn)), sourceTypes);
        final var location = errors.isEmpty() ? null : elements.getTypeElement(fqn);
        if (location != null) {
            diagnosticEmitter.flush(location, errors);
        }
    }

    // Runs each mapper that is still deferred when processing ends a last time and emits its diagnostics. A mapper
    // whose name no longer resolves is dropped. Invoked from PercolateProcessor.postRound on the final round, because
    // BasicAnnotationProcessor does not invoke a Step at processingOver.
    @VisibleForTesting
    void flushDeferredDiagnostics() {
        deferred.stream().map(elements::getTypeElement).filter(Objects::nonNull).forEach(type -> emit(type, run(type)));
        deferred.clear();
    }
}
