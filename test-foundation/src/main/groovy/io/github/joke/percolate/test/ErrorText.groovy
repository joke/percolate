package io.github.joke.percolate.test

/**
 * The reason and the correction of an error, without the code, the chain, the routes and the locations. A spec that
 * asserts what an error says uses it, so that the layout of an error is asserted in one place only.
 */
class ErrorText {

    private static final String FIX = '| fix: '

    /** The headline without its code, then each correction, each as one sentence. Another message stays as it is. */
    static String summary(String message) {
        def lines = message.readLines()
        def headline = lines.first().replaceFirst(/^\[percolate:[a-z-]+\] /, '')
        def fixes = lines*.strip().findAll { it.startsWith(FIX) }.collect { it - FIX }
        ([headline] + fixes).join('. ')
    }
}
