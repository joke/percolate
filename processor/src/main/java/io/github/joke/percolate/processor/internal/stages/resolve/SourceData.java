package io.github.joke.percolate.processor.internal.stages.resolve;

import io.github.joke.percolate.spi.ResolveCtx;
import io.github.joke.percolate.spi.type.Member;
import io.github.joke.percolate.spi.type.TypeUse;
import jakarta.inject.Inject;
import java.util.List;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.Value;
import org.jetbrains.annotations.VisibleForTesting;

import static java.util.stream.Collectors.toUnmodifiableList;
import static java.util.stream.Collectors.toUnmodifiableSet;
import static java.util.stream.IntStream.range;
import static javax.lang.model.element.Modifier.ABSTRACT;
import static javax.lang.model.element.Modifier.TRANSIENT;
import static javax.lang.model.type.TypeKind.VOID;

// The properties of a source that percolate asks for (design D4 of change compare-read-members): a name that a path can
// read and that is data. A name is data if an instance field that is not transient, of the class or a superclass, has
// it, or if a read of it states an abstract method whose result is not the class itself. A name without a field is
// calculated, and a field that no path can read cannot be mapped. Field names are compared without their case. No name
// of a method is read here: only an accessor knows how a name becomes a member.
@RequiredArgsConstructor(onConstructor_ = @Inject)
public class SourceData {

    private final SourceReads reads;
    private final PathMatch match;

    // The names that are asked for at a source that can have each of the types, each one time.
    @VisibleForTesting
    List<String> names(final List<TypeUse> types, final ResolveCtx ctx) {
        return types.stream().flatMap(type -> of(type, ctx)).distinct().collect(toUnmodifiableList());
    }

    // The class whose data a source of the type has: that of the value of a presence type, else the type itself.
    @VisibleForTesting
    TypeUse value(final TypeUse type, final ResolveCtx ctx) {
        return reads.value(type, ctx);
    }

    // In the order of the properties that a path can read. One datum is asked for under one name.
    @VisibleForTesting
    Stream<String> of(final TypeUse type, final ResolveCtx ctx) {
        final var value = reads.value(type, ctx);
        final var fields = ctx.everyMember(value)
                .filter(this::isField)
                .map(Member::getName)
                .collect(toUnmodifiableList());
        final var data = reads.properties(type, ctx).stream()
                .map(name -> datum(type, name, ctx))
                .filter(datum -> isData(datum, value, fields, ctx))
                .collect(toUnmodifiableList());
        return range(0, data.size()).filter(index -> isFirst(data, index)).mapToObj(index -> data.get(index)
                .getName());
    }

    // A property with the members that its reads state.
    @VisibleForTesting
    Datum datum(final TypeUse type, final String name, final ResolveCtx ctx) {
        return new Datum(
                name,
                reads.reads(type, name, ctx)
                        .flatMap(found -> found.getRead().getMember().stream())
                        .collect(toUnmodifiableList()));
    }

    @VisibleForTesting
    boolean isData(final Datum datum, final TypeUse value, final List<String> fields, final ResolveCtx ctx) {
        return fields.stream().anyMatch(datum.getName()::equalsIgnoreCase)
                || datum.getMembers().stream().anyMatch(member -> isAbstractRead(member, value, ctx));
    }

    // Whether no earlier datum is the same property, such as a second name of one method.
    @VisibleForTesting
    boolean isFirst(final List<Datum> data, final int index) {
        final var segment = data.get(index).segment();
        return data.subList(0, index).stream().noneMatch(earlier -> match.isSameSegment(earlier.segment(), segment));
    }

    @VisibleForTesting
    boolean isField(final Member member) {
        return member.isField() && !member.isStatic() && !member.getModifiers().contains(TRANSIENT);
    }

    @VisibleForTesting
    boolean isAbstractRead(final Member member, final TypeUse type, final ResolveCtx ctx) {
        return member.isMethod() && member.getModifiers().contains(ABSTRACT) && isOtherValue(member, type, ctx);
    }

    // A result that is no value reads nothing, and one of the class itself is a method such as copy().
    @VisibleForTesting
    boolean isOtherValue(final Member accessor, final TypeUse type, final ResolveCtx ctx) {
        final var result = accessor.getType();
        return ctx.kind(result) != VOID && !ctx.isSameType(ctx.erasure(result), ctx.erasure(type));
    }

    @Value
    static class Datum {
        String name;
        List<Member> members;

        @VisibleForTesting
        SourcePath.Segment segment() {
            return new SourcePath.Segment(
                    name, members.stream().map(Member::getElement).collect(toUnmodifiableSet()));
        }
    }
}
