package io.github.joke.percolate.test

import com.google.testing.compile.Compilation
import com.google.testing.compile.Compiler
import com.google.testing.compile.JavaFileObjects
import io.github.joke.percolate.processor.PercolateProcessor

import javax.annotation.processing.Processor
import javax.tools.JavaFileObject

/**
 * World-2 compile harness: runs the real {@link PercolateProcessor} over supplied sources and returns the
 * {@link Compilation}. Strategy-agnostic — it references no strategy module. Whichever strategies are on the
 * running test classpath are what the processor discovers via ServiceLoader — the real builtins in a strategy
 * module for the feature-e2e layer. Every e2e suite compiles through here rather than re-implementing the
 * {@code Compiler.javac().withProcessors(...)} boilerplate.
 */
final class PercolateCompiler {

    private PercolateCompiler() {}

    static Compilation compile(final JavaFileObject... sources) {
        compileWith([], sources)
    }

    static Compilation compileWith(final List<String> options, final JavaFileObject... sources) {
        Compiler.javac().withProcessors(new PercolateProcessor()).withOptions(options).compile(sources)
    }

    static Compilation compileAll(final List<JavaFileObject> sources) {
        compile(sources as JavaFileObject[])
    }

    /**
     * Compiles with a processor of its own class loader, which has the test class path without the jars whose names
     * start with one of {@code leftOut}. It is the processor path of a consumer who does not have these libraries there.
     * The compiled sources still see the complete class path.
     */
    static Compilation compileIsolated(final List<String> leftOut, final List<JavaFileObject> sources) {
        final def processor = processorPath(leftOut).loadClass(PercolateProcessor.name).getConstructor().newInstance()
        Compiler.javac().withProcessors(processor as Processor).compile(sources)
    }

    /** The class loader of {@link #compileIsolated}. It sees the JDK and the entries of its path only. */
    static URLClassLoader processorPath(final List<String> leftOut) {
        final def entries = System.getProperty('java.class.path').split(File.pathSeparator)
                .collect { String entry -> new File(entry) }
                .findAll { File entry -> !leftOut.any { String name -> entry.name.startsWith(name) } }
        new URLClassLoader(entries.collect { File entry -> entry.toURI().toURL() } as URL[], ClassLoader.platformClassLoader)
    }

    static JavaFileObject source(final String qualifiedName, final String... lines) {
        JavaFileObjects.forSourceLines(qualifiedName, lines)
    }
}
