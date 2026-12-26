package io.github.joke.percolate.test

import com.google.testing.compile.Compilation
import com.google.testing.compile.Compiler
import com.google.testing.compile.JavaFileObjects

import javax.tools.Diagnostic
import javax.tools.JavaFileObject
import java.util.regex.Pattern
import java.util.stream.BaseStream

/**
 * Compiles one small mapper with the real processor, runs one of its methods and gives the outcome as text.
 *
 * <p>Each declaration is one top-level type in the package {@code m}. The first declaration is the mapper. The runner
 * adds the imports and marks the package {@code @NullMarked}, so a declaration never names the generated class. A
 * declaration that starts with {@code package p;} goes into that package instead; the types of {@code m} import it.
 *
 * <p>A reactive value is written by what it emits: a {@code Flux} as a list, a {@code Mono} as {@code Mono[…]} or
 * {@code Mono.empty}.
 *
 * <p>The method that is run is one of the implementation, or a {@code default} method of the mapper.
 *
 * <p>The outcome is the text of the returned value, {@code throws <exception>}, {@link #REFUSED},
 * {@link #INVALID_CODE} or {@link #CRASH}. An error in the declarations or in the arguments is not an outcome: the
 * runner throws an {@link IllegalArgumentException} with the text of javac.
 */
class MapperRunner {

    static final String REFUSED = 'refused'
    static final String INVALID_CODE = 'invalid code'
    static final String CRASH = 'crash'

    private static final Pattern SECOND_PACKAGE = ~/^package (\w+);\s*/

    private static final String HEADER = '''
        |import io.github.joke.percolate.*;
        |import io.github.joke.percolate.Map;
        |import java.time.*;
        |import java.util.*;
        |import java.util.stream.*;
        |import org.jspecify.annotations.*;
        |'''.stripMargin()

    private static final String PROCESSOR_DIAGNOSTIC = 'compiler.err.proc.messager'

    private final Closure<Compilation> compiler

    MapperRunner() {
        this({ List<JavaFileObject> sources -> PercolateCompiler.compileAll(sources) })
    }

    /** A runner that compiles the mapper with {@code compiler}. */
    MapperRunner(Closure<Compilation> compiler) {
        this.compiler = compiler
    }

    String run(List<String> declarations, String method, String arguments) {
        def others = declarations.collect { packageOf(it) }.findAll { it != 'm' }.unique()
        def imports = others.collect { "import ${it}.*;\n" }.join()
        def sources = declarations.collect { declarationSource(it, imports) }
        (['m'] + others).each { sources << packageInfo(it) }
        sources << source('m.Arguments',
                "package m;${HEADER}${imports}final class Arguments { static Object[] values() { return new Object[] {${arguments}}; } }")
        rejectRowErrors(sources)
        outcome(sources, typeName(declarations.first()), method)
    }

    String packageOf(String declaration) {
        def match = declaration =~ SECOND_PACKAGE
        match.find() ? match.group(1) : 'm'
    }

    // The sources of a row must compile without percolate; javac hides some of their errors once a processor fails.
    void rejectRowErrors(List<JavaFileObject> sources) {
        def errors = Compiler.javac().withOptions('-proc:none').compile(sources).errors()
        if (errors) {
            throw new IllegalArgumentException("error in the row: ${errors*.getMessage(Locale.ROOT).join('; ')}")
        }
    }

    String outcome(List<JavaFileObject> sources, String mapper, String method) {
        def compilation
        try {
            compilation = compiler(sources)
        } catch (RuntimeException | StackOverflowError ignored) {
            return CRASH
        }
        def errors = compilation.errors()
        if (errors) {
            return failure(errors)
        }
        def loader = loader(compilation.generatedFiles())
        invoke(loader, "m.${mapper}Impl", method)
    }

    String failure(List<Diagnostic<? extends JavaFileObject>> errors) {
        def reported = errors.findAll { it.code == PROCESSOR_DIAGNOSTIC }
        // The text is the only sign of a crash. If the processor rewords it, change it here; MapperRunnerSpec fails then.
        if (reported.any { it.getMessage(Locale.ROOT).contains('code generation failed') }) {
            return CRASH
        }
        reported ? REFUSED : INVALID_CODE
    }

    String invoke(ClassLoader loader, String implementation, String method) {
        def values = accessible(loader.loadClass('m.Arguments').declaredMethods.find { it.name == 'values' })
                .invoke(null) as Object[]
        def type = loader.loadClass(implementation)
        // The methods of the implementation, then the default methods that it inherits from the mapper.
        def methods = type.declaredMethods.toList() + type.methods.toList()
        def target = methods.find { it.name == method && it.parameterCount == values.length && !it.bridge }
        if (target == null) {
            throw new IllegalArgumentException("error in the row: no method ${method} with ${values.length} parameters")
        }
        def constructor = type.declaredConstructors.find { it.parameterCount == 0 }
        constructor.accessible = true
        try {
            text(accessible(target).invoke(constructor.newInstance(), values))
        } catch (java.lang.reflect.InvocationTargetException e) {
            "throws ${e.cause.class.simpleName}"
        } catch (RuntimeException e) {
            // A reactive value fails only when it is read.
            "throws ${e.class.simpleName}"
        }
    }

    // Arrays and streams are written as lists, and sets are sorted, so that the text does not change between runs.
    String text(Object value) {
        if (value != null && value.getClass().array) {
            return text((0..<java.lang.reflect.Array.getLength(value)).collect { java.lang.reflect.Array.get(value, it) })
        }
        // The reactive types are recognised by their methods, so that the runner needs no dependency on their library.
        if (value != null && value.metaClass.respondsTo(value, 'blockOptional')) {
            def content = value.blockOptional()
            return content.present ? "Mono[${text(content.get())}]" : 'Mono.empty'
        }
        if (value != null && value.metaClass.respondsTo(value, 'collectList')) {
            return text(value.collectList().block())
        }
        switch (value) {
            case BaseStream:
                return text(value.iterator().toList())
            case Optional:
                return value.present ? "Optional[${text(value.get())}]" : 'Optional.empty'
            case Set:
                return "[${value.collect { text(it) }.sort().join(', ')}]"
            case Collection:
                return "[${value.collect { text(it) }.join(', ')}]"
            default:
                return String.valueOf(value)
        }
    }

    ClassLoader loader(List<JavaFileObject> generated) {
        def classes = generated.findAll { it.kind == JavaFileObject.Kind.CLASS }.collectEntries {
            [(className(it)): it.openInputStream().withStream { stream -> stream.readAllBytes() }]
        }
        new CompiledClassLoader(classes, Thread.currentThread().contextClassLoader)
    }

    String className(JavaFileObject file) {
        file.toUri().path.replaceFirst('^/CLASS_OUTPUT/', '').replaceFirst(/\.class$/, '').replace('/', '.')
    }

    String typeName(String declaration) {
        def match = declaration =~ /\b(?:class|interface|enum|record)\s+(\w+)/
        if (!match) {
            throw new IllegalArgumentException("error in the row: no type declared in '${declaration}'")
        }
        match.group(1)
    }

    private static JavaFileObject source(String qualifiedName, String text) {
        JavaFileObjects.forSourceString(qualifiedName, text)
    }

    private static java.lang.reflect.Method accessible(java.lang.reflect.Method method) {
        method.accessible = true
        method
    }

    private static JavaFileObject packageInfo(String name) {
        source("${name}.package-info", "@org.jspecify.annotations.NullMarked\npackage ${name};\n")
    }

    private JavaFileObject declarationSource(String declaration, String imports) {
        def name = packageOf(declaration)
        def body = declaration.replaceFirst(SECOND_PACKAGE, '')
        source("${name}.${typeName(body)}", "package ${name};${HEADER}${name == 'm' ? imports : ''}${body}")
    }

    private static final class CompiledClassLoader extends ClassLoader {

        private final Map<String, byte[]> classes

        private CompiledClassLoader(Map<String, byte[]> classes, ClassLoader parent) {
            super(parent)
            this.classes = classes
        }

        @Override
        protected Class<?> findClass(String name) throws ClassNotFoundException {
            def bytes = classes[name]
            if (bytes == null) {
                throw new ClassNotFoundException(name)
            }
            defineClass(name, bytes, 0, bytes.length)
        }
    }
}
