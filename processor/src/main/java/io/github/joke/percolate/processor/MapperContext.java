package io.github.joke.percolate.processor;

import io.github.joke.percolate.processor.internal.graph.GoalNode;
import io.github.joke.percolate.processor.internal.graph.MethodPlan;
import io.github.joke.percolate.processor.model.CallableDeclarations;
import io.github.joke.percolate.processor.model.FieldReceiver;
import io.github.joke.percolate.processor.model.MapperShape;
import io.github.joke.percolate.processor.model.MethodDirectives;
import io.github.joke.percolate.processor.model.MethodTree;
import io.github.joke.percolate.processor.model.UsedType;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.method.CallableMethods;
import io.github.joke.percolate.spi.method.Receiver;
import io.github.joke.percolate.spi.method.ResolvedMethod;
import jakarta.inject.Inject;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.function.Function;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.Setter;
import org.jspecify.annotations.Nullable;

import static io.github.joke.percolate.processor.Diagnostic.Severity.ERROR;
import static java.util.Collections.unmodifiableMap;
import static java.util.Collections.unmodifiableSet;
import static lombok.AccessLevel.NONE;

@RequiredArgsConstructor(onConstructor_ = @Inject)
@Getter
@Setter
public final class MapperContext {
    private final TypeElement mapperType;
    private @Nullable MapperShape shape;
    private @Nullable List<MethodDirectives> methodDirectives;

    // Each abstract method whose names are resolved without an error, or none before the names are resolved.
    private List<MethodTree> trees = List.of();

    // The methods whose declarations have an error. They are not searched.
    @Getter(NONE)
    private final Set<ExecutableElement> brokenMethods = new LinkedHashSet<>();

    private boolean mapperError;

    @Getter(NONE)
    private final ConcurrentMap<ExecutableElement, CallableDeclarations> declarations = new ConcurrentHashMap<>();

    // The plan of each abstract method, or none before the search.
    private List<MethodPlan> plans = List.of();

    // Each goal of the search, also the ones that no plan uses.
    private Collection<GoalNode> goals = List.of();

    // The debug files that are not written yet, by name.
    @Getter(NONE)
    private final ConcurrentMap<String, String> debugFiles = new ConcurrentSkipListMap<>();

    private @Nullable CallableMethods callableMethods;

    // The methods that the generated class cannot call, for the reason of a missing conversion.
    private List<ResolvedMethod> unusableMethods = List.of();

    // The name of each method that can be called.
    private List<String> methodNames = List.of();

    // The usable types of the uses declaration, in declaration order.
    private List<UsedType> usedTypes = List.of();

    // The per-mapper ResolveCtx the expand stage built, reused by generate to render the code of a step.
    private @Nullable ResolveCtx resolveCtx;

    // Diagnostics collected for this mapper's round, in report order (design D14) — flushed by MapperStep, never
    // eagerly.
    @Getter(NONE)
    private final List<Diagnostic> diagnostics = new ArrayList<>();

    // The classes whose nullness was read for this mapper, by qualified name, in the order of the first read.
    @Getter(NONE)
    private final Set<String> readClasses = new LinkedHashSet<>();

    // The type that has the methods of the receiver.
    public TypeElement containerOf(final Receiver receiver) {
        return receiver instanceof FieldReceiver
                ? usedTypes.get(((FieldReceiver) receiver).getPosition() - 1).getType()
                : mapperType;
    }

    // What the readers declare about the method, which they are asked one time.
    public CallableDeclarations callableDeclarations(
            final ExecutableElement method, final Function<ExecutableElement, CallableDeclarations> read) {
        return declarations.computeIfAbsent(method, read);
    }

    public void keepDebugFiles(final Map<String, String> files) {
        debugFiles.putAll(files);
    }

    public Map<String, String> getDebugFiles() {
        return unmodifiableMap(new LinkedHashMap<>(debugFiles));
    }

    public void readClass(final String qualifiedName) {
        readClasses.add(qualifiedName);
    }

    public Set<String> getReadClasses() {
        return unmodifiableSet(readClasses);
    }

    // Records diagnostic, collected rather than emitted. An error that no one method causes is an error of the mapper.
    public void report(final Diagnostic diagnostic) {
        mapperError = mapperError || diagnostic.getSeverity() == ERROR;
        diagnostics.add(diagnostic);
    }

    // Records an error of one method: it is broken, and the other methods are still checked.
    public void report(final ExecutableElement method, final Diagnostic diagnostic) {
        brokenMethods.add(method);
        diagnostics.add(diagnostic);
    }

    public boolean isBroken(final ExecutableElement method) {
        return brokenMethods.contains(method);
    }

    // Every diagnostic recorded so far this round, in report order.
    public List<Diagnostic> getDiagnostics() {
        return List.copyOf(diagnostics);
    }

    // Whether any recorded diagnostic is an error (a warning never counts).
    public boolean hasErrors() {
        return diagnostics.stream().anyMatch(diagnostic -> diagnostic.getSeverity() == ERROR);
    }
}
