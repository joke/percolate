package io.github.joke.percolate.builtins.test

import io.github.joke.percolate.spi.conversion.ConversionStep
import io.github.joke.percolate.spi.conversion.Rule

import java.util.function.Consumer
import java.util.stream.Stream

/** A step of a conversion as the rule that the engine gets, so that a spec can state what is in it. */
class Steps {

    static Object unwrap(final answer) {
        if (answer instanceof Optional) {
            return answer.map { unwrap(it) }
        }
        if (!(answer instanceof ConversionStep)) {
            return answer
        }
        Rule found = null
        answer.match({ found = it } as Consumer, {} as Consumer, {} as Consumer)
        found
    }

    static List of(final Stream answers) {
        answers.toList().collect { unwrap(it) }
    }
}
