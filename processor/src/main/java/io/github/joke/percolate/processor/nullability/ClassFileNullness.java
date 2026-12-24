package io.github.joke.percolate.processor.nullability;

import jakarta.inject.Inject;
import java.io.IOException;
import java.lang.annotation.Target;
import java.lang.module.ModuleFinder;
import java.util.Optional;
import javax.annotation.processing.Filer;
import javax.lang.model.element.ModuleElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.util.Elements;
import javax.tools.JavaFileManager.Location;
import lombok.RequiredArgsConstructor;
import org.jetbrains.annotations.VisibleForTesting;

import static java.lang.annotation.ElementType.TYPE_USE;
import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;
import static java.util.Arrays.asList;
import static java.util.function.Predicate.not;
import static javax.tools.StandardLocation.CLASS_PATH;
import static javax.tools.StandardLocation.MODULE_PATH;

// Searches the class file of a compiled class for an annotation for "nullable" (design D5 of change
// align-nullness-with-jspecify). A class file contains the names of its annotations as text, so no parser is
// necessary. The answer is for the class, not for one member.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class ClassFileNullness {

    private final Filer filer;
    private final Elements elements;
    private final NullabilityAnnotations annotations;

    // False without a class file: percolate reports only what it can prove.
    public boolean namesNullableAnnotation(final TypeElement type) {
        return classFile(type).filter(this::namesAny).isPresent();
    }

    // Whether content, a class file read byte by byte, names one of the annotations.
    @VisibleForTesting
    boolean namesAny(final String content) {
        return annotations.getNullableFqns().stream()
                .map(this::typeAnnotationName)
                .flatMap(Optional::stream)
                .anyMatch(content::contains);
    }

    // The text that a class file has for the annotation fqn, or empty if the annotation cannot be on a type and is
    // thus never hidden. An annotation that is not on the classpath can be on a type, for all percolate knows.
    @VisibleForTesting
    Optional<String> typeAnnotationName(final String fqn) {
        final var annotation = elements.getTypeElement(fqn);
        if (annotation == null) {
            return Optional.of(descriptor(fqn));
        }
        if (!permittedOnTypes(annotation)) {
            return Optional.empty();
        }
        return Optional.of(descriptor(elements.getBinaryName(annotation).toString()));
    }

    // The field descriptor of the type, in the bytes of a class file.
    @VisibleForTesting
    String descriptor(final String binaryName) {
        return new String(("L" + binaryName.replace('.', '/') + ";").getBytes(UTF_8), ISO_8859_1);
    }

    @VisibleForTesting
    boolean permittedOnTypes(final TypeElement annotation) {
        final var target = annotation.getAnnotation(Target.class);
        return target != null && asList(target.value()).contains(TYPE_USE);
    }

    // The bytes of the class file, one character for each byte.
    @VisibleForTesting
    Optional<String> classFile(final TypeElement type) {
        return Optional.ofNullable(elements.getModuleOf(type))
                .filter(not(ModuleElement::isUnnamed))
                .map(module -> classFileInModule(type, module))
                .orElseGet(() -> read(CLASS_PATH, packageName(type), fileName(type)));
    }

    // The classes of the JDK have no annotation that percolate reads; javac also throws a NullPointerException for a
    // system module on the module path.
    @VisibleForTesting
    Optional<String> classFileInModule(final TypeElement type, final ModuleElement module) {
        return isSystemModule(module)
                ? Optional.empty()
                : read(MODULE_PATH, module.getQualifiedName() + "/" + packageName(type), fileName(type));
    }

    @VisibleForTesting
    String packageName(final TypeElement type) {
        return elements.getPackageOf(type).getQualifiedName().toString();
    }

    // Also for a nested class: the file of a.Outer.Inner is Outer$Inner.class.
    @VisibleForTesting
    String fileName(final TypeElement type) {
        final var pkg = packageName(type);
        final var binaryName = elements.getBinaryName(type).toString();
        return binaryName.substring(pkg.isEmpty() ? 0 : pkg.length() + 1) + ".class";
    }

    @VisibleForTesting
    Optional<String> read(final Location location, final String directory, final String fileName) {
        try (var stream = filer.getResource(location, directory, fileName).openInputStream()) {
            return Optional.of(new String(stream.readAllBytes(), ISO_8859_1));
        } catch (final IOException e) {
            return Optional.empty();
        }
    }

    @VisibleForTesting
    boolean isSystemModule(final ModuleElement module) {
        return ModuleFinder.ofSystem()
                .find(module.getQualifiedName().toString())
                .isPresent();
    }
}
