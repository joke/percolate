package io.github.joke.percolate.processor;

import com.google.auto.common.BasicAnnotationProcessor.Step;
import com.google.common.collect.ImmutableSet;
import com.google.common.collect.ImmutableSetMultimap;
import io.github.joke.percolate.Mapper;
import io.github.joke.percolate.processor.internal.stages.dump.GraphDumpWriter;
import io.github.joke.percolate.processor.lombok.LombokRounds;
import jakarta.inject.Inject;
import jakarta.inject.Singleton;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.lang.model.element.Element;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;
import org.jspecify.annotations.Nullable;

import static com.google.auto.common.SuperficialValidation.validateElement;
import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.toUnmodifiableList;

// The single Step for @Mapper types and the sole round-aware component (stages stay round-agnostic). The step only
// records the name of each mapper. At the end of a round it runs the Pipeline for each pending mapper, once
// LombokRounds says that the classes are complete, and classifies the outcome:
//
//   contract error (the mapper is scarred — bad @Map, duplicate target, unknown source): consume; never
//           defer, since a typo is wrong in every round
//   realised (empty recorded outcome): consume — GenerateStage already emitted
//   unsatisfied realisation (a pure no-producer outcome): stay pending
//
// The step keeps a mapper pending itself and resolves it again by name in a later round, so BasicAnnotationProcessor
// never reports its own second error for a mapper that has no solution. A mapper that is still pending when processing
// ends is run one last time by PercolateProcessor.postRound, which emits what it records (the Step itself is not
// invoked at processingOver). So each error has the position of the declaration in the round that reports it.
//
// The only cross-round state is .pending, which holds the names of modules and types only. Elements, annotations and
// types go stale across rounds, so it holds none of them.
@Singleton
@RequiredArgsConstructor(onConstructor_ = @Inject)
final class MapperStep implements Step {

    private static final String MAPPER_FQN = Mapper.class.getCanonicalName();

    private final Pipeline pipeline;
    private final DiagnosticEmitter diagnosticEmitter;
    private final Elements elements;
    private final HiddenAnnotationCheck hiddenAnnotationCheck;
    private final GraphDumpWriter graphDumpWriter;

    // The types that were a root type of a round, and thus come from source.
    private final SourceTypes sourceTypes;

    private final LombokRounds lombokRounds;

    // The mappers that are not consumed yet.
    private final Set<MapperName> pending = new LinkedHashSet<>();

    // The classes that each mapper read and that the end of the round still has to check.
    @SuppressWarnings("PMD.UseConcurrentHashMap") // single-threaded: processing rounds run sequentially
    private final Map<MapperName, Set<String>> unchecked = new LinkedHashMap<>();

    @Override
    public Set<String> annotations() {
        return ImmutableSet.of(MAPPER_FQN);
    }

    // Only records the names: the pipeline runs at the end of a round. Gives nothing back to BasicAnnotationProcessor,
    // because this step keeps what is pending.
    @Override
    public Set<? extends Element> process(final ImmutableSetMultimap<String, Element> elementsByAnnotation) {
        elementsByAnnotation.get(MAPPER_FQN).stream()
                .filter(TypeElement.class::isInstance)
                .map(TypeElement.class::cast)
                .forEach(type -> pending.add(nameOf(type)));
        return ImmutableSet.of();
    }

    @VisibleForTesting
    MapperName nameOf(final TypeElement type) {
        final var module = elements.getModuleOf(type);
        return new MapperName(
                module == null ? "" : module.getQualifiedName().toString(),
                type.getQualifiedName().toString());
    }

    // The type of a mapper in the current round. A lookup by the name of the type alone gives nothing if two modules
    // have this name.
    @VisibleForTesting
    @Nullable
    TypeElement resolve(final MapperName name) {
        if (name.getModule().isEmpty()) {
            return elements.getTypeElement(name.getType());
        }
        return elements.getTypeElement(requireNonNull(elements.getModuleElement(name.getModule())), name.getType());
    }

    // Runs the pipeline for one mapper. It stays pending for a later round if it recorded at least one error and every
    // recorded error is transient (design D14). Consuming it (whether realised, scarred, or warning-only) flushes every
    // collected diagnostic immediately.
    @VisibleForTesting
    void processMapper(final MapperName name, final TypeElement mapperType) {
        final var ctx = run(name, mapperType);
        final var errors = ctx.getDiagnostics().stream()
                .filter(diagnostic -> diagnostic.getSeverity() == Diagnostic.Severity.ERROR)
                .collect(toUnmodifiableList());

        if (!errors.isEmpty() && errors.stream().noneMatch(Diagnostic::isPermanent)) {
            return;
        }
        pending.remove(name);
        emit(mapperType, ctx);
    }

    @VisibleForTesting
    MapperContext run(final MapperName name, final TypeElement mapperType) {
        final var ctx = pipeline.process(mapperType);
        unchecked.put(name, ctx.getReadClasses());
        return ctx;
    }

    @VisibleForTesting
    void emit(final TypeElement mapperType, final MapperContext ctx) {
        graphDumpWriter.write(mapperType, ctx.getDebugFiles()).forEach(ctx::report);
        diagnosticEmitter.flush(mapperType, ctx.getDiagnostics());
    }

    // Runs each pending mapper whose types are complete.
    @VisibleForTesting
    void runPending() {
        List.copyOf(pending).forEach(this::runIfComplete);
    }

    @VisibleForTesting
    void runIfComplete(final MapperName name) {
        final var type = resolve(name);
        if (type != null && isComplete(type)) {
            processMapper(name, type);
        }
    }

    @VisibleForTesting
    boolean isComplete(final TypeElement type) {
        return validateElement(type);
    }

    // Ends the round: runs the pending mappers if the classes are complete, and checks, for each mapper that is not
    // pending, the classes that it read. The types that come from source are known only when a round ends (design D6 of
    // change align-nullness-with-jspecify).
    @VisibleForTesting
    void endRound(final Set<TypeElement> rootTypes) {
        sourceTypes.add(rootTypes);
        if (lombokRounds.isDone(rootTypes)) {
            runPending();
        }
        final var finished = unchecked.keySet().stream()
                .filter(name -> !pending.contains(name))
                .collect(toUnmodifiableList());
        finished.forEach(this::checkReadClasses);
    }

    // Emits one error for each class of the mapper whose annotations the compiler hides.
    @VisibleForTesting
    void checkReadClasses(final MapperName name) {
        final var errors = hiddenAnnotationCheck.errors(requireNonNull(unchecked.remove(name)), sourceTypes.names());
        final var location = errors.isEmpty() ? null : resolve(name);
        if (location != null) {
            diagnosticEmitter.flush(location, errors);
        }
    }

    // Runs each mapper that is still pending when processing ends a last time and emits its diagnostics. A mapper
    // whose name no longer resolves is dropped. Invoked from PercolateProcessor.postRound on the final round, because
    // BasicAnnotationProcessor does not invoke a Step at processingOver.
    @VisibleForTesting
    void flushDeferredDiagnostics() {
        pending.forEach(this::runLast);
        pending.clear();
    }

    @VisibleForTesting
    void runLast(final MapperName name) {
        final var type = resolve(name);
        if (type != null) {
            emit(type, run(name, type));
        }
    }
}
