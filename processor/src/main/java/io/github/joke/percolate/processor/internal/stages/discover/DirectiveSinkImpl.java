package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.Diagnostic;
import io.github.joke.percolate.processor.model.Bind;
import io.github.joke.percolate.processor.model.Fill;
import io.github.joke.percolate.processor.model.IgnoredPath;
import io.github.joke.percolate.processor.model.NamedMethod;
import io.github.joke.percolate.processor.model.ReverseDeclaration;
import io.github.joke.percolate.processor.model.ScopeInputOverride;
import io.github.joke.percolate.spi.DirectiveInput;
import io.github.joke.percolate.spi.DirectiveSink;
import io.github.joke.percolate.spi.Subject;
import io.github.joke.percolate.spi.UnmappedLevel;
import io.github.joke.percolate.spi.UnmappedSide;
import io.github.joke.percolate.spi.Visibility;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import javax.lang.model.element.VariableElement;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.processor.Diagnostic.error;
import static java.lang.String.join;
import static java.util.function.Predicate.not;

// The one DirectiveSink implementation, collecting one mapper method's reader calls as plain data (design D7 of
// change decouple-engine-from-strategy-semantics): every DirectiveReader on the processor path runs against the
// same instance, so declarations from different readers merge naturally — a duplicate target from two different
// readers is exactly as visible as one from a single reader's own repeated annotation.
@SuppressWarnings("PMD.UseConcurrentHashMap") // single-threaded annotation processing; no concurrent access
final class DirectiveSinkImpl implements DirectiveSink {

    private final List<Bind> binds = new ArrayList<>();
    private final Map<String, List<DirectiveInput>> inputsByTarget = new LinkedHashMap<>();
    private final List<ScopeInputOverride> scopeInputOverrides = new ArrayList<>();
    private final List<Diagnostic> rejections = new ArrayList<>();
    private final List<IgnoredPath> ignoredTargets = new ArrayList<>();
    private final List<IgnoredPath> ignoredSources = new ArrayList<>();
    private final Map<String, NamedMethod> methods = new LinkedHashMap<>();
    private final List<DirectiveInput> branches = new ArrayList<>();
    private final List<Fill> fills = new ArrayList<>();
    private final List<ReverseDeclaration> reverses = new ArrayList<>();
    private final Map<UnmappedSide, UnmappedLevel> levels = new EnumMap<>(UnmappedSide.class);

    @Override
    public void bind(final List<String> targetPath, final List<String> sourcePath, final Subject subject) {
        binds.add(new Bind(List.copyOf(targetPath), List.copyOf(sourcePath), subject));
    }

    @Override
    public void bindAll(
            final List<String> targetPath,
            final List<String> sourcePath,
            final List<String> overPath,
            final Subject subject) {
        fills.add(new Fill(List.copyOf(targetPath), List.copyOf(sourcePath), List.copyOf(overPath), subject));
    }

    @Override
    public void input(final List<String> targetPath, final DirectiveInput input) {
        inputsByTarget
                .computeIfAbsent(join(".", targetPath), key -> new ArrayList<>())
                .add(input);
    }

    @Override
    public void using(final List<String> targetPath, final String method, final Subject subject) {
        methods.putIfAbsent(join(".", targetPath), new NamedMethod(method, subject));
    }

    @Override
    public void branch(final DirectiveInput input) {
        branches.add(input);
    }

    @Override
    public void reverse(final Optional<String> method, final Subject subject) {
        reverses.add(new ReverseDeclaration(method, subject));
    }

    @Override
    public void scopeInput(final VariableElement parameter, final String name, final Visibility visibility) {
        scopeInputOverrides.add(new ScopeInputOverride(parameter, name, visibility));
    }

    @Override
    public void ignoreTarget(final List<String> targetPath, final Subject subject) {
        ignoredTargets.add(new IgnoredPath(List.copyOf(targetPath), subject));
    }

    @Override
    public void ignoreSource(final List<String> sourcePath, final Subject subject) {
        ignoredSources.add(new IgnoredPath(List.copyOf(sourcePath), subject));
    }

    @Override
    public void unmapped(final UnmappedSide side, final UnmappedLevel level) {
        levels.putIfAbsent(side, level);
    }

    @Override
    public void reject(final Subject subject, final String message) {
        rejections.add(error(subject, message).asPermanent());
    }

    // Whether a reader declared something about the result of the method, also if it was rejected. A scope input only
    // names a parameter.
    @VisibleForTesting
    boolean declaresMapping() {
        return Stream.of(
                        binds,
                        fills,
                        inputsByTarget.keySet(),
                        methods.keySet(),
                        ignoredTargets,
                        ignoredSources,
                        levels.keySet(),
                        branches,
                        reverses,
                        rejections)
                .anyMatch(not(Collection::isEmpty));
    }

    @VisibleForTesting
    List<Bind> getBinds() {
        return List.copyOf(binds);
    }

    @VisibleForTesting
    List<Fill> getFills() {
        return List.copyOf(fills);
    }

    @VisibleForTesting
    Map<String, List<DirectiveInput>> getInputsByTarget() {
        return Map.copyOf(inputsByTarget);
    }

    @VisibleForTesting
    Map<String, NamedMethod> getMethods() {
        return Map.copyOf(methods);
    }

    @VisibleForTesting
    List<ReverseDeclaration> getReverses() {
        return List.copyOf(reverses);
    }

    @VisibleForTesting
    List<DirectiveInput> getBranches() {
        return List.copyOf(branches);
    }

    @VisibleForTesting
    List<IgnoredPath> getIgnoredTargets() {
        return List.copyOf(ignoredTargets);
    }

    @VisibleForTesting
    List<IgnoredPath> getIgnoredSources() {
        return List.copyOf(ignoredSources);
    }

    @VisibleForTesting
    Map<UnmappedSide, UnmappedLevel> getLevels() {
        return Map.copyOf(levels);
    }

    @VisibleForTesting
    List<ScopeInputOverride> getScopeInputOverrides() {
        return List.copyOf(scopeInputOverrides);
    }

    @VisibleForTesting
    // What the readers rejected outright, already permanent — reported whether or not anything demands the path.
    List<Diagnostic> getRejections() {
        return List.copyOf(rejections);
    }
}
