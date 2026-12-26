package io.github.joke.percolate.processor.internal.stages.resolve

import io.github.joke.percolate.processor.internal.stages.expand.MemberAccess
import io.github.joke.percolate.processor.internal.stages.expand.RevealingResolveCtx
import io.github.joke.percolate.spi.ResolveCtx
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.Element
import java.util.function.Predicate

/** Why a name that is not found would exist if the generated code could use each member. */
@Tag('unit')
class HiddenMembersSpec extends Specification {

    MemberAccess access = Mock()
    HiddenMembers hidden = new HiddenMembers(access)
    RevealingResolveCtx ctx = Mock()
    Element getter = Mock()
    Element other = Mock()

    def 'a context that reveals nothing has no reason'() {
        expect:
        hidden.reason(Mock(ResolveCtx), { true } as Predicate).empty
    }

    def 'a name that is not found either way has no reason'() {
        ResolveCtx shown = Mock()

        when:
        def reason = hidden.reason(ctx, { false } as Predicate)

        then:
        1 * ctx.revealing({ it != null }) >> shown
        0 * _

        expect:
        reason.empty
    }

    def 'the reason names each member without which the name is not found'() {
        Predicate shown = null
        def context = [revealing: { Predicate accepted -> shown = accepted; Mock(ResolveCtx) }] as RevealingResolveCtx
        def finds = { ResolveCtx it -> [getter, other].findAll { shown.test(it) }.contains(getter) } as Predicate

        when:
        def reason = hidden.reason(context, finds)

        then:
        1 * access.reason(getter) >> 'getX() is not accessible'
        0 * _

        expect:
        reason == Optional.of('getX() is not accessible')
    }

    def 'a name that is found without a hidden member has no reason'() {
        ResolveCtx shown = Mock()

        when:
        def reason = hidden.reason(ctx, { true } as Predicate)

        then:
        1 * ctx.revealing({ it != null }) >> shown
        0 * _

        expect:
        reason.empty
    }

    def 'a member that is shown is shown again, and is recorded one time'() {
        def asked = [] as Set

        expect:
        hidden.isShown(getter, asked)
        hidden.isShown(getter, asked)
        asked == [getter] as Set
    }
}
