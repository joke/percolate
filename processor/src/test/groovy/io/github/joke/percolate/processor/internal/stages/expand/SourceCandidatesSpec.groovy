package io.github.joke.percolate.processor.internal.stages.expand

import io.github.joke.percolate.processor.internal.graph.AccessPath
import io.github.joke.percolate.processor.internal.graph.AddValue
import io.github.joke.percolate.processor.internal.graph.InputDecl
import io.github.joke.percolate.processor.internal.graph.Location
import io.github.joke.percolate.processor.internal.graph.MapperGraph
import io.github.joke.percolate.processor.internal.graph.Scope
import io.github.joke.percolate.processor.internal.graph.SourceLocation
import io.github.joke.percolate.processor.internal.graph.TargetLocation
import io.github.joke.percolate.processor.internal.graph.TargetPath
import io.github.joke.percolate.processor.internal.graph.Value
import io.github.joke.percolate.processor.internal.graph.Visibility
import io.github.joke.percolate.processor.test.FakeType
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.Nullability
import io.github.joke.percolate.spi.Port
import io.github.joke.percolate.spi.ResolveCtx
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.type.TypeMirror
import java.util.stream.Stream

/**
 * {@link SourceCandidates} unit-tested over the {@link ResolveCtx} type-query seam (change
 * {@code type-query-seam}, extended by {@code decouple-engine-from-strategy-semantics}): the sole type questions —
 * same-type and assignability — are interaction-verified on a mocked {@code ResolveCtx}, every {@link TypeMirror} is
 * a {@link FakeType} token, scopes are plain in-memory fakes, and the graph is a real in-memory structure. No javac.
 * The cases isolate the {@code matchesPort} type/nullness rule, the declared supply of {@code matchingSource} (the
 * pinned source, the implicit source for a return root, else {@code null}), {@code declaredSource}, and
 * {@code byNameSource}'s own-scope-then-nearest-inherited-ancestor walk (design D5).
 */
@Tag('unit')
class SourceCandidatesSpec extends Specification {

    ResolveCtx resolveCtx = Mock()
    MapperGraph graph = new MapperGraph()
    ImplicitSource implicitSource = Mock()
    SourceCandidates candidates = new SourceCandidates(graph, new Applier(), resolveCtx, implicitSource)

    TypeMirror personType = FakeType.declared('Person')
    TypeMirror intType = FakeType.declared('int')

    // ---- matchesPort: same type, non-null source satisfies any nullness --------------------------------------

    def 'matchesPort is true for an equal type and compatible nullness'() {
        def scope = scopeOf('s')

        when:
        def actual = candidates.matchesPort(value(scope, personType, source), port(personType, demanded))

        then:
        1 * resolveCtx.isSameType(personType, personType) >> true
        0 * _

        expect:
        actual

        where:
        source               | demanded
        Nullability.NON_NULL | Nullability.NON_NULL
        Nullability.NON_NULL | Nullability.NULLABLE
        Nullability.NULLABLE | Nullability.NULLABLE
    }

    def 'matchesPort is false when a NULLABLE source would feed a NON_NULL port'() {
        def scope = scopeOf('s')

        when:
        def actual = candidates.matchesPort(value(scope, personType, Nullability.NULLABLE),
                port(personType, Nullability.NON_NULL))

        then:
        0 * _

        expect:
        !actual
    }

    def 'matchesPort is false for a different type regardless of nullness'() {
        def scope = scopeOf('s')

        when:
        def actual = candidates.matchesPort(value(scope, intType, Nullability.NON_NULL),
                port(personType, Nullability.NON_NULL))

        then:
        1 * resolveCtx.isSameType(intType, personType) >> false
        0 * _

        expect:
        !actual
    }

    // ---- matchingSource: only the declared supply of the demand -----------------------------------------------

    def 'matchingSource returns a pinned source that matches the port'() {
        def scope = scopeOf('s')
        def pinned = value(scope, personType, Nullability.NON_NULL)

        when:
        def actual = candidates.matchingSource(demand(scope, 'a'), port(personType, Nullability.NON_NULL), pinned)

        then:
        1 * resolveCtx.isSameType(personType, personType) >> true
        0 * _

        expect:
        actual.is(pinned)
    }

    def 'matchingSource returns null for a non-matching pinned source, whatever the scope declares (#path)'() {
        def scope = scopeOf('s', [inputDecl(personType, Nullability.NON_NULL, leaf('p'))])
        def pinned = value(scope, intType, Nullability.NON_NULL)

        when:
        def chosen = candidates.matchingSource(demand(scope, path), port(personType, Nullability.NON_NULL), pinned)

        then:
        1 * resolveCtx.isSameType(intType, personType) >> false
        0 * _

        expect:
        chosen == null

        where:
        path << ['', 'a']
    }

    def 'matchingSource materialises the implicit source for a return root without a pinned source'() {
        def decl = inputDecl(personType, Nullability.NON_NULL, leaf('p'))
        def scope = scopeOf('s', [decl])

        when:
        def chosen = candidates.matchingSource(demand(scope, ''), port(personType, Nullability.NON_NULL), null)

        then:
        1 * implicitSource.of(scope) >> Optional.of(decl)
        1 * resolveCtx.isSameType(personType, personType) >> true
        0 * _

        expect:
        chosen.loc instanceof SourceLocation
        chosen.loc.role() == Location.Role.LEAF
        chosen.use.type.is(personType)
    }

    def 'matchingSource returns null for an implicit source of a different type, and adds no value for it'() {
        def decl = inputDecl(intType, Nullability.NON_NULL, leaf('p'))
        def scope = scopeOf('s', [decl])
        def output = demand(scope, '')

        when:
        def chosen = candidates.matchingSource(output, port(personType, Nullability.NON_NULL), null)

        then:
        1 * implicitSource.of(scope) >> Optional.of(decl)
        1 * resolveCtx.isSameType(intType, personType) >> false
        0 * _

        expect:
        chosen == null
        graph.scopeView(scope).vertexSet() == [output] as Set
    }

    def 'matchingSource never offers an input or a discovered source to a return root without an implicit source'() {
        def scope = scopeOf('s', [inputDecl(personType, Nullability.NON_NULL, leaf('p'))])
        source(scope, access('a', 'b'), personType, Nullability.NON_NULL)

        when:
        def chosen = candidates.matchingSource(demand(scope, ''), port(personType, Nullability.NON_NULL), null)

        then:
        1 * implicitSource.of(scope) >> Optional.empty()
        0 * _

        expect:
        chosen == null
    }

    def 'matchingSource never offers a discovered source to a target that does not declare it'() {
        def scope = scopeOf('s')
        source(scope, access('a', 'b'), personType, Nullability.NON_NULL)

        when:
        def chosen = candidates.matchingSource(demand(scope, 'a'), port(personType, Nullability.NON_NULL), null)

        then:
        0 * _

        expect:
        chosen == null
    }

    def 'matchingSource offers no parameter to a target below the return root without a pinned source'() {
        def scope = scopeOf('s', [inputDecl(personType, Nullability.NON_NULL, leaf('p'))])

        when:
        def chosen = candidates.matchingSource(demand(scope, 'a'), port(personType, Nullability.NON_NULL), null)

        then:
        0 * _

        expect:
        chosen == null
    }

    // ---- declaredSource --------------------------------------------------------------------------------------

    def 'declaredSource is the pinned source, whatever the scope declares'() {
        def scope = scopeOf('s', [inputDecl(intType, Nullability.NON_NULL, leaf('other'))])
        def pinned = source(scope, access('g', 'a'), personType, Nullability.NULLABLE)

        when:
        def result = candidates.declaredSource(demand(scope, 'a'), pinned)

        then:
        0 * _

        expect:
        result.get() == TypeUse.nullable(personType)
    }

    def 'declaredSource of a return root without a pinned source is the implicit source'() {
        def decl = inputDecl(personType, Nullability.NULLABLE, leaf('p'))
        def scope = scopeOf('s', [decl])

        when:
        def result = candidates.declaredSource(demand(scope, ''), null)

        then:
        1 * implicitSource.of(scope) >> Optional.of(decl)
        0 * _

        expect:
        result.get() == TypeUse.nullable(personType)
    }

    def 'declaredSource is empty for a return root without an implicit source, although the graph has other sources'() {
        def scope = scopeOf('s')
        source(scope, leaf('ambient'), personType, Nullability.NON_NULL)

        when:
        def result = candidates.declaredSource(demand(scope, ''), null)

        then:
        1 * implicitSource.of(scope) >> Optional.empty()
        0 * _

        expect:
        result.empty
    }

    def 'declaredSource is empty for a target below the return root without a pinned source'() {
        def scope = scopeOf('s', [inputDecl(personType, Nullability.NON_NULL, leaf('p'))])

        when:
        def result = candidates.declaredSource(demand(scope, 'a'), null)

        then:
        0 * _

        expect:
        result.empty
    }

    // ---- byNameSource: own scope first, then the nearest INHERITED ancestor ------------------------------------

    def 'byNameSource materialises the binding whose name matches the port, when the type is assignable'() {
        def scope = scopeOf('s', [inputDecl(personType, Nullability.NON_NULL, leaf('order'), 'order')])

        when:
        def bound = candidates.byNameSource(scope, byNamePort('order', personType))

        then:
        1 * resolveCtx.isAssignable(personType, personType) >> true
        0 * _

        expect:
        bound.loc == leaf('order')
        bound.use.type.is(personType)
    }

    def 'byNameSource returns null when no declaration matches the name anywhere in the ancestor chain'() {
        def scope = scopeOf('s', [inputDecl(personType, Nullability.NON_NULL, leaf('other'), 'other')])

        when:
        def bound = candidates.byNameSource(scope, byNamePort('order', personType))

        then:
        0 * _

        expect:
        bound == null
    }

    def "byNameSource returns null when the binding's type is not assignable to the port's declared type"() {
        def scope = scopeOf('s', [inputDecl(intType, Nullability.NON_NULL, leaf('order'), 'order')])

        when:
        def result = candidates.byNameSource(scope, byNamePort('order', personType))

        then:
        1 * resolveCtx.isAssignable(intType, personType) >> false
        0 * _

        expect:
        result == null
    }

    def 'byNameSource selects the earlier-declared binding when two of its own declarations share a name'() {
        def before = inputDecl(personType, Nullability.NON_NULL, leaf('before'), 'order')
        def after = inputDecl(personType, Nullability.NON_NULL, leaf('after'), 'order')
        def scope = scopeOf('s', [before, after])

        when:
        def bound = candidates.byNameSource(scope, byNamePort('order', personType))

        then:
        1 * resolveCtx.isAssignable(personType, personType) >> true
        0 * _

        expect:
        bound.loc == leaf('before')
    }

    def 'byNameSource walks to the nearest ancestor scope declaring the name INHERITED, but materialises in the requesting scope'() {
        def inherited = inputDecl(personType, Nullability.NON_NULL, leaf('order'), 'order', Visibility.INHERITED)
        def parent = scopeOf('s', [inherited])
        def childScope = scopeOf('c', [], parent)

        when:
        def bound = candidates.byNameSource(childScope, byNamePort('order', personType))

        then:
        1 * resolveCtx.isAssignable(personType, personType) >> true
        0 * _

        expect:
        bound.scope.is(childScope)
        bound.loc == leaf('order')
    }

    def "byNameSource ignores an ancestor's own declaration that is not marked INHERITED"() {
        def local = inputDecl(personType, Nullability.NON_NULL, leaf('order'), 'order', Visibility.LOCAL)
        def parent = scopeOf('s', [local])
        def childScope = scopeOf('c', [], parent)

        when:
        def bound = candidates.byNameSource(childScope, byNamePort('order', personType))

        then:
        0 * _

        expect:
        bound == null
    }

    // ---- byNameDeclaredType --------------------------------------------------------------------------------------

    def 'byNameDeclaredType reports the declared type of a matching binding regardless of assignability'() {
        def scope = scopeOf('s', [inputDecl(intType, Nullability.NON_NULL, leaf('order'), 'order')])

        when:
        def declared = candidates.byNameDeclaredType(scope, byNamePort('order', personType))

        then:
        0 * _

        expect:
        declared.get().is(intType)
    }

    def 'byNameDeclaredType is empty when no binding matches the name'() {
        def scope = scopeOf('s', [inputDecl(personType, Nullability.NON_NULL, leaf('other'), 'other')])

        when:
        def declared = candidates.byNameDeclaredType(scope, byNamePort('order', personType))

        then:
        0 * _

        expect:
        declared.empty
    }

    // ---- helpers ---------------------------------------------------------------------------------------------

    /** An in-memory {@link Scope} with the given declarations and parent; no mock traffic. */
    private Scope scopeOf(final String name, final List<InputDecl> decls = [], final Scope up = null) {
        new Scope() {
            String encode() { name }

            Optional<Scope> parent() { Optional.ofNullable(up) }

            Stream<InputDecl> inputDecls() { decls.stream() }
        }
    }

    private Value value(final Scope scope, final TypeMirror type, final Nullability nullness) {
        graph.apply(new AddValue(scope, access('leaf', 'one'), new TypeUse(type, nullness, [])))
    }

    private Value source(final Scope scope, final Location location, final TypeMirror type, final Nullability nullness) {
        graph.apply(new AddValue(scope, location, new TypeUse(type, nullness, [])))
    }

    private Value demand(final Scope scope, final String path) {
        graph.apply(new AddValue(
                scope, new TargetLocation(TargetPath.of(path)), TypeUse.nonNull(personType)))
    }

    private Port port(final TypeMirror type, final Nullability nullness) {
        Port.byTypeOrDecline('p', new TypeUse(type, nullness, []))
    }

    private SourceLocation access(final String a, final String b) {
        new SourceLocation(new AccessPath([a, b]))
    }

    private SourceLocation leaf(final String segment) {
        new SourceLocation(new AccessPath([segment]))
    }

    private InputDecl inputDecl(
            final TypeMirror type, final Nullability nullness, final Location location,
            final String name = 'x', final Visibility visibility = Visibility.LOCAL) {
        new InputDecl(location, new TypeUse(type, nullness, []), name, visibility)
    }

    private Port byNamePort(final String bindingName, final TypeMirror type) {
        Port.byName(bindingName, TypeUse.nonNull(type), bindingName)
    }
}
