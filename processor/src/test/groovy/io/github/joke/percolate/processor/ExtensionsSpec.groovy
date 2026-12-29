package io.github.joke.percolate.processor

import io.github.joke.percolate.spi.Container
import io.github.joke.percolate.spi.Extension
import io.github.joke.percolate.spi.ResolveCtx
import io.github.joke.percolate.spi.TextForm
import io.github.joke.percolate.lib.javapoet.CodeBlock
import spock.lang.Specification
import spock.lang.Tag

import javax.lang.model.element.TypeElement
import javax.lang.model.type.TypeMirror

/** The one place that loads the extensions, and that says which roles each of them has. */
@Tag('unit')
class ExtensionsSpec extends Specification {

    Extensions extensions = Spy()

    def 'the extensions are loaded with one call, in the order of their class names'() {
        SpyStatic(ServiceLoader)
        ServiceLoader<Extension> loader = Mock()
        ServiceLoader.Provider<Extension> alpha = Mock()
        ServiceLoader.Provider<Extension> beta = Mock()
        Extension first = new Alpha()
        Extension second = new Beta()

        when:
        def loaded = new Extensions().load()

        then:
        1 * ServiceLoader.load(Extension, ProcessorModule.classLoader) >> loader
        1 * loader.stream() >> [beta, alpha].stream()
        (1.._) * alpha.type() >> Alpha
        (1.._) * beta.type() >> Beta
        1 * alpha.get() >> first
        1 * beta.get() >> second
        0 * _

        expect:
        loaded == [first, second]
    }

    def 'the extensions are loaded one time'() {
        when:
        def results = [extensions.all, extensions.all]

        then:
        1 * extensions.load() >> []
        2 * extensions.all
        0 * _

        expect:
        results[0].is(results[1])
    }

    def 'a role gives each extension that has it, also an inherited role'() {
        def plain = new Alpha()
        def form = new Form()
        def inherited = new InheritedForm()
        def both = new FormContainer()

        when:
        def forms = extensions.of(TextForm)
        def containers = extensions.of(Container)

        then:
        2 * extensions.all >> [plain, form, inherited, both]
        2 * extensions.of(_ as Class)
        0 * _

        expect:
        forms == [form, inherited, both]
        containers == [both]
        containers[0].is(forms[2])
    }

    static class Alpha implements Extension {}

    static class Beta implements Extension {}

    static class Form implements TextForm {
        @Override
        boolean matches(final TypeMirror type, final ResolveCtx ctx) {
            false
        }

        @Override
        Optional<CodeBlock> literal(final String text, final TypeMirror type, final ResolveCtx ctx) {
            Optional.empty()
        }
    }

    static class InheritedForm extends Form {}

    static class FormContainer extends Form implements Container {
        @Override
        boolean matches(final TypeMirror type, final ResolveCtx ctx) {
            false
        }

        @Override
        Optional<TypeElement> erasure(final ResolveCtx ctx) {
            Optional.empty()
        }
    }
}
