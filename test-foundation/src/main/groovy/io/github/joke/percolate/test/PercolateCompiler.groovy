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
        def processor = processorPath(leftOut).loadClass(PercolateProcessor.name).newInstance()
        Compiler.javac().withProcessors(processor as Processor).compile(sources)
    }

    /** The class loader of {@link #compileIsolated}. It sees the JDK and the entries of its path only. */
    static URLClassLoader processorPath(final List<String> leftOut) {
        def entries = System.getProperty('java.class.path').split(File.pathSeparator)
                .collect { String entry -> new File(entry) }
                .findAll { File entry -> !leftOut.any { String name -> entry.name.startsWith(name) } }
        new URLClassLoader(entries.collect { File entry -> entry.toURI().toURL() } as URL[], ClassLoader.platformClassLoader)
    }

    /**
     * Compiles the library without a processor and with options of its own, and then the sources against the class
     * files of the library. The library thus has the parameter names that these options give.
     */
    static Compilation compileAgainst(
            final List<String> libraryOptions, final List<JavaFileObject> library, final List<JavaFileObject> sources) {
        def classes = classFiles(Compiler.javac().withOptions(libraryOptions).compile(library))
        def classpath = System.getProperty('java.class.path').split(File.pathSeparator).collect { new File(it) }
        Compiler.javac().withProcessors(new PercolateProcessor()).withClasspath(classpath + classes).compile(sources)
    }

    /** A new directory with the class files of the compilation, which has to be a success. */
    static File classFiles(final Compilation compilation) {
        assert compilation.status() == Compilation.Status.SUCCESS
        def directory = File.createTempDir('percolate-library')
        compilation.generatedFiles().findAll { it.kind == JavaFileObject.Kind.CLASS }.each { file ->
            def target = new File(directory, file.toUri().path - '/CLASS_OUTPUT/')
            target.parentFile.mkdirs()
            target.bytes = file.openInputStream().bytes
        }
        directory
    }

    static JavaFileObject source(final String qualifiedName, final String... lines) {
        JavaFileObjects.forSourceLines(qualifiedName, lines)
    }
}
