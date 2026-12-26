package io.github.joke.percolate.spi.builtins.assembly;

import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.CodeBlock;
import io.github.joke.percolate.lib.javapoet.NameAllocator;
import io.github.joke.percolate.lib.javapoet.TypeName;
import io.github.joke.percolate.spi.IncomingValues;
import io.github.joke.percolate.spi.Member;
import io.github.joke.percolate.spi.MemberRequest;
import io.github.joke.percolate.spi.OperationCodegen;
import io.github.joke.percolate.spi.Premise;
import io.github.joke.percolate.spi.Property;
import io.github.joke.percolate.spi.Rule;
import io.github.joke.percolate.spi.TypeUse;
import io.github.joke.percolate.spi.builtins.Labels;
import java.util.List;
import java.util.Map;
import javax.lang.model.element.TypeElement;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.spi.MemberRequest.method;
import static io.github.joke.percolate.spi.Premise.member;
import static io.github.joke.percolate.spi.Rule.Kind.BUILD;
import static io.github.joke.percolate.spi.Weights.STEP;
import static io.github.joke.percolate.spi.builtins.assembly.Setters.accepting;
import static io.github.joke.percolate.spi.builtins.assembly.Setters.propertyOf;
import static java.lang.String.join;
import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.joining;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;
import static java.util.stream.Stream.concat;

// Builds an object with a constructor and then, if it has properties beyond the parameters, its setters.
//
// The setter calls are statements, and every OperationCodegen renders one expression. They therefore live in a
// generated helper method that the rule requests through MemberRequest.method, and the rule renders one call to it.
//
// It is one n-ary rule with one member premise for each property: a partial plan then costs more than any total one, so
// no cheaper route can leave a property out.
@RequiredArgsConstructor
class ObjectAssembly {

    private static final String DEDUP_PREFIX = "setter:";
    private static final String NAME_HINT_PREFIX = "assemble";
    private static final String RESULT_BASE = "result";

    private final TypeUse target;
    private final TypeElement element;

    // The parameters of the constructor, in their order.
    private final List<Property> parameters;

    private final Map<String, List<Member>> setters;

    // The properties: each parameter is required, and each setter for a different name is optional.
    @VisibleForTesting
    List<Property> properties() {
        final var names = parameters.stream().map(Property::getName).collect(toUnmodifiableList());
        final var others = setters.entrySet().stream()
                .filter(setter -> names.stream().noneMatch(name -> name.equalsIgnoreCase(setter.getKey())))
                .map(setter -> propertyOf(setter.getKey(), setter.getValue()));
        return concat(parameters.stream(), others).collect(toUnmodifiableList());
    }

    // The rule for the supplied properties: the arguments of the constructor, then the setters in the given order.
    @VisibleForTesting
    Rule rule(final List<Property> supplied) {
        final var set = supplied.stream()
                .filter(property -> parameters.stream()
                        .noneMatch(parameter -> parameter.getName().equals(property.getName())))
                .collect(toUnmodifiableList());
        final var premises = concat(parameters.stream(), set.stream())
                .map(property -> member(property.getName(), property.getType()))
                .collect(toUnmodifiableList());
        final var names = premises.stream().map(Premise::getName).collect(toUnmodifiableList());
        if (set.isEmpty()) {
            return Rule.of(BUILD, constructorLabel(premises), STEP, construction(names), premises);
        }
        final var methods = set.stream().map(this::setterName).collect(toUnmodifiableList());
        final var request = helper(premises, methods);
        return Rule.of(BUILD, setterLabel(methods), STEP, call(names, request.getDedupKey()), premises)
                .withMemberRequests(List.of(request));
    }

    // The setter that accepts the type of the property.
    @VisibleForTesting
    String setterName(final Property property) {
        return accepting(requireNonNull(setters.get(property.getName())), property.getType())
                .getName();
    }

    @VisibleForTesting
    String constructorLabel(final List<Premise> premises) {
        final var types = premises.stream()
                .map(premise -> Labels.simple(premise.getType().getType()))
                .collect(joining(", "));
        return "new " + element.getSimpleName() + "(" + types + ")";
    }

    @VisibleForTesting
    String setterLabel(final List<String> methods) {
        return "new " + element.getSimpleName() + "()." + join(", ", methods);
    }

    // CodeBlock.joining is JavaPoet's own collector, not Collectors.joining.
    @VisibleForTesting
    OperationCodegen construction(final List<String> arguments) {
        return inputs -> CodeBlock.of(
                element.getTypeParameters().isEmpty() ? "new $T($L)" : "new $T<>($L)",
                ClassName.get(element),
                arguments.stream().map(inputs::byName).collect(CodeBlock.joining(", ")));
    }

    @VisibleForTesting
    OperationCodegen call(final List<String> arguments, final String dedupKey) {
        return inputs -> renderCall(arguments, dedupKey, inputs);
    }

    @VisibleForTesting
    @SuppressWarnings("PMD.UseStaticImports")
    CodeBlock renderCall(final List<String> arguments, final String dedupKey, final IncomingValues inputs) {
        final var values = arguments.stream().map(inputs::byName).collect(CodeBlock.joining(", "));
        return CodeBlock.of("$L($L)", inputs.member(dedupKey), values);
    }

    // The helper method that constructs the object, calls each setter and returns it.
    @VisibleForTesting
    MemberRequest helper(final List<Premise> premises, final List<String> methods) {
        final var allocator = new NameAllocator();
        final var names = premises.stream()
                .map(premise -> allocator.newName(premise.getName()))
                .collect(toUnmodifiableList());
        final var result = allocator.newName(RESULT_BASE);
        final var returnType = TypeName.get(target.getType());
        final var declared = premises.stream()
                .map(premise -> TypeName.get(premise.getType().getType()))
                .collect(toUnmodifiableList());
        final var arguments = range(0, names.size())
                .mapToObj(index -> new MemberRequest.Parameter(declared.get(index), names.get(index)))
                .collect(toUnmodifiableList());
        return method(
                NAME_HINT_PREFIX + element.getSimpleName(),
                returnType,
                arguments,
                body(returnType, result, names, methods),
                DEDUP_PREFIX + target.getType() + ":"
                        + premises.stream().map(this::key).collect(joining(",")));
    }

    // Two setters of one name differ by their type.
    @VisibleForTesting
    String key(final Premise premise) {
        return premise.getName() + " " + premise.getType();
    }

    @VisibleForTesting
    CodeBlock body(
            final TypeName returnType, final String result, final List<String> names, final List<String> methods) {
        final var constructorArguments = join(", ", names.subList(0, parameters.size()));
        final var body = CodeBlock.builder()
                .addStatement("$T $N = new $T($L)", returnType, result, returnType, constructorArguments);
        range(0, methods.size())
                .forEach(index -> body.addStatement(
                        "$N.$N($N)", result, methods.get(index), names.get(parameters.size() + index)));
        return body.addStatement("return $N", result).build();
    }
}
