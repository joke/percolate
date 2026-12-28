package io.github.joke.percolate.spi.builtins.assembly

import io.github.joke.percolate.spi.Property
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.Subjects
import io.github.joke.percolate.spi.TypeUse
import io.github.joke.percolate.spi.builtins.TestMembers
import spock.lang.Specification
import spock.lang.Tag
import javax.lang.model.element.Element
import javax.lang.model.element.Modifier
import javax.lang.model.type.TypeMirror
import java.lang.reflect.InvocationTargetException
import java.util.stream.Stream

/** The methods that put one property each into an object. */
@Tag('unit')
class SettersSpec extends Specification {

    ResolveCtx ctx = Mock()
    TypeUse target = TypeUse.nonNull(Mock(TypeMirror))
    TypeUse string = TypeUse.nonNull([toString: { 'String' }] as TypeMirror)
    TypeUse number = TypeUse.nonNull([toString: { 'int' }] as TypeMirror)

    def 'the setters of a type are its set methods by their property, with one setter for each parameter type'() {
        def first = setter('setName', string)
        def overload = setter('setName', number)
        def again = setter('setName', string)
        def other = setter('configure', string)
        def pair = TestMembers.method('setPair', target,
                [TestMembers.parameter('left', string), TestMembers.parameter('right', string)])

        when:
        def found = Setters.of(target, ctx)

        then:
        1 * ctx.members(target) >> Stream.of(first, overload, again, other, pair)
        0 * _

        expect:
        found == [name: [first, overload]]
    }

    def 'a method without a property is none, and two methods of one parameter type are one setter'() {
        def first = setter('name', string)
        def again = setter('name', string)
        def none = setter('configure', string)

        expect:
        Setters.byProperty(Stream.of(none, first, again)) { it == 'name' ? Optional.of(it) : Optional.empty() } ==
                [name: [first]]
    }

    def 'the property of the setters is declared at the first one'() {
        def first = setter('setName', string)

        when:
        def property = Setters.propertyOf('name', [first, setter('setName', number)])

        then:
        0 * _

        expect:
        Subjects.resolve(property.subject, Mock(Element)).element.is(first.element)
    }

    def 'a property that no setter accepts is a defect'() {
        when:
        Setters.accepting([name: [setter('setName', string)]], Property.optional('name', number))

        then:
        thrown(NoSuchElementException)
        0 * _
    }

    def 'a method with one parameter counts: #reason'() {
        expect:
        Setters.takesOne(member.call(string)) == result

        where:
        reason             | member                                                                            | result
        'one parameter'    | { TypeUse it -> TestMembers.method('a', it, [TestMembers.parameter('x', it)]) }   | true
        'no parameter'     | { TypeUse it -> TestMembers.method('a', it) }                                     | false
        'two parameters'   | { TypeUse it -> TestMembers.method('a', it, [TestMembers.parameter('x', it), TestMembers.parameter('y', it)]) } | false
        'a static method'  | { TypeUse it -> TestMembers.method('a', it, [TestMembers.parameter('x', it)], [Modifier.STATIC]) } | false
        'a constructor'    | { TypeUse it -> TestMembers.constructor(it, [TestMembers.parameter('x', it)]) }   | false
    }

    def 'the setter of a type is the one that accepts exactly that type'() {
        def text = setter('setAge', string)
        def count = setter('setAge', number)

        expect:
        Setters.accepting([name: [text, count], other: [text]], Property.optional('name', number)).is(count)
    }

    def 'the property of #name with the prefix "#prefix" is #property'() {
        expect:
        Setters.property(name, prefix) == Optional.ofNullable(property)

        where:
        name       | prefix | property
        'name'     | ''     | 'name'
        'setName'  | 'set'  | 'name'
        'setURL'   | 'set'  | 'URL'
        'setX'     | 'set'  | 'x'
        'set'      | 'set'  | null
        'settle'   | 'set'  | null
        'getName'  | 'set'  | null
    }

    def 'a property is optional, has the type of the first setter and accepts those of the others'() {
        expect:
        Setters.propertyOf('age', [setter('setAge', string), setter('setAge', number)]) ==
                Property.optional('age', string).overloaded([number])
    }

    // No production code calls the constructor: the holder is a namespace.
    def 'the holder cannot be constructed'() {
        def constructor = Setters.declaredConstructors.first()
        constructor.accessible = true

        when:
        constructor.newInstance()

        then:
        def error = thrown(InvocationTargetException)
        0 * _

        expect:
        error.cause instanceof UnsupportedOperationException
    }

    private setter(final String name, final TypeUse accepted) {
        TestMembers.method(name, target, [TestMembers.parameter('value', accepted)])
    }
}
