package io.github.joke.percolate.processor.internal.stages.discover;

import io.github.joke.percolate.processor.model.CallableDeclarations;
import io.github.joke.percolate.processor.model.ScopeInputOverride;
import io.github.joke.percolate.spi.directive.CallableSink;
import io.github.joke.percolate.spi.directive.Visibility;
import java.util.ArrayList;
import java.util.List;
import javax.lang.model.element.VariableElement;
import org.jetbrains.annotations.VisibleForTesting;

// Collects what all readers declare about one method.
final class CallableSinkImpl implements CallableSink {

    private final List<ScopeInputOverride> scopeInputs = new ArrayList<>();

    private boolean calledByNameOnly;

    @Override
    public void onlyByName() {
        calledByNameOnly = true;
    }

    @Override
    public void scopeInput(final VariableElement parameter, final String name, final Visibility visibility) {
        scopeInputs.add(new ScopeInputOverride(parameter, name, visibility));
    }

    @VisibleForTesting
    CallableDeclarations declarations() {
        return new CallableDeclarations(List.copyOf(scopeInputs), calledByNameOnly);
    }
}
