package io.github.joke.percolate.matrix

import com.google.testing.compile.Compilation
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.test.MapperRunner
import io.github.joke.percolate.test.PercolateCompiler

import javax.tools.JavaFileObject

import static io.github.joke.percolate.test.ErrorText.summary
import static io.github.joke.percolate.test.MapperRunner.REFUSED

/**
 * Compiles the declarations of a row as {@link MapperRunner} does, for the rows that ask what the compiler says and
 * what percolate generates. Each declaration is one top-level type in the package {@code m}, and the first one is the
 * mapper with the name {@code TheMapper}.
 */
final class Compilations {

    static final String WARNING = 'warning'
    static final String SILENT = 'silent'

    private static final String HEADER = 'package m; import io.github.joke.percolate.*; ' +
            'import io.github.joke.percolate.Map; import java.util.*; import org.jspecify.annotations.*; '

    private Compilations() {}

    static Compilation compile(List<String> options, List<String> declarations) {
        def sources = declarations.collect { String declaration ->
            def name = (declaration =~ /\b(?:class|interface|enum|record)\s+(\w+)/)[0][1]
            JavaFileObjects.forSourceString("m.${name}", HEADER + declaration)
        }
        sources << JavaFileObjects.forSourceString(
                'm.package-info', '@org.jspecify.annotations.NullMarked\npackage m;\n')
        PercolateCompiler.compileWith(options + ['--release', '17'], sources as JavaFileObject[])
    }

    /** Refused, a warning, or no message. */
    static String outcome(Compilation compilation) {
        if (compilation.errors()) {
            return REFUSED
        }
        compilation.warnings() ? WARNING : SILENT
    }

    static String generated(Compilation compilation) {
        compilation.generatedSourceFile('m.TheMapperImpl').get().getCharContent(false).toString()
    }

    static List<String> errors(Compilation compilation) {
        compilation.errors().collect { summary(it.getMessage(Locale.ROOT)) }
    }

    static List<String> warnings(Compilation compilation) {
        compilation.warnings()*.getMessage(Locale.ROOT)
    }

    /** The outcome of the method {@code map} of the mapper. */
    static String run(List<String> declarations, String arguments) {
        new MapperRunner({ List<JavaFileObject> sources ->
            PercolateCompiler.compileWith(['--release', '17'], sources as JavaFileObject[])
        }).run(declarations, 'map', arguments)
    }
}
