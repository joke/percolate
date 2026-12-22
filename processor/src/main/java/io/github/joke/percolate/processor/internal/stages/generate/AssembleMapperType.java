package io.github.joke.percolate.processor.internal.stages.generate;

import com.groupcdg.pitest.annotations.CoverageIgnore;
import io.github.joke.percolate.lib.javapoet.AnnotationSpec;
import io.github.joke.percolate.lib.javapoet.ClassName;
import io.github.joke.percolate.lib.javapoet.JavaFile;
import io.github.joke.percolate.lib.javapoet.MethodSpec;
import io.github.joke.percolate.lib.javapoet.ParameterSpec;
import io.github.joke.percolate.lib.javapoet.TypeName;
import io.github.joke.percolate.processor.MapperContext;
import io.github.joke.percolate.processor.ProcessorOptions;
import io.github.joke.percolate.processor.internal.stages.generate.component.ComponentModel;
import jakarta.inject.Inject;
import java.io.IOException;
import java.util.List;
import javax.annotation.processing.Filer;
import javax.annotation.processing.Generated;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static io.github.joke.percolate.lib.javapoet.MethodSpec.constructorBuilder;
import static io.github.joke.percolate.lib.javapoet.MethodSpec.methodBuilder;
import static io.github.joke.percolate.lib.javapoet.TypeSpec.classBuilder;
import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.IntStream.range;
import static javax.lang.model.element.Modifier.PUBLIC;

// Assembles and writes the generated mapper implementation via JavaPoet and the Filer. The thin
// javax.lang.model/Filer leaf of code generation: covered end-to-end by the compile-based feature-e2e layer,
// not by a unit-test javac substrate — its decision logic lives in MapperTypeDecisions, which is unit-tested
// directly.
@CoverageIgnore
@RequiredArgsConstructor(onConstructor_ = @Inject)
public final class AssembleMapperType {

    private static final String GENERATED_VALUE = "io.github.joke.percolate";

    private final Filer filer;
    private final Elements elements;
    private final ProcessorOptions options;
    private final MapperTypeDecisions decisions;

    @VisibleForTesting
    void assemble(final MapperContext ctx, final MethodBodies methodBodies, final ComponentModel model)
            throws IOException {
        final var mapperType = ctx.getMapperType();
        final var simpleName = mapperType.getSimpleName() + "Impl";
        final var packageName =
                elements.getPackageOf(mapperType).getQualifiedName().toString();

        final var typeBuilder = classBuilder(simpleName)
                .addOriginatingElement(mapperType)
                .addModifiers(decisions.publicModifiers(options.isClassesFinal()))
                .addAnnotation(generatedAnnotation())
                .addAnnotations(annotations(model.typeAnnotations()))
                .addFields(methodBodies.getMembers())
                .addMethods(methodBodies.getMemberMethods())
                .addMethod(emptyPublicConstructor(model));

        if (decisions.isInterface(mapperType.getKind())) {
            typeBuilder.addSuperinterface(ClassName.get(mapperType));
        } else {
            typeBuilder.superclass(TypeName.get(mapperType.asType()));
        }

        methodBodies.getBodies().forEach(body -> typeBuilder.addMethod(overrideMethod(body)));

        JavaFile.builder(packageName, typeBuilder.build()).build().writeTo(filer);
    }

    @VisibleForTesting
    AnnotationSpec generatedAnnotation() {
        return AnnotationSpec.builder(Generated.class)
                .addMember("value", "$S", GENERATED_VALUE)
                .build();
    }

    @VisibleForTesting
    MethodSpec emptyPublicConstructor(final ComponentModel model) {
        return constructorBuilder()
                .addAnnotations(annotations(model.constructorAnnotations()))
                .addModifiers(PUBLIC)
                .build();
    }

    @VisibleForTesting
    List<AnnotationSpec> annotations(final List<ClassName> types) {
        return types.stream().map(type -> AnnotationSpec.builder(type).build()).collect(toUnmodifiableList());
    }

    @VisibleForTesting
    MethodSpec overrideMethod(final MethodImpl impl) {
        final var resolved = impl.getMethod();
        final var method = resolved.getMethod();
        final var builder = methodBuilder(method.getSimpleName().toString())
                .addModifiers(decisions.publicModifiers(options.isMethodsFinal()))
                .addAnnotation(Override.class)
                .returns(returnTypeName(resolved.getReturnType()))
                .addCode(impl.getBody())
                // percolate: when docTags is on, bracket the WHOLE generated method (signature through
                // closing brace) so a documentation include renders the complete method. Null off-path ⇒
                // consumer output byte-for-byte unchanged (change doc-tag-whole-methods).
                .docTag(options.isDocTags() ? method.getSimpleName().toString() : null);
        resolved.getThrownTypes().forEach(t -> builder.addException(TypeName.get(t)));
        final var parameters = method.getParameters();
        range(0, parameters.size())
                .forEach(index -> builder.addParameter(parameterSpec(
                        parameters.get(index), resolved.getParameterTypes().get(index))));
        return builder.build();
    }

    @VisibleForTesting
    ParameterSpec parameterSpec(final VariableElement parameter, final TypeMirror type) {
        return ParameterSpec.builder(
                        TypeName.get(type), parameter.getSimpleName().toString())
                .addModifiers(decisions.parameterModifiers(options.isParametersFinal()))
                .build();
    }

    @VisibleForTesting
    TypeName returnTypeName(final TypeMirror returnType) {
        return returnType.getKind() == TypeKind.VOID ? TypeName.VOID : TypeName.get(returnType);
    }
}
