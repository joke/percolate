package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.processor.ParameterNames;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.construction.Property;
import io.github.joke.percolate.spi.type.TypeUse;
import jakarta.inject.Inject;
import java.util.List;
import java.util.Optional;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.VariableElement;
import lombok.RequiredArgsConstructor;

import static io.github.joke.percolate.spi.Subjects.resolve;

// The names of the constructor that creates a target, found by the declarations of its properties.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class ConstructorNames {

    private final ParameterNames names;

    // What an error says about the constructor, or empty if its names are known or no constructor creates the target.
    public Optional<String> unknown(final ResolveCtx ctx, final TypeUse target, final List<Property> properties) {
        return ctx.asTypeElement(target).stream()
                .flatMap(type -> properties.stream()
                        .map(property -> resolve(property.getSubject(), type).getElement()))
                .filter(VariableElement.class::isInstance)
                .map(Element::getEnclosingElement)
                .filter(owner -> owner.getKind() == ElementKind.CONSTRUCTOR)
                .map(ExecutableElement.class::cast)
                .findFirst()
                .flatMap(names::unknown);
    }
}
