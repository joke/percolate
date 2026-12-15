package io.github.joke.percolate.spi.builtins.methodcall

import io.github.joke.percolate.spi.ResolveCtx
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror

/**
 * {@link SubtypeDistance} unit-tested mock-only over the {@link ResolveCtx} type-query seam: the BFS walk it performs
 * is driven entirely by stubbed seam questions ({@code isSameType}/{@code isAssignable}/{@code superclassOf}/
 * {@code isDeclared}), never a real type hierarchy. {@link TypeMirror} tokens are opaque stand-ins named by their text
 * (see {@link #mirror}), never mocks, so the walk's text-keyed visited bookkeeping is exercised without pinning how
 * many times it reads that text.
 */
@Tag('unit')
class SubtypeDistanceSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeMirror from = mirror('A')
    TypeMirror to = mirror('C')

    def 'same-type return distance is 0'() {
        when:
        def distance = new SubtypeDistance().between(from, to, ctx)

        then:
        1 * ctx.isAssignable(from, to) >> true
        1 * ctx.isSameType(from, to) >> true
        0 * _

        expect:
        distance == 0
    }

    def 'pins current behaviour: a non-assignable input also returns distance 0'() {
        when:
        def distance = new SubtypeDistance().between(from, to, ctx)

        then: 'only the assignability short-circuit runs, so no supertype walk is ever entered'
        1 * ctx.isAssignable(from, to) >> false
        0 * _

        expect:
        // FOLLOW-UP: same-type and non-assignable both collapse to distance 0 — a distance and a "no path" outcome
        // are conflated in the current walk; carried forward unchanged from the pre-extraction behaviour.
        distance == 0
    }

    def 'walks a multi-hop supertype chain to find the target'() {
        TypeMirror mid = mirror('B')

        when:
        def distance = new SubtypeDistance().between(from, to, ctx)

        then:
        1 * ctx.isAssignable(from, to) >> true
        1 * ctx.isSameType(from, to) >> false
        1 * ctx.isDeclared(from) >> true
        1 * ctx.superclassOf(from) >> mid
        2 * ctx.isDeclared(mid) >> true
        1 * ctx.isSameType(mid, to) >> false
        1 * ctx.superclassOf(mid) >> to
        1 * ctx.isDeclared(to) >> true
        1 * ctx.isSameType(to, to) >> true
        0 * _

        expect:
        distance == 2
    }

    def 'bfsDistance returns 0 immediately when start and target are the same type'() {
        when:
        def distance = new SubtypeDistance().bfsDistance(from, to, ctx)

        then:
        1 * ctx.isSameType(from, to) >> true
        0 * _

        expect:
        distance == 0
    }

    def 'bfsDistance finds the target at the first hop, distance 1'() {
        when:
        def distance = new SubtypeDistance().bfsDistance(from, to, ctx)

        then:
        1 * ctx.isSameType(from, to) >> false
        1 * ctx.isDeclared(from) >> true
        1 * ctx.superclassOf(from) >> to
        1 * ctx.isDeclared(to) >> true
        1 * ctx.isSameType(to, to) >> true
        0 * _

        expect:
        distance == 1
    }

    def 'bfsDistance returns 0 when the start type is not declared (no supertype to walk)'() {
        when:
        def distance = new SubtypeDistance().bfsDistance(from, to, ctx)

        then:
        1 * ctx.isSameType(from, to) >> false
        1 * ctx.isDeclared(from) >> false
        0 * _

        expect:
        distance == 0
    }

    def 'bfsDistance returns 0 when the direct supertype is not declared (dead end)'() {
        TypeMirror mid = Mock()

        when:
        def distance = new SubtypeDistance().bfsDistance(from, to, ctx)

        then:
        1 * ctx.isSameType(from, to) >> false
        1 * ctx.isDeclared(from) >> true
        1 * ctx.superclassOf(from) >> mid
        1 * ctx.isDeclared(mid) >> false
        0 * _

        expect:
        distance == 0
    }

    def 'bfsDistance returns 0 when the supertype chain cycles back to an already-visited type'() {
        when:
        def distance = new SubtypeDistance().bfsDistance(from, to, ctx)

        then:
        1 * ctx.isSameType(from, to) >> false
        2 * ctx.isDeclared(from) >> true
        1 * ctx.superclassOf(from) >> from
        0 * _

        expect:
        distance == 0
    }

    // Visited-ness is keyed by the type's text, not by mirror identity: a second mirror for the same type closes the
    // cycle just as the first would, and the start type is seeded as visited before the walk begins.
    def 'bfsDistance treats a distinct mirror naming a visited type as already visited'() {
        TypeMirror mid = mirror('B')
        TypeMirror startAgain = mirror('A')

        when:
        def distance = new SubtypeDistance().bfsDistance(from, to, ctx)

        then:
        1 * ctx.isSameType(from, to) >> false
        1 * ctx.isDeclared(from) >> true
        1 * ctx.superclassOf(from) >> mid
        2 * ctx.isDeclared(mid) >> true
        1 * ctx.isSameType(mid, to) >> false
        1 * ctx.superclassOf(mid) >> startAgain
        1 * ctx.isDeclared(startAgain) >> true
        0 * _

        expect:
        distance == 0
    }

    /** A token whose only answer is its text, the one property the walk's visited bookkeeping reads. */
    private static TypeMirror mirror(final String text) {
        [toString: { -> text }] as TypeMirror
    }
}
