package io.github.joke.percolate.processor.internal.stages.expand;

import io.github.joke.percolate.processor.internal.stages.CompleteTypes;
import io.github.joke.percolate.processor.nullability.NullabilityResolver;
import io.github.joke.percolate.processor.nullability.NullnessRelation;
import io.github.joke.percolate.processor.nullability.Supertypes;
import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.container.Container;
import io.github.joke.percolate.spi.conversion.TextForm;
import io.github.joke.percolate.spi.method.CallableMethods;
import io.github.joke.percolate.spi.type.Member;
import io.github.joke.percolate.spi.type.TypeUse;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Stream;
import javax.lang.model.element.Element;
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Stream.concat;
import static javax.lang.model.element.ElementKind.CONSTRUCTOR;

// The per-mapper ResolveCtx that the expansion hands to strategies. It is constructed once per mapper inside
// ExpandStage.run from the injected Types/Elements and the mapper's discovered CallableMethods, so there is no
// ThreadLocal bridging a singleton context (design D6). Its .option(key) lookup over the raw -A processor
// options is the single option-reading seam of the strategies.
final class CompileResolveCtx implements RevealingResolveCtx {

    private final Elements elemElements;

    private final Types elemTypes;

    private final CallableMethods elemCallableMethods;

    private final Map<String, String> elemOptions;
    private final NullabilityResolver elemNullness;
    private final List<Container> elemContainers;
    private final TextForms elemTextForms;
    private final Supertypes supertypes;
    private final CompilerTypes answers;
    private final NullnessRelation nullnessRelation;
    private final Consumer<TypeElement> incomplete;
    private final CompleteTypes completeTypes;
    private final MemberReader reader;
    private final MemberAccess access;
    private final PermittedSubtypes subtypes = new PermittedSubtypes();
    private final PackageElement from;
    private final Set<TypeElement> reported = new HashSet<>();

    // The members of one use of a class, kept for the mapper: each segment of a source path asks for all of them, and
    // to read them again for each one makes a class with many properties slow. The context ends with the mapper and
    // its round, so a later round reads the members that a different processor added.
    private final Map<List<Object>, List<Member>> given = new ConcurrentHashMap<>();

    // The unusable members that are given although the generated code cannot use them.
    private final Predicate<Element> revealed;

    CompileResolveCtx(
            final Elements elemElements,
            final Types elemTypes,
            final CallableMethods elemCallableMethods,
            final Map<String, String> elemOptions,
            final NullabilityResolver elemNullness,
            final List<Container> containers,
            final TextForms textForms,
            final PackageElement from,
            final Consumer<TypeElement> incomplete) {
        this(
                elemElements,
                elemTypes,
                elemCallableMethods,
                elemOptions,
                elemNullness,
                containers,
                textForms,
                from,
                incomplete,
                member -> false);
    }

    private CompileResolveCtx(
            final Elements elemElements,
            final Types elemTypes,
            final CallableMethods elemCallableMethods,
            final Map<String, String> elemOptions,
            final NullabilityResolver elemNullness,
            final List<Container> containers,
            final TextForms textForms,
            final PackageElement from,
            final Consumer<TypeElement> incomplete,
            final Predicate<Element> revealed) {
        this.elemElements = elemElements;
        this.elemTypes = elemTypes;
        this.elemCallableMethods = elemCallableMethods;
        this.elemOptions = elemOptions;
        this.elemNullness = elemNullness;
        this.elemContainers = containers;
        this.elemTextForms = textForms;
        this.supertypes = new Supertypes(elemTypes, elemNullness);
        this.nullnessRelation = new NullnessRelation(elemTypes, supertypes);
        this.answers = new CompilerTypes(elemElements, elemTypes, supertypes);
        this.from = from;
        this.incomplete = incomplete;
        this.completeTypes = new CompleteTypes(elemTypes);
        this.reader = new MemberReader(elemElements, elemTypes, elemNullness, supertypes);
        this.access = new MemberAccess(elemElements, elemTypes);
        this.revealed = revealed;
    }

    @Override
    public ResolveCtx revealing(final Predicate<Element> shown) {
        return new CompileResolveCtx(
                elemElements,
                elemTypes,
                elemCallableMethods,
                elemOptions,
                elemNullness,
                elemContainers,
                elemTextForms,
                from,
                incomplete,
                shown);
    }

    @Override
    public Stream<Member> members(final TypeUse type) {
        return classOf(type).map(element -> kept(type, element)).orElseGet(List::of).stream();
    }

    // The compiler captures a use with a wildcard again for each read of its members, as javac does for each
    // expression. Such a use is not kept, so that two reads never share one captured type.
    @VisibleForTesting
    List<Member> kept(final TypeUse type, final TypeElement element) {
        return reader.hasWildcard(type)
                ? writable(type, element)
                : given.computeIfAbsent(identity(type), key -> writable(type, element));
    }

    @VisibleForTesting
    List<Member> writable(final TypeUse type, final TypeElement element) {
        return read(type, element)
                .filter(member -> isWritable(member) || isRevealed(member.getElement()))
                .collect(toUnmodifiableList());
    }

    // What the members of a use depend on: the type of the compiler itself and the qualifiers of each part. The
    // equality of TypeUse compares names and ignores the modifiability, so it cannot be the key.
    @VisibleForTesting
    List<Object> identity(final TypeUse type) {
        return List.of(
                type.getType(),
                type.getNullness(),
                type.getModifiability(),
                type.getArguments().stream().map(this::identity).collect(toUnmodifiableList()));
    }

    @VisibleForTesting
    Stream<Member> read(final TypeUse type, final TypeElement element) {
        return reader.members(type, element, member -> isGiven(member, element));
    }

    // A member whose types the generated code cannot write is not usable: it would not compile where it declares a
    // variable, a parameter or a lambda for the value.
    @VisibleForTesting
    boolean isWritable(final Member member) {
        return concat(
                        Stream.of(member.getType()),
                        member.getParameters().stream().map(Member.Parameter::getType))
                .allMatch(this::isNameable);
    }

    @Override
    public boolean isNameable(final TypeUse use) {
        return access.isNameable(use.getType(), from);
    }

    @Override
    public String reason(final Element member) {
        return access.reason(member, from);
    }

    @Override
    public Stream<Member> everyMember(final TypeUse type) {
        return classOf(type).map(element -> readEvery(type, element)).orElseGet(Stream::empty);
    }

    @VisibleForTesting
    Stream<Member> readEvery(final TypeUse type, final TypeElement element) {
        return reader.everyMember(type, element);
    }

    // A type with a supertype that does not exist yet lacks its inherited members, without any error of its own. Such a
    // type is reported, so that a later round asks again.
    @VisibleForTesting
    Optional<TypeElement> classOf(final TypeUse type) {
        final var element = asTypeElement(type);
        element.filter(found -> !completeTypes.hasAllSupertypes(found) && reported.add(found))
                .ifPresent(incomplete);
        return element;
    }

    // No constructor of a class that cannot be created is ever given.
    @VisibleForTesting
    boolean isGiven(final Element member, final TypeElement type) {
        return canBeCalled(member, type) && (isUsable(member, type) || isRevealed(member));
    }

    @VisibleForTesting
    boolean canBeCalled(final Element member, final TypeElement type) {
        return member.getKind() != CONSTRUCTOR || isCreatable(type);
    }

    @VisibleForTesting
    boolean isRevealed(final Element member) {
        return revealed.test(member);
    }

    @VisibleForTesting
    boolean isCreatable(final TypeElement type) {
        return access.isCreatable(type);
    }

    @VisibleForTesting
    boolean isUsable(final Element member, final TypeElement type) {
        return access.isUsable(member, type, from);
    }

    @Override
    public List<TypeUse> permittedSubtypes(final TypeUse type) {
        return asTypeElement(type).map(subtypes::of).orElseGet(List::of).stream()
                .map(TypeUse::nonNull)
                .collect(toUnmodifiableList());
    }

    @Override
    public CallableMethods callableMethods() {
        return elemCallableMethods;
    }

    @Override
    public Optional<String> option(final String key) {
        return Optional.ofNullable(elemOptions.get(key));
    }

    @Override
    public TypeUse typeUse(final TypeMirror type, final Element declaration) {
        return elemNullness.resolve(type, declaration);
    }

    @Override
    public Optional<TypeUse> typeNamed(final String name, final TypeUse... arguments) {
        return answers.typeNamed(name, arguments);
    }

    @Override
    public TypeUse withArguments(final TypeUse type, final TypeUse... arguments) {
        return answers.withArguments(type, arguments);
    }

    @Override
    public boolean isSameType(final TypeUse a, final TypeUse b) {
        return answers.isSameType(a, b);
    }

    @Override
    public boolean isAssignableType(final TypeUse a, final TypeUse b) {
        return answers.isAssignableType(a, b);
    }

    @Override
    public TypeUse erasure(final TypeUse type) {
        return answers.erasure(type);
    }

    @Override
    public TypeUse primitiveType(final TypeKind kind) {
        return answers.primitiveType(kind);
    }

    @Override
    public TypeUse boxed(final TypeUse primitive) {
        return answers.boxed(primitive);
    }

    @Override
    public TypeUse unboxed(final TypeUse wrapper) {
        return answers.unboxed(wrapper);
    }

    @Override
    public Optional<TypeUse> asSuper(final TypeUse use, final String name) {
        return answers.asSuper(use, name);
    }

    @Override
    public boolean fits(final TypeUse value, final TypeUse demanded) {
        return isSubtype(value.getType(), demanded.getType()) && nullnessRelation.fits(value, demanded);
    }

    // The compiler calls an int a subtype of a long. Here a primitive type fits only itself: a strategy converts it.
    @VisibleForTesting
    boolean isSubtype(final TypeMirror value, final TypeMirror demanded) {
        if (value.getKind().isPrimitive() || demanded.getKind().isPrimitive()) {
            return elemTypes.isSameType(value, demanded);
        }
        return elemTypes.isSubtype(value, demanded);
    }

    @Override
    public boolean isAssignable(final TypeUse value, final TypeUse demanded) {
        return isAssignableType(value, demanded) && nullnessRelation.fits(value, demanded);
    }

    @Override
    public List<Container> containers() {
        return elemContainers;
    }

    @Override
    public Optional<TextForm> textForm(final TypeUse type) {
        return elemTextForms.one(type, this);
    }
}
