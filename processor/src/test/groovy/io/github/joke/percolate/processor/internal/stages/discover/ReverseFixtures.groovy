package io.github.joke.percolate.processor.internal.stages.discover

import io.github.joke.percolate.processor.model.Bind
import io.github.joke.percolate.processor.model.Fill
import io.github.joke.percolate.processor.model.IgnoredPath
import io.github.joke.percolate.processor.model.MethodDirectives
import io.github.joke.percolate.processor.model.NamedMethod
import io.github.joke.percolate.processor.model.UnmappedLevels
import io.github.joke.percolate.spi.directive.DirectiveInput
import io.github.joke.percolate.spi.method.ResolvedMethod
import io.github.joke.percolate.spi.Subjects

/** Plain directives for the specs of the derivation. */
final class ReverseFixtures {

    private ReverseFixtures() {}

    static Bind bind(String target, String source = '') {
        new Bind(path(target), path(source), Subjects.none())
    }

    static Fill fill(String target, String source = '', String over = '') {
        new Fill(path(target), path(source), path(over), Subjects.none())
    }

    static IgnoredPath ignored(String target) {
        new IgnoredPath(path(target), Subjects.none())
    }

    static DirectiveInput input(String key, String value = 'v') {
        DirectiveInput.scalar(key, value, Subjects.none())
    }

    static List<String> path(String text) {
        text.empty ? [] : text.split('\\.') as List
    }

    static MethodDirectives directives(ResolvedMethod method, Map values = [:]) {
        new MethodDirectives(method, values.binds ?: [], values.inputs ?: [:], values.scope ?: [],
                values.ignored ?: [], (values.named ?: []).collectEntries { [(it): new NamedMethod('trim', Subjects.none())] },
                values.branches ?: [], values.fills ?: [], values.ignoredSources ?: [], UnmappedLevels.DEFAULTS)
    }
}
