package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.TypeUse;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.Value;

// The inputs that a goal can use by their name.
@Value
public class MethodInputs {

    List<Input> all;

    // The only input that no name connects to a target.
    public Optional<Input> implicit() {
        final var local = all.stream().filter(input -> !input.isAmbient()).collect(Collectors.toUnmodifiableList());
        return local.size() == 1 ? Optional.of(local.get(0)) : Optional.empty();
    }

    public MethodInputs ambient() {
        return new MethodInputs(all.stream().filter(Input::isAmbient).collect(Collectors.toUnmodifiableList()));
    }

    // The ambient input that has this published name.
    public Optional<Input> named(final String name) {
        return all.stream()
                .filter(Input::isAmbient)
                .filter(input -> input.getName().equals(name))
                .findFirst();
    }

    public Optional<Input> parameter(final String parameter) {
        return all.stream()
                .filter(input -> input.getParameter().equals(parameter))
                .findFirst();
    }

    public MethodInputs retyped(final Input changed, final TypeUse type) {
        return new MethodInputs(all.stream()
                .map(input -> input.equals(changed) ? input.withType(type) : input)
                .collect(Collectors.toUnmodifiableList()));
    }

    public List<String> parameterNames() {
        return all.stream().map(Input::getParameter).collect(Collectors.toUnmodifiableList());
    }
}
