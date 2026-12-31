package io.github.joke.percolate.spi.test

import io.github.joke.percolate.spi.CallableMethods
import io.github.joke.percolate.spi.Container
import io.github.joke.percolate.spi.Member
import io.github.joke.percolate.spi.MethodCandidate
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TextForm
import io.github.joke.percolate.spi.TypeUse

import javax.lang.model.element.Element
import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeKind
import javax.lang.model.type.TypeMirror
import javax.lang.model.util.Elements
import javax.lang.model.util.Types
import java.util.stream.Stream

/**
 * A real, deterministic, javac-free {@link ResolveCtx}: every leaf type-algebra and member-reflection question is
 * answered structurally over {@link FakeType}, never by consulting a compiler. The higher-level default methods
 * ({@code isType}/{@code isList}/{@code isCollection}/{@code isEnum}/{@code isReferenceType}/…) are deliberately
 * <b>not</b> overridden, so a spec built on this fake exercises their real composition logic — the point of
 * {@code ResolveCtxSpec}, which pins the seam's own default-method bodies. Register the structural facts a test
 * needs ({@link #assignable}, {@link #named}, {@link #members}) before use; everything else falls out of
 * {@link FakeType}'s shape, exactly like {@code isSameType} elsewhere in this codebase (see
 * {@code io.github.joke.percolate.processor.test.FakeResolveCtx}, the engine-side sibling this mirrors).
 */
class FakeResolveCtx implements ResolveCtx {

    private static final Map<TypeKind, String> WRAPPER_FQN = [
            (TypeKind.BOOLEAN): 'java.lang.Boolean',
            (TypeKind.BYTE)   : 'java.lang.Byte',
            (TypeKind.SHORT)  : 'java.lang.Short',
            (TypeKind.CHAR)   : 'java.lang.Character',
            (TypeKind.INT)    : 'java.lang.Integer',
            (TypeKind.LONG)   : 'java.lang.Long',
            (TypeKind.FLOAT)  : 'java.lang.Float',
            (TypeKind.DOUBLE) : 'java.lang.Double',
    ]

    private final List<List<TypeMirror>> assignableFacts = []
    private final Map<String, TypeElement> namedElements = [:]
    private final Map<TypeElement, String> elementNames = [:]
    private final Map<TypeElement, List<Member>> memberFacts = [:]
    private final Map<String, String> optionFacts = [:]

    @Override
    Types types() {
        throw new UnsupportedOperationException('FakeResolveCtx answers every seam question structurally')
    }

    @Override
    Elements elements() {
        throw new UnsupportedOperationException('FakeResolveCtx answers every seam question structurally')
    }

    @Override
    Optional<TypeUse> typeNamed(final String name, final TypeUse... arguments) {
        Optional.ofNullable(namedElements[name]).map { element ->
            TypeUse.nonNull(FakeType.declared(element, arguments*.type as TypeMirror[]), arguments)
        }
    }

    @Override
    TypeUse withArguments(final TypeUse type, final TypeUse... arguments) {
        TypeUse.nonNull(declaredType(((FakeType) type.type).identity(), arguments*.type as TypeMirror[]), arguments)
    }

    @Override
    boolean isSameType(final TypeUse a, final TypeUse b) {
        isSameType(a.type, b.type)
    }

    @Override
    boolean isAssignableType(final TypeUse a, final TypeUse b) {
        isAssignableType(a.type, b.type)
    }

    @Override
    Optional<TypeUse> asSuper(final TypeUse use, final String name) {
        Optional.empty()
    }

    @Override
    TypeUse erasure(final TypeUse type) {
        new TypeUse(erasure(type.type), type.nullness, [])
    }

    @Override
    TypeUse boxed(final TypeUse primitive) {
        TypeUse.nonNull(boxed(primitive.type))
    }

    @Override
    TypeUse unboxed(final TypeUse wrapper) {
        TypeUse.nonNull(unboxed(wrapper.type))
    }

    @Override
    List<TypeUse> permittedSubtypes(final TypeUse type) {
        []
    }

    @Override
    boolean isNameable(final TypeUse type) {
        true
    }

    @Override
    Optional<TextForm> textForm(final TypeUse type) {
        Optional.empty()
    }

    @Override
    CallableMethods callableMethods() {
        new CallableMethods() {
            @Override
            Stream<MethodCandidate> producing(final TypeMirror outputType) {
                Stream.empty()
            }

            @Override
            Stream<MethodCandidate> named(final String name) {
                Stream.empty()
            }
        }
    }

    @Override
    Optional<String> option(final String key) {
        Optional.ofNullable(optionFacts[key])
    }

    @Override
    List<Container> containers() {
        []
    }

    @Override
    Optional<TextForm> textForm(final TypeMirror type) {
        Optional.empty()
    }

    @Override
    TypeUse typeUse(final TypeMirror type, final Element declaration) {
        throw new UnsupportedOperationException('FakeResolveCtx reads no declaration')
    }

    @Override
    boolean fits(final TypeUse value, final TypeUse demanded) {
        value == demanded || assignableFacts.any { isSameType(it[0], value.type) && isSameType(it[1], demanded.type) }
    }

    @Override
    boolean isAssignable(final TypeUse value, final TypeUse demanded) {
        value == demanded
    }

    @Override
    Optional<TypeUse> asSuper(final TypeUse use, final TypeElement supertype) {
        Optional.empty()
    }

    /** Registers the raw processor-option value the fake reports from {@link #option(String)}. */
    void option(final String key, final String value) {
        optionFacts[key] = value
    }

    /** Declares that {@code from} is assignable to {@code to} (e.g. {@code List}'s erasure → {@code Collection}'s). */
    void assignable(final TypeMirror from, final TypeMirror to) {
        assignableFacts << [from, to]
    }

    /** Registers {@code element} as resolvable by {@link #typeElementNamed} under {@code fqn}. */
    void named(final String fqn, final TypeElement element) {
        namedElements[fqn] = element
        elementNames[element] = fqn
    }

    /** Declares {@code parent}'s members, as returned by {@link #members(TypeUse)}. */
    void members(final TypeElement parent, final List<Member> parentMembers) {
        memberFacts[parent] = parentMembers
    }

    @Override
    boolean isSameType(final TypeMirror a, final TypeMirror b) {
        if (a.is(b)) {
            return true
        }
        if (!(a instanceof FakeType) || !(b instanceof FakeType)) {
            return false
        }
        final FakeType fa = (FakeType) a
        final FakeType fb = (FakeType) b
        if (fa.kind != fb.kind) {
            return false
        }
        switch (fa.kind) {
            case TypeKind.ARRAY:
                return isSameType(fa.componentType(), fb.componentType())
            case TypeKind.DECLARED:
                final List<TypeMirror> aArgs = fa.typeArgs()
                final List<TypeMirror> bArgs = fb.typeArgs()
                return fa.identity() == fb.identity() && aArgs.size() == bArgs.size() &&
                        [aArgs, bArgs].transpose().every { pair -> isSameType(pair[0] as TypeMirror, pair[1] as TypeMirror) }
            default:
                // same kind, no further structure (primitives, NONE, …) — kind-equality is type-equality here
                return true
        }
    }

    @Override
    boolean isAssignableType(final TypeMirror a, final TypeMirror b) {
        isSameType(a, b) || assignableFacts.any { isSameType(it[0], a) && isSameType(it[1], b) }
    }

    @Override
    TypeMirror erasure(final TypeMirror type) {
        (type instanceof FakeType && type.kind == TypeKind.DECLARED)
                ? FakeType.declared(((FakeType) type).identity())
                : type
    }

    @Override
    boolean isDeclared(final TypeMirror type) {
        type instanceof FakeType && type.kind == TypeKind.DECLARED
    }

    @Override
    boolean isArray(final TypeMirror type) {
        type instanceof FakeType && type.kind == TypeKind.ARRAY
    }

    @Override
    TypeMirror declaredType(final TypeElement element, final TypeMirror... args) {
        FakeType.declared(element, args)
    }

    @Override
    TypeMirror boxed(final TypeMirror primitive) {
        final fqn = WRAPPER_FQN[primitive.kind]
        namedElements[fqn]?.asType()
    }

    @Override
    TypeMirror unboxed(final TypeMirror wrapper) {
        final fqn = elementNames[((FakeType) wrapper).identity()]
        FakeType.marker(WRAPPER_FQN.find { it.value == fqn }.key)
    }

    @Override
    TypeUse primitiveType(final TypeKind kind) {
        TypeUse.nonNull(FakeType.marker(kind))
    }

    @Override
    TypeElement typeElementNamed(final String fqn) {
        namedElements[fqn]
    }

    @Override
    Optional<TypeElement> asTypeElement(final TypeMirror type) {
        isDeclared(type) ? Optional.of(((FakeType) type).identity()) : Optional.empty()
    }

    @Override
    Stream<Member> members(final TypeUse type) {
        asTypeElement(type.type).map { memberFacts[it] ?: [] }.orElse([]).stream()
    }

    @Override
    Stream<Member> everyMember(final TypeUse type) {
        members(type)
    }
}
