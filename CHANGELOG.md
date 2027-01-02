# Changelog

## [2.0.0](https://github.com/joke/percolate/compare/v1.3.2...v2.0.0) (2027-01-02)


### ⚠ BREAKING CHANGES

* **spi:** MethodCandidate has the new field result. The constructor is MethodCandidate(method, receiver, parameters, result, unnamed). A strategy that read the result of a called method with ResolveCtx.typeUse uses candidate.getResult().
* **processor:** such a call by name is a compile error now. Declare the method in the type that inherits it. An extension that creates a MethodCandidate must give the new argument unnamed, Optional.empty() if a call can use the names.
* **processor:** a different @Ambient or @OnlyByName in the two declarations is a compile error now. Declare the method in the type that inherits it, or make the annotations equal.
* **processor:** two supertypes that declare one method with different marks for modifiability are a compile error. Declare the method in the mapper.
* **strategies-builtin:** the four readers have new qualified names. A META-INF/services file that names one of them must change.
* **spi:** most types of the SPI have a new package. The service of the extensions is still io.github.joke.percolate.spi.Extension.
* **strategies-builtin:** each built-in extension has a new name, which an error shows.
* **spi:** io.github.joke.percolate.spi.SwitchStyle is no part of the SPI.
* **strategies-builtin:** with the level ERROR for the source, percolate can now report that nothing reads a method such as String isOpen(). Read it with @Map, or leave it out with @Ignore.
* **processor:** compare source paths by the members that they read
* **spi:** state the member that a read reads
* **spi:** remove the questions about types with a TypeMirror
* **spi:** ask CallableMethods.producing with a TypeUse
* **spi:** give the type variables of a member as TypeUse
* **spi:** give the primitive type of a kind as a TypeUse
* **spi:** give a TextForm the type as a TypeUse
* **spi:** ask the questions about types with a TypeUse
* **spi:** compare subtypes in the engine and remove the unused type questions
* **spi:** rename the comparison without the nullness to isAssignableType
* **spi:** add @OnlyByName for a method that is not found by its types
* **spi:** let readers declare the parameters of each callable method
* **spi:** give one text form of a type and refuse two in the engine
* **processor:** exclude each conversion for a pair with a method of the author
* **spi:** OperationCodegen, BodyCodegen, ScopeCodegen, EntryCodegen, BranchCodegen and their contexts are removed, as are the factories Rule.statements, mapping, entries and branching. The names of the premises of a rule must be different, and Premise.branch takes a name. The migration page shows each form before and after.
* explain each role of an extension
* **spi:** a reader implements readMethod.
* **spi:** ExpansionStrategy and the base class Conversion are removed. A conversion implements Conversion and gives ConversionStep, Refusal or Decline. Each other strategy for rules implements RuleStrategy.
* **spi:** a form of construction implements Construction and answers constructions. ExpansionStrategy no longer has shapes.
* **spi:** Accessor is an interface with accessors and segments, and Accessor.Step is replaced by Read. ExpansionStrategy no longer reads segments.
* **spi:** Presence.acceptsNull() replaces contentNullness() and gives a boolean.
* **spi:** the service NonNullContent is removed. The content of a presence type is never null, and that of a sequence is not if acceptsNullElements is false.
* **spi:** Container.typeName() replaces matches and erasure. An array states Container.ARRAY.
* register an extension with @AutoService(Extension.class). A registration for ExpansionStrategy, Container, TextForm or DirectiveReader has no effect.
* **processor:** Accessor has no methods for a null-safe access, and each accessor gets the type of a present parent.
* an @Ambient key that is an unknown name is an error. Compile the class with -parameters, or write the key in @Ambient.
* explain errors in the manual and keep fix proposals of a missing conversion
* Refusal separates its reason from its correction, Answer has the third kind Decline, and Property and Read carry a subject.
* If a type of a mapping already has an annotation with one of the names Unmodifiable, Unmutable, Immutable or UnmodifiableView at a list, set, collection or map, the result now refuses each change. Code that changes such a result throws UnsupportedOperationException. Remove the annotation from the target to get a collection that can be changed.
* a Map that became a different Map only through a chain of two or more methods of the mapper is now mapped entry by entry, and the chain is not called. To keep the chain, write one method for the two map types that calls both.
* LiteralCoercion no longer exists. A strategy asks ResolveCtx.textFormsOf(type) and calls literal of the form.
* a mapping between a String and a number, an enum, a UUID, a URI or a Locale that failed to compile now compiles, also where a method of the mapper cannot be used because of its nullness or its modifiers.
* **spi:** LiteralCoercion is removed, and ResolveCtx has the abstract method textForms(). A constant or defaultValue for one of the new types is no longer given to a method of the mapper.
* DirectiveSink has the new abstract method bindAll. A class that implements this interface must add it.
* @Map, @MapEnum, @MapSubtype, @Unset or an annotation of a third-party reader on a method of the mapper with a body is a compile error. Remove the annotation, or declare the method without a body.
* DirectiveSink has the new abstract method branch(DirectiveInput). A class that implements this interface must add it.
* CallableMethods has a second abstract method, named(String), and DirectiveSink has a new method, using(...). Only a class that implements one of these interfaces must change.
* an unknown value of a compiler option is a compile error; a defaultValue of an Optional or Mono target is applied; a method with a checked exception that the generated code cannot throw is refused; the generated class of a nested mapper has the names of its outer classes.
* give an empty presence target its defaultValue, and keep Optional content in a Mono
* refuse an invalid format, zone or option value, and let a strategy declare its options
* name the class of a nested mapper after its outer classes
* with reactor-blocking, a Mono<T> for a non-null T needs a @Nullable or Optional target, or a defaultValue, because block() gives null for an empty Mono. A Flux from a collection or an array now reads the source and converts the elements for each subscription.
* give the type variables of a member in the member query
* use no member with a type that the mapper cannot write
* ResolveCtx.membersOf, superclassOf, isField, isMethod, isConstructor, isPrivate and isStatic are replaced by members(TypeUse) and everyMember(TypeUse). Accessor.accessor takes a TypeUse, segment takes a Member and Step holds a TypeUse. Shape.rule takes the supplied properties.
* a property without @Map or @Unset is an error; a class with a builder is built with its builder; percolate.construction.preference is removed; Goal.members() is removed from the SPI; error messages start with the method.
* **processor:** a @Nullable target calls a method with a non-null result for exactly its source type, where it kept null or used the value before.
* ResolveCtx.isIterable and ResolveCtx.typeArgumentCount are removed.
* a sequence is always mapped element by element and is never flattened or reduced to one value; a value that can be absent is refused for a non-null sequence; a method for equal types is not called; a built-in chain does not pass through a String or a container; a defaultValue applies after the conversion. For strategy authors, a rule states its kind, and Container is now Sequence or Presence.
* the strategy SPI is new. ExpansionStrategy.expand and descend are replaced by rules(Goal, ResolveCtx) and reads(TypeUse, String, ResolveCtx). OperationSpec, Port, PortType, Offer, ChildScopeSpec, ProduceDemand, DescendDemand, Constraint, DirectiveSink.constrain, Containers and TypeProbe are removed. The page for strategy authors has a migration section.
* remove the type probe and containers forwarders from the SPI
* the strategy SPI is replaced. A strategy implements `rules(Goal, ResolveCtx)` and `reads(TypeUse, String, ResolveCtx)`.
* percolate copies each List, Set, Collection, Map and array instead of passing on the container of the source. These mappings are new compile errors: an element that can be null for an element that is not nullable, type arguments with a different nullness for a type that percolate cannot convert, and the flattening of inner containers that can be null. A conversion method with a general parameter accepts each subtype. For authors of strategies: TypeUse replaces each pair of a type and a nullness, ResolveCtx.typeUse replaces nullnessOf and elementNullness, ProduceDemand.source() gives a TypeUse instead of a DeclaredSource, ResolveCtx.arrayComponent is removed, and Container.collect gets the demanded type.
* a conversion method with a general parameter such as Object now accepts each source, also an Optional. Add a method with a more specific parameter to keep the old route.
* apply the rules for null to each element
* **strategies:** copy each container instead of assigning the source
* **spi:** declare types whose content is never null
* **spi:** ProduceDemand, DescendDemand, Port, OperationSpec, ChildScopeSpec, PortType, Container and SourceProjection use TypeUse. DeclaredSource, nullnessOf and elementNullness no longer exist.
* Nullability.UNKNOWN and Nullability.join are removed from the SPI. nullnessOf and elementNullness give NULLABLE or NON_NULL. The option percolate.nullable.annotations is renamed to percolate.nullness.annotations.nullable. These mappings are a compile error now:
    - a @Nullable value, or a path with a @Nullable step, for a target without
      null marking
    - an Optional<T> for a T without null marking, also as the argument of a
      conversion method, and a List<Optional<T>> for a List<T>
    - a conversion method with a @Nullable result for a target or an element
      without null marking
    - a value with an additional "nullable" annotation that is permitted only
      on methods, fields and parameters, for a non-null target
    - a compiled class with hidden annotations on JDK 17 or 21; add
      -XDaddTypeAnnotationsToSymbol=true
* **spi:** remove the unknown nullness
* **processor:** let percolate.nullness.default decide unspecified nullness
* **processor:** read non-null annotations and member annotations
* **processor:** rename the nullable annotations option and add a non-null one
* a @Nullable value, a path with a @Nullable step, or a conversion with a @Nullable result is a compile error for a target that is not @Nullable. Declare a defaultValue, make the target @Nullable, or add a method that accepts null. an Optional<T> is a compile error for a non-null T, for a collection of T and for a Flux of T. Add a method with an Optional parameter. a collection or a Flux of Optional<T> is a compile error for a collection or a Flux of non-null T. Add a method that leaves out the empty elements. a conversion with a @Nullable result is a compile error for non-null elements. Before, the null results were left out. a conversion with a @Nullable result, or a Stream, is a compile error for a Flux with @Nullable elements. in code without null marking, an empty Optional gives null for a value and for an element of a collection. ProduceDemand.bindingName() is replaced by declaredTarget(), Container.unwrap() gives a UnarySnippet, and UnwrapSnippet is removed.
* two conversions with the same cost are a compile error. Before, the method that was declared first won. Remove one of them, or add a method that does the whole conversion in one step. ExpansionStrategy.priority() is removed. State a preference with the weight of the OperationSpec. the constants in Weights have new values. One step weighs 1000, and TIE_BREAK separates routes with the same steps. a format for an Instant uses a DateTimeFormatter. A pattern without a time no longer parses an Instant.
* a method with two or more parameters without @Ambient must name the source of its return value with @Map(source = "…"). Before, the first parameter with a matching type was used.
* a mapper throws a NullPointerException when a @Nullable conversion result is null and the target is non-null without a default. A list, set or Flux of non-null elements leaves out null results and can be shorter than its source. ProduceDemand has the new method elementNullness, and the engine refuses a NULLABLE result of a strategy for a NON_NULL demand.
* **processor:** a mapper whose only plan is an endless recursion no longer compiles.
* **processor:** a mapper whose declared source cannot be converted to the target type no longer compiles. Before, it could use a different source of the same type.
* MethodCandidate carries a ResolvedMethod instead of an ExecutableElement, and the call target of an OperationSpec is the MethodCandidate. In a strategy, use candidate.getMethod().getMethod() for the element, or the resolved types, and pass the candidate to OperationSpec.callOf.

### Features

* add levels for unmapped properties ([2e89b61](https://github.com/joke/percolate/commit/2e89b6152170b95aed6a2f438cbd49121c78408b))
* add over to @MapAll and to DirectiveSink.bindAll ([ae77bc8](https://github.com/joke/percolate/commit/ae77bc8592edb10d4f06c0019bb10beb0f048dcb))
* add the rule of branches and its premises ([12d61d5](https://github.com/joke/percolate/commit/12d61d5e0e0f7b4b8e3be4df4e1bcfb3829eebc2))
* align nullness with JSpecify ([03d45cd](https://github.com/joke/percolate/commit/03d45cd06c4dedb71986357b92d22b421eb6867d))
* apply the rules for null to each element ([af8b863](https://github.com/joke/percolate/commit/af8b863869b99d1ac4454cbd67b1bb018d0b4f5b))
* associate the source of a return value by name ([0c0d7f0](https://github.com/joke/percolate/commit/0c0d7f0d3bba39debbfc778c36ab9ff0751a3ff3))
* call a method with several parameters by their names ([19172a9](https://github.com/joke/percolate/commit/19172a9a035f37862216d26f67e22d0fb62f828f))
* check that no value of a patch is lost ([c76170b](https://github.com/joke/percolate/commit/c76170b9e6ce1e24c8e18ddb32baabd5bf0659fe))
* complete the rules for null, copies and subtypes for 2.0.0 ([fc5a6eb](https://github.com/joke/percolate/commit/fc5a6eb80ab42996479082af554cad5a3800977a))
* convert numbers to BigInteger and BigDecimal ([a04bbfa](https://github.com/joke/percolate/commit/a04bbfa81803da8382e7916d8ebe48cc7a5252d5))
* convert simple types to and from String without a declaration ([f933102](https://github.com/joke/percolate/commit/f93310216e4f9c49e43940e07f7294dec4bb72f0))
* create modifiable lists and sets ([31179d1](https://github.com/joke/percolate/commit/31179d13e35961d649d8e72c8f33b612acbedb02))
* decide the structure of a mapping by the types ([296d276](https://github.com/joke/percolate/commit/296d2761fdc43357bf7396ef54d051e35cb18c2d))
* declare branches for subtypes with @MapSubtype ([292aea3](https://github.com/joke/percolate/commit/292aea30c20a0131370ff5d96f0fafd9bfb53b92))
* derive a method with @Reverse from the opposite method ([b538a77](https://github.com/joke/percolate/commit/b538a7773555dfae45c1e11b2e2de574c13216d1))
* document the conversions of texts and numbers ([f4ee633](https://github.com/joke/percolate/commit/f4ee633c064a58171db30604c27377c7866d28a4))
* explain errors in the manual and keep fix proposals of a missing conversion ([e02227d](https://github.com/joke/percolate/commit/e02227dd01c023094f39e008fba845ef7b9ec19c))
* give a marked target an unmodifiable collection ([baa2b49](https://github.com/joke/percolate/commit/baa2b49771ff41fca73db16e0e0417bcd72e91bc))
* honour annotations for unmodifiable collections ([0f9e197](https://github.com/joke/percolate/commit/0f9e197268680a42bba7e6d62fb080e72fb6aeb0))
* lay the source of a @MapAll over a second object ([c97618b](https://github.com/joke/percolate/commit/c97618b38ab54b9d61b164337e093634c7bcc9ea))
* let a mapper use other mappers and helper classes ([e3eeeec](https://github.com/joke/percolate/commit/e3eeeec6cab1fcd90768f3d248cb0fa57d16c0d5))
* let only the cost select a conversion ([f415901](https://github.com/joke/percolate/commit/f415901abb99a6b929acb4b4cc8ba17a4313048c))
* map a Map entry by entry ([cef8c42](https://github.com/joke/percolate/commit/cef8c42ffd76de119dce2bb6718b3e2f066b8527))
* map all properties with equal names with @MapAll ([cdabe79](https://github.com/joke/percolate/commit/cdabe79467cada41b77101b41571a26085ac60ed))
* name a method that the generated class cannot call if a conversion is missing ([f1cc828](https://github.com/joke/percolate/commit/f1cc8287b915d33c7306894171fc7cfaaec6abb4))
* name the conversion method of a binding with @Map(using) ([bcec627](https://github.com/joke/percolate/commit/bcec62776e4a4898bacd0b2590db961cd5c987e9))
* name the parameters that a call by name cannot get ([824b5d2](https://github.com/joke/percolate/commit/824b5d29d97a8f2ead0db57d5b214875976a75a8))
* **processor:** add component models for dependency injection ([d1d11a4](https://github.com/joke/percolate/commit/d1d11a435a611d9a0f44e15e0d4d6f2b6a688398))
* **processor:** call a method with a non-null result for a @Nullable target ([00ad735](https://github.com/joke/percolate/commit/00ad735ed6e5b332e61e26a4e6188701769c08a7))
* **processor:** check each extension and option before the first mapper ([db70ecc](https://github.com/joke/percolate/commit/db70ecc7f3a8c6aaf48c8d2b446c4ef2797dc1f6))
* **processor:** exclude each conversion for a pair with a method of the author ([000854e](https://github.com/joke/percolate/commit/000854e3cd8c4a43ddc126f713b438c713133892))
* **processor:** find the type annotations that the compiler hides ([182bd81](https://github.com/joke/percolate/commit/182bd81c92240cbe67277824e5a3b46de82d22ab))
* **processor:** let a diagnostic name related locations as notes ([188a6cc](https://github.com/joke/percolate/commit/188a6ccbc4d23a7cd14dfa72ba619932498b0959))
* **processor:** let percolate.nullness.default decide unspecified nullness ([1bac824](https://github.com/joke/percolate/commit/1bac824f35d1ade5791123736160492d43c1f61e))
* **processor:** name a key or a value in the errors of a map ([fbb73dd](https://github.com/joke/percolate/commit/fbb73ddfa3a83c499f36bd8b70e76ae7d00667df))
* **processor:** name each extension that throws, not only strategies ([7c4c31b](https://github.com/joke/percolate/commit/7c4c31b9f3a43d02d421d03b44e30bcda16cf641))
* **processor:** name no annotation for equal names from two objects ([49b00f6](https://github.com/joke/percolate/commit/49b00f6095e8d4357a71c7b2c292851708b27a74))
* **processor:** read non-null annotations and member annotations ([12abef5](https://github.com/joke/percolate/commit/12abef56f411daacb76625f0ad17e6be35cadc92))
* **processor:** read what a branch becomes in a reverse ([4046d01](https://github.com/joke/percolate/commit/4046d01d2e0eeb065dc169f3a5b2d7683a07ca52))
* **processor:** record the classes whose nullness the expansion reads ([2d93f1b](https://github.com/joke/percolate/commit/2d93f1bc1d69c2235288be025418513306312114))
* **processor:** rename the nullable annotations option and add a non-null one ([f86c63c](https://github.com/joke/percolate/commit/f86c63c0e35a3a45471b9e9037607517261b8679))
* **processor:** render a step with a key and a value, and report the warnings of a plan ([73ad997](https://github.com/joke/percolate/commit/73ad997c97210f5cb22dfdf0b7b1a94ce28c0244))
* **processor:** report a reader that throws, and stop its mapper ([e759936](https://github.com/joke/percolate/commit/e7599369944b93d47e14d52aa618fa09dd1b688c))
* **processor:** report compiled classes whose annotations are hidden ([1f01068](https://github.com/joke/percolate/commit/1f010687c765ffc2d24990ccc6ba1666060f3f68))
* read the marks for modifiability of a type ([7495a6e](https://github.com/joke/percolate/commit/7495a6e0b1593e1066a5dba54dba26a8b3af9aa4))
* refuse mapping annotations on methods with a body ([dc0ac31](https://github.com/joke/percolate/commit/dc0ac315eb7128a287399b7ed57ff8691478fb95))
* register each extension for the one service Extension ([be57f07](https://github.com/joke/percolate/commit/be57f072eea7d756b5479d0365cf66073b3c737b))
* replace @Unset with @Ignore for targets and sources ([f31e567](https://github.com/joke/percolate/commit/f31e5674fed1641b7a334155f4c2d391ce7354ac))
* report a method without a plan as a chain to its gap ([e98ed34](https://github.com/joke/percolate/commit/e98ed34ad87107a0316181afa0336e1d2b3b5b36))
* report a null contradiction instead of a check that throws ([f1db530](https://github.com/joke/percolate/commit/f1db53005f17f19a24d5af741cb155bf5a04ad9b))
* report each branch that has no plan ([5cfdf1e](https://github.com/joke/percolate/commit/5cfdf1e68733d0fda3182d4035864c8bb1b7b3f5))
* report source properties that nothing reads ([69d0699](https://github.com/joke/percolate/commit/69d06996d52e516f2ca31af35edf4ae95a8fea1f))
* report unset properties of a target with their level ([0c25f15](https://github.com/joke/percolate/commit/0c25f150e3fe478294572ba215b1c847ce060c0e))
* resolve names before the search and let the class decide how it is built ([725908a](https://github.com/joke/percolate/commit/725908a01c6adb6f579c971dc8bd4dc5c2fc7347))
* resolve the signatures of methods from generic base types ([fc6d9a8](https://github.com/joke/percolate/commit/fc6d9a8953d778339962127a4d568ab9a7fa608e))
* select the mapping by the subtype of the source ([647c431](https://github.com/joke/percolate/commit/647c431d7d18017eca5cb2ea57d18301c257e7a1))
* select the overload for a call by name as Java does ([1ba772d](https://github.com/joke/percolate/commit/1ba772de086c166c7afb56ee41a9657ffa613ccb))
* **spi:** a step can convert a key and a value, and a rule can have a warning ([0abce31](https://github.com/joke/percolate/commit/0abce31299d6bad294474a69b3e4a530d0e93f50))
* **spi:** add @OnlyByName for a method that is not found by its types ([2ff37b0](https://github.com/joke/percolate/commit/2ff37b0465b4e7c62141c8796a48e1d2fdb41092))
* **spi:** add the answers of a conversion ([c4ba070](https://github.com/joke/percolate/commit/c4ba07052d4324464b128e97b0dff12bbe361e4d))
* **spi:** add the role TextForm and what text conversions need ([c56bac8](https://github.com/joke/percolate/commit/c56bac882549aa2540a4d06377cec7e194133783))
* **spi:** ask CallableMethods.producing with a TypeUse ([a7bc0d9](https://github.com/joke/percolate/commit/a7bc0d9a5418388d294050a45615f8c708406060))
* **spi:** ask the questions about types with a TypeUse ([7fa2b1e](https://github.com/joke/percolate/commit/7fa2b1efbcd0617d7134b7cdcff50e125397a666))
* **spi:** declare types whose content is never null ([53d7c81](https://github.com/joke/percolate/commit/53d7c818eebb88685f6b3353c06b1c5f5caef9bc))
* **spi:** derive the content that is never null from the containers ([d3af797](https://github.com/joke/percolate/commit/d3af797bcf7ab3c6ab79e429df12b10642841932))
* **spi:** give a TextForm the type as a TypeUse ([7e6e9bd](https://github.com/joke/percolate/commit/7e6e9bd9db7e1c67dcf97a9460e0132230590c99))
* **spi:** give one text form of a type and refuse two in the engine ([ab04d4b](https://github.com/joke/percolate/commit/ab04d4b50a710017d540e23b708bd0ce03ce95ec))
* **spi:** give the literals of constant and defaultValue through TextForm ([4ee805b](https://github.com/joke/percolate/commit/4ee805bc5a65dc57c33a3adc379f83a6ce706e30))
* **spi:** give the primitive type of a kind as a TypeUse ([029f99e](https://github.com/joke/percolate/commit/029f99edba81fc8079ac08b6d2d4d1860102a455))
* **spi:** give the result of a called method in MethodCandidate ([931aea2](https://github.com/joke/percolate/commit/931aea291c69ca8a2e32b3088b867d680b04c1d6))
* **spi:** give the type variables of a member as TypeUse ([6e58875](https://github.com/joke/percolate/commit/6e588759e7ca8975518b5ef7e7585414f61e8364))
* **spi:** let a form of construction say why a type does not have it ([d98c1c9](https://github.com/joke/percolate/commit/d98c1c93e23dfa453ebabbbbacfb5cf7108ff952))
* **spi:** let readers declare the parameters of each callable method ([65faf18](https://github.com/joke/percolate/commit/65faf18a0f1b3e7cdca556071b247362a92a71e7))
* **spi:** make Accessor a role of its own ([1abe51c](https://github.com/joke/percolate/commit/1abe51c7683030fa81da1476fbecb96f1ce6719a))
* **spi:** make Construction a role of its own ([d8ca610](https://github.com/joke/percolate/commit/d8ca61003827c3442ecc8c2a317acd5171100fbc))
* **spi:** remove the questions about types with a TypeMirror ([18e7e29](https://github.com/joke/percolate/commit/18e7e29ff956273dd81d99e5078616437b3757da))
* **spi:** remove the unknown nullness ([267d69b](https://github.com/joke/percolate/commit/267d69bee2bac7c7047f9b5c7162fd35abce1b1c))
* **spi:** rename DirectiveReader.read to readMethod ([432766e](https://github.com/joke/percolate/commit/432766ed5446ef69c0b1acb3cabf303ec73ad5f9))
* **spi:** split ExpansionStrategy into Conversion and RuleStrategy ([88ce78a](https://github.com/joke/percolate/commit/88ce78a75ee508aedb80b280ed03c872aef9a38a))
* **spi:** state the member that a read reads ([9ac8e43](https://github.com/joke/percolate/commit/9ac8e43419026ddb21fdfa83baa6a14bdc29063b))
* **spi:** state the type name of a container ([9d7a10f](https://github.com/joke/percolate/commit/9d7a10f478ffb63cc298fdcc05903153822e3153))
* **strategies:** copy each container instead of assigning the source ([07677c7](https://github.com/joke/percolate/commit/07677c730a97b14beec588f52e3a742d6f3f5ba2))
* **strategies:** map a map entry by entry, into the class that the target selects ([10c3551](https://github.com/joke/percolate/commit/10c355141251a859d35fd661f0dfc7709dddb1b9))
* use a subtype where its supertype is needed ([d872029](https://github.com/joke/percolate/commit/d872029054151b9c637b5d0c120362cb97abf1b4))
* use each accessor of a source path as a possible source ([0c93658](https://github.com/joke/percolate/commit/0c93658c6251e5a027f629b833e22802b342e0d6))


### Bug Fixes

* **architecture-tests:** apply the rule for the SPI to its subpackages ([f84e3c6](https://github.com/joke/percolate/commit/f84e3c6b7c934f34b9d706160031a2dd8edf4701))
* ask for each property of a class and for nothing else ([591ae7c](https://github.com/joke/percolate/commit/591ae7c27db2caaf18a83d8613964404ea052b0d))
* choose an inherited declaration that satisfies the other ones ([0870424](https://github.com/joke/percolate/commit/08704248aed28d1dc41aa67d7fd088d60592cbc8))
* close the findings of the verification of the extension roles ([45c2d1d](https://github.com/joke/percolate/commit/45c2d1dd4e195469c9e7917cfb3589e64c2cd83d))
* complete the remaining fixes of the 2.0.0 review ([4317727](https://github.com/joke/percolate/commit/431772754c56ddd6bfe085321ee0286f95183320))
* convert java.sql dates and times without an exception ([01f01ec](https://github.com/joke/percolate/commit/01f01ec844f89768953dd76bdd0a3bf1c49f180a))
* correct the advice for a call by name ([31721e1](https://github.com/joke/percolate/commit/31721e1dd4042c4fd87f7ea367c706b87a42417c))
* correct what the check of the source reads and asks for ([47b86c8](https://github.com/joke/percolate/commit/47b86c89a525974bd6bf1d367a2138c25be4bf45))
* explain a taken mapper class name ([3c24989](https://github.com/joke/percolate/commit/3c24989ef5282474132ad2bf6d993a77026cd1f2))
* format a Timestamp with one formatter step ([7b0bf27](https://github.com/joke/percolate/commit/7b0bf27a9c52b2378bf1ff0535d91adff0e7f3cc))
* generate correct code for an array as an element ([ab682ec](https://github.com/joke/percolate/commit/ab682ec32c84761c1d653ee5ed0d13b681431f06))
* give a copy inside of a container its declared type ([be5dace](https://github.com/joke/percolate/commit/be5dace405dcf2a2ea21574ba0769b6afb218a9b))
* give an empty presence target its defaultValue, and keep Optional content in a Mono ([0ef705e](https://github.com/joke/percolate/commit/0ef705edfe42dccce70b196bcbd7510ee9e1eacd))
* give each part and sorted map what its mark asks for ([d069339](https://github.com/joke/percolate/commit/d0693391315b4b30842882fe32f54552543faaea))
* give one clear error for each wrong @MapAll declaration ([274c468](https://github.com/joke/percolate/commit/274c468f28b517e91dc634a482030afed2f38608))
* give valid code for an Optional of a Mono that feeds a Mono ([61dfa5f](https://github.com/joke/percolate/commit/61dfa5f824e6b24b6ac3dfcd9389a03f61f26ea4))
* guard nullable results of conversion methods ([034fd57](https://github.com/joke/percolate/commit/034fd57866d7778eb16c9afb6a280d5cc5d727af))
* implement a method that two super-interfaces declare once ([174c95a](https://github.com/joke/percolate/commit/174c95ae3137606cdccafe062b720b570176de5f))
* keep the declared type of copies in lambdas and var locals ([fca4af8](https://github.com/joke/percolate/commit/fca4af859d3ecd4194a39d257ab92e81b629771c))
* keep the error of a method for the pair, and convert only numbers to big numbers ([be54eef](https://github.com/joke/percolate/commit/be54eef7da97c60e6561302919b8b24b16856097))
* keep varargs in the generated override ([7206ae0](https://github.com/joke/percolate/commit/7206ae05535dc88b4ae3193259a575aef88fc5df))
* let a source path name an @Ambient parameter ([fbb697c](https://github.com/joke/percolate/commit/fbb697cb2c932c56952f5774ab4f58296b8efa7c))
* load the processor on JDK 11 to 16 ([716f479](https://github.com/joke/percolate/commit/716f479452b8d6b5cc80ba6d15c2c3803e0e6fa4))
* make the reactive mappings correct for each subscription and each absent value ([68da455](https://github.com/joke/percolate/commit/68da4555fc06a94c5dccb3b41b503b86913e6da6))
* map Flux, Mono and nullable containers as the structure rule says ([15b3dc1](https://github.com/joke/percolate/commit/15b3dc1aae71b3bd6b64c50718aebaa47bb4888a))
* name each gap, its place and its declarations in an error ([c902f71](https://github.com/joke/percolate/commit/c902f7191cb709ec8e4b11bc7387a5de53b7f5b7))
* name the class of a nested mapper after its outer classes ([c4d2449](https://github.com/joke/percolate/commit/c4d2449e087689afd7313103b8957619b8ec8d24))
* **processor:** bind a target only to its declared source ([188f777](https://github.com/joke/percolate/commit/188f777601263330a42975eb5016dc02637d92d8))
* **processor:** close the findings of the verification of compare-reverse-statements ([8a8c8ff](https://github.com/joke/percolate/commit/8a8c8ffee4bade6da50dc809a143b702894eebc0))
* **processor:** close the findings of the verification of narrow-type-seam ([bd07eb8](https://github.com/joke/percolate/commit/bd07eb81a41839b0a98e2cba82436a15374f4b4c))
* **processor:** close the findings of the verification of reverse-branches-and-fills ([cf183af](https://github.com/joke/percolate/commit/cf183af040c55a84e8eab8a8f50eeb77ef8fba9a))
* **processor:** compare source paths by the members that they read ([9723b20](https://github.com/joke/percolate/commit/9723b200e2c0fefdbe2f2eba4fb1e9809ebf1606))
* **processor:** compare the marks of a result with the bound of a wildcard ([048321f](https://github.com/joke/percolate/commit/048321f63f5ff1686d8bc3a1d7d6ed36f8c38975))
* **processor:** compare what an option or a branch becomes in a reverse ([41b49a6](https://github.com/joke/percolate/commit/41b49a68638f51b42cec4583ca27d002f5bc8f73))
* **processor:** count a mark of a parameter only if all declarations have it ([2a137be](https://github.com/joke/percolate/commit/2a137be0715eec5e7be05e81ac5e76e530c5512a))
* **processor:** count the types of supertypes in the depth limit of the search ([a6abe9c](https://github.com/joke/percolate/commit/a6abe9c5e46da2031ba43a623979dc1d93859d09))
* **processor:** do not lose a mapper whose name two modules have ([7d1e758](https://github.com/joke/percolate/commit/7d1e758689d4e2a3cbeb6701899deced59fc070e))
* **processor:** expand the elements of a container only if it can be opened ([7cb0d25](https://github.com/joke/percolate/commit/7cb0d25c0e2fe93eac1c6a54a56644150f38bca4))
* **processor:** explain why statements cannot stand below the root ([9a8c454](https://github.com/joke/percolate/commit/9a8c45415af6201a72953ad65b2016c1e9baa6c6))
* **processor:** generate the mappers only after Lombok is done ([b010370](https://github.com/joke/percolate/commit/b01037037069cf49557db1e2ec5dd7498b8623e9))
* **processor:** give each candidate the parameter types of its own container ([cd2356b](https://github.com/joke/percolate/commit/cd2356badbc3719299857f211f13bfd3b31d32be))
* **processor:** give the content of a wrapper in a lambda its declared type ([af3baa1](https://github.com/joke/percolate/commit/af3baa1bcde46eaaac6f7e2673eb2e08d1815dcf))
* **processor:** know if the processor of Lombok runs ([7e00615](https://github.com/joke/percolate/commit/7e00615f34ac84531805f68f3b7d0af20969ef84))
* **processor:** name the mapper as the originating element of its implementation ([eaca7b8](https://github.com/joke/percolate/commit/eaca7b8579f2b56da4015c3c8dd86d40364d133f))
* **processor:** propose @OnlyByName also after an excluded chain ([403e420](https://github.com/joke/percolate/commit/403e4207bcfd13d7d95c74da4de6743a14b1b892))
* **processor:** read a use with a wildcard again for each question ([dee10d0](https://github.com/joke/percolate/commit/dee10d098ffab3b432b3e0b0dc05aba98e10cf9e))
* **processor:** read an absent object in a path only in one place ([9e61f53](https://github.com/joke/percolate/commit/9e61f539c2c38755657a1c567829feb1330277f1))
* **processor:** refuse a call by name of a method with different parameter names ([c52f257](https://github.com/joke/percolate/commit/c52f2571367a3700a204db1af6d9e8fa5caf000a))
* **processor:** refuse different annotations at a called method with two declarations ([9559007](https://github.com/joke/percolate/commit/95590076abea17fa68b65fb750260092b069075f))
* **processor:** refuse different marks for modifiability in two supertypes ([e20ebde](https://github.com/joke/percolate/commit/e20ebde9cdb091cd1305a6fdd55adf5823c178dd))
* **processor:** refuse self-calls that never end ([b6abadf](https://github.com/joke/percolate/commit/b6abadfb27492081ac139674e2634589f4db593d))
* **processor:** run each mapper at the end of a round ([5be5ec1](https://github.com/joke/percolate/commit/5be5ec1d130a40d48939bbb9c0fd249e07dad6d5))
* **processor:** treat an empty helpers.visibility value as private ([f1c7886](https://github.com/joke/percolate/commit/f1c78869dd61cb84c7afe11b1674eaf708dddcb0))
* **processor:** trust no mark at a part of a result if two declarations differ ([b99edb1](https://github.com/joke/percolate/commit/b99edb142ae4e32adad07e3c0adae25ca55f975a))
* **processor:** wait one round more for a generated Lombok class ([6c85672](https://github.com/joke/percolate/commit/6c856726afa2ff2dfbbf69a527bda761298112dd))
* put a statement body below the return value into a helper method ([dfe2438](https://github.com/joke/percolate/commit/dfe243838fecbf1b8314379fbd49338949bdd062))
* **reactor-blocking:** flatten an Optional in a Mono into an Optional ([cbda3e0](https://github.com/joke/percolate/commit/cbda3e04b14e810e58f815897873d077a41ca523))
* **reactor:** a Flux from a collection or an array can be subscribed again ([1f6fdad](https://github.com/joke/percolate/commit/1f6fdad06825be255c2efaa59a97a2489191e841))
* **reactor:** a Flux reads only a collection or an array itself ([48d63a0](https://github.com/joke/percolate/commit/48d63a0f228769d7d72fb408a25206ebb38d54e4))
* read no hidden field, and convert the elements of a wildcard source ([d330223](https://github.com/joke/percolate/commit/d330223a41070e480b0e1272786580343368b0ce))
* read no static method in a source path ([e9ee8d9](https://github.com/joke/percolate/commit/e9ee8d95b0c0d3ce52d0d8bb9d31022c25f5da9b))
* refuse a call of a method with a checked exception where the generated code does not compile ([6ba0f41](https://github.com/joke/percolate/commit/6ba0f419aa4da5098f7ad8749848e12094557173))
* refuse a default or a constant for the return value with branches ([e233062](https://github.com/joke/percolate/commit/e233062084a0cfd025290c808b163f9e64abfad6))
* refuse an invalid format, zone or option value, and let a strategy declare its options ([e5d607c](https://github.com/joke/percolate/commit/e5d607cfcb1ad00aa4adf064aef644207981bfc9))
* refuse generic mappers, generic methods and void methods with a reason ([5cc43d4](https://github.com/joke/percolate/commit/5cc43d4a68f03a63a52e8e786d47c3222be3145f))
* repair the line wraps of comments of the patch mapping ([d3d55a6](https://github.com/joke/percolate/commit/d3d55a663d1bda061bec2da17a13920a8874821f))
* report a type with a missing supertype one time ([3ed2d8f](https://github.com/joke/percolate/commit/3ed2d8f6bb14194536dbdc4b9b00cc36d08ad292))
* report an exception of a strategy with the name of the strategy and of the method ([9ef50cf](https://github.com/joke/percolate/commit/9ef50cfa3183791c6725d12bb410997055f72f5c))
* report each failure of a strategy ([3f92c9b](https://github.com/joke/percolate/commit/3f92c9b87aa1566c0aa78c79f9e749e484507a64))
* report every mistake of a mapper one time ([7b868ed](https://github.com/joke/percolate/commit/7b868ed1705c319f84e1a5f62b735827d59c913d))
* report kept errors at their declarations and pass all checks ([2f6594c](https://github.com/joke/percolate/commit/2f6594c31f8307a456acc6208770d510617bb2ca))
* report parameter names that a class file does not contain ([4ecf386](https://github.com/joke/percolate/commit/4ecf386e9ced03d3d5e938a9393ad369b9056a69))
* report the missing part of a built target and not its own source ([b15432f](https://github.com/joke/percolate/commit/b15432f0287fed18f78d03962178ee7b8879078b))
* report two sequences without a conversion one time ([b37ab66](https://github.com/joke/percolate/commit/b37ab665628ac432eb47e912f240babb2bbb0c2a))
* select between methods in one place and count only a selected overload ([54efe06](https://github.com/joke/percolate/commit/54efe06b1d6558c5a9a34d0a341bba278f57cbdc))
* select the setter with a default, an absent source and declared parts ([6eb29e5](https://github.com/joke/percolate/commit/6eb29e554bcc605a020c6aea48a3aad9816e2159))
* select, absence and errors of a method named with using ([2d03d24](https://github.com/joke/percolate/commit/2d03d24e54b9fde135310eed6eee3fa32a8555e4))
* **spi:** add a cast only where the place gives no type ([060567f](https://github.com/joke/percolate/commit/060567f29212c4a4646e3684536010d9b630412f))
* **spi:** cast an inferred read that another presence type adopts ([0159b1e](https://github.com/joke/percolate/commit/0159b1ea60b44bc15f444f071295ed2b50d0c7eb))
* **spi:** close the findings of the verification of organize-spi-packages ([c279379](https://github.com/joke/percolate/commit/c2793792a609b7377a6752c4d8e0fef0b228d7dd))
* **spi:** close the gaps of the contract for generated code ([2815d0d](https://github.com/joke/percolate/commit/2815d0d4f0ba6918b0dab76ba11a18708ae72ffa))
* **strategies-builtin:** close the findings of the verification of keep-builder-properties-beside-is ([7691cdb](https://github.com/joke/percolate/commit/7691cdb5fc3143b7cc47e3355bb1eb8cd8f0217b))
* **strategies-builtin:** close the findings of the verification of share-property-names ([1bacfb2](https://github.com/joke/percolate/commit/1bacfb22b0cc972157240229896268c11951cec4))
* **strategies-builtin:** do not take the name without is as evidence for a builder ([852765f](https://github.com/joke/percolate/commit/852765fa6cc377e9190218669985813241393377))
* **strategies-builtin:** keep a builder property beside an accessor with is ([b5f23dc](https://github.com/joke/percolate/commit/b5f23dc7b7f3d6c21e2e3ee397b93045e56271b3))
* **strategies-builtin:** use one rule for a getter in each built-in ([56911db](https://github.com/joke/percolate/commit/56911dbf76fe9764c7ceaf726b893a277065bb57))
* **strategies:** refuse a class target whose wildcard the class does not accept ([f155cca](https://github.com/joke/percolate/commit/f155cca4434823cf696427fa81e89be42ecec548))
* **strategies:** treat a parse with a format as a normal conversion ([25ce113](https://github.com/joke/percolate/commit/25ce1139b770dc5bfa69772b006ed0d8780f8509))
* **test-foundation:** write a map result of the mapper runner ([e6ee50a](https://github.com/joke/percolate/commit/e6ee50a2b393b105da55f892f3e3911357afaee6))
* use no member with a type that the mapper cannot write ([475d8f8](https://github.com/joke/percolate/commit/475d8f8058bc36ad096b5c46dc1aa98c4988d445))
* use only accessible members, with the types of their use ([ae23773](https://github.com/joke/percolate/commit/ae2377328543df38aac4134ee4ccd5274dd281fa))


### Documentation

* explain each role of an extension ([6d90206](https://github.com/joke/percolate/commit/6d90206bf1205eef8fa8a5c78b45bc01c38f6197))


### Code Refactoring

* give the type variables of a member in the member query ([33ee0da](https://github.com/joke/percolate/commit/33ee0dad3f8dad0e5fe6484359d43e9c0c4d5b82))
* pass the checks of the build for the structure rule ([d2c6cfb](https://github.com/joke/percolate/commit/d2c6cfb7ec72252f731aecf63fe6de8ebd02513e))
* remove the type probe and containers forwarders from the SPI ([15a0961](https://github.com/joke/percolate/commit/15a0961928a4d19f57a65d85cdeb3a7f980833bc))
* replace the engine and the strategy SPI by conversion goals ([1fe32a5](https://github.com/joke/percolate/commit/1fe32a5aba308090681f9c0082cfceeecef43d71))
* replace the engine and the strategy SPI by conversion goals ([8f1a720](https://github.com/joke/percolate/commit/8f1a7207622daa8115f3d8bb585cafcf58cf47dd))
* **spi:** compare subtypes in the engine and remove the unused type questions ([0a9a78b](https://github.com/joke/percolate/commit/0a9a78bef1cd86b9c5a062e1383d690595a2a76a))
* **spi:** describe a type and its nullness with TypeUse ([dc3e28b](https://github.com/joke/percolate/commit/dc3e28b24e5d69b3d344c42fe23c1f997fd7c2a4))
* **spi:** give generated code one contract ([47d8b78](https://github.com/joke/percolate/commit/47d8b7810f0d002ebf45c70565f48e184784383d))
* **spi:** give the types of the SPI a package for each purpose ([891449a](https://github.com/joke/percolate/commit/891449a6a0e58768af359e5798ab99a9951eec67))
* **spi:** move SwitchStyle to the built-in extensions ([91bf097](https://github.com/joke/percolate/commit/91bf097056ee68d3217613b8295aa7e7a3ff4e92))
* **spi:** rename Presence.contentNullness to acceptsNull ([91d60b5](https://github.com/joke/percolate/commit/91d60b5b147bec7a167b9fc44e284b802103503f))
* **spi:** rename the comparison without the nullness to isAssignableType ([a06af16](https://github.com/joke/percolate/commit/a06af16973a34c262cf5f02ae66e2ccf452e4fa0))
* **strategies-builtin:** move four directive readers to feature packages ([e30e63d](https://github.com/joke/percolate/commit/e30e63dd7e3d20838e1eed875691ddee18b9ca56))
* **strategies-builtin:** move the built-in extensions out of the package of the SPI ([adcf8c1](https://github.com/joke/percolate/commit/adcf8c17d1ac77869281a17ed4d29a7636c5eb97))

## [1.3.2](https://github.com/joke/percolate/compare/v1.3.1...v1.3.2) (2026-08-18)


### Bug Fixes

* **strategies-builtin:** declare generated-doc-examples as an integrationTest output ([8351832](https://github.com/joke/percolate/commit/83518329c36d837812a062d97d2c886bbc35547b))

## [1.3.1](https://github.com/joke/percolate/compare/v1.3.0...v1.3.1) (2026-08-18)


### Bug Fixes

* **build:** declare a repository on the root project so nmcp can resolve ([ef0c7d5](https://github.com/joke/percolate/commit/ef0c7d56e9c1eb9ac24b5bf2b582e0d8b5bc7329))

## [1.3.0](https://github.com/joke/percolate/compare/v1.2.0...v1.3.0) (2026-08-18)


### Features

* **processor,strategies-builtin:** declare construction.preference and price constructor assembly ([c64d2cb](https://github.com/joke/percolate/commit/c64d2cb4d4925211b04adeb9d0c6b294cf152902))
* **strategies-builtin:** add builder assembly across four conventions ([b942cca](https://github.com/joke/percolate/commit/b942ccafa7d2435e7796b8435aa6ddf9bc40fcd1))


### Bug Fixes

* **docs:** correct ambient-parameters include tags and run antora in CI ([37b38d3](https://github.com/joke/percolate/commit/37b38d34b34a0f77d30411df2d5d3a9c5ebc42ca))
* **processor,spi,strategies-builtin,openspec,docs:** close the verification gaps in decouple-engine-from-strategy-semantics ([c0aef3c](https://github.com/joke/percolate/commit/c0aef3c86179e27a2373b64db0815559a1cf3819))

## [1.2.0](https://github.com/joke/percolate/compare/v1.1.0...v1.2.0) (2026-07-26)


### Features

* **processor,spi,strategies-builtin:** add @Ambient parameters and multi-parameter mapper methods ([d203b40](https://github.com/joke/percolate/commit/d203b405bc8baa27063a71859db151117b8ff1e5))


### Bug Fixes

* **ci:** gate docs deploy and Maven publish on release-please cut ([3dd153d](https://github.com/joke/percolate/commit/3dd153d0c1a0d0035e99b98ddbf8ade042ab905b))
* **spi:** exclude test-fixtures variants from Maven publication ([db53aad](https://github.com/joke/percolate/commit/db53aadc38cc8c0ff4bd4a732b732f73d4b2bf4f))

## [1.1.0](https://github.com/joke/percolate/compare/v1.0.1...v1.1.0) (2026-07-25)


### Features

* **annotations,spi,processor,strategies-builtin,docs:** add enum-to-enum conversion mapping ([7711c0c](https://github.com/joke/percolate/commit/7711c0c92cf98a3d2bbe01a8390a1aae5079553b))


### Bug Fixes

* **build,docs:** repair docs generation on a clean build and drop multi-version publishing ([06c8cd7](https://github.com/joke/percolate/commit/06c8cd78aecdb313d37e3621087a977ae8a4bdde))
* **build:** stop leaking the internal :dependencies platform into published POMs ([61358e2](https://github.com/joke/percolate/commit/61358e2e3f5ff5923cad02f17f19c4774fb14d86))

## [1.0.1](https://github.com/joke/percolate/compare/v1.0.0...v1.0.1) (2026-07-24)


### Bug Fixes

* **build:** shade processor's internal-only deps to fix Maven Central publish ([49b95c3](https://github.com/joke/percolate/commit/49b95c3d2f53f2d528f06486ea66ff0b9bc04868))

## 1.0.0 (2026-07-23)


### ⚠ BREAKING CHANGES

* every published module's Maven artifactId drops the percolate- prefix (e.g. io.github.joke.percolate:bom, not :percolate-bom) - the group already disambiguates, and nothing has been published under the old coordinates yet. Also fixes the internal :dependencies platform leaking into spi's published POM at its source instead of via XML surgery.
* **spi:** relocate JavaPoet into percolate-owned package
* **processor:** the generated <Mapper>Impl class was previously unconditionally final; it is now final only when -Apercolate.classes.final=true is set.
* internal SPI — OperationSpec gains a required label, OperationCodegen.render drops the VarNames parameter, and the VarNames and LoopContainerCodegen types are removed.
* ResolveCtx drops mapperType()/currentMethod().
* internal SPI — Demand candidate semantics + binding name, Candidate nullness, single Container base/handle. No @Map or generated-code contract change; integration suite stays semantically equivalent (mapHuman, crossings, constants/defaults, type conversion).
* compose containers through an explicit Stream pipeline
* **processor:** cut over to the bipartite Value/Operation engine
* **spi:** reshape strategy SPI to OperationSpec; port builtins

### Features

* add expansion test harness and property-based tests for graph expansion ([010ae1d](https://github.com/joke/percolate/commit/010ae1dcaced273cf7cd45d6c311bd455d662e3c))
* add per-strategy unit specs and begin expansion-pruning redesign ([1553fe8](https://github.com/joke/percolate/commit/1553fe8a1763114e6c8652e212fb0f571a7b12a9))
* **annotations,spi,processor,strategies-builtin,docs:** add temporal (date/time) type mapping ([a8eec36](https://github.com/joke/percolate/commit/a8eec369c10e21a8b5e2a251ff9b4ce48722d85c))
* **codegen:** hoist assembly arguments to local variables ([6eb9c74](https://github.com/joke/percolate/commit/6eb9c7402ad2d558b1459ebadf59016a4925f14c))
* **codegen:** slot-derived hoisted-local names and configurable declaration style ([101666a](https://github.com/joke/percolate/commit/101666a57d03d1abd46051bc20fb9c4b64397c2e))
* compose containers through an explicit Stream pipeline ([5b500ad](https://github.com/joke/percolate/commit/5b500ad5f509cb2c42c6fbef7046530355a4c203))
* **docs,processor,spi,strategies-builtin,reactor,reactor-blocking:** make documentation drive the e2e test set ([3b60d30](https://github.com/joke/percolate/commit/3b60d3076e37660688dc5abbc2cd8dbd9ee9b167))
* **docs:** add Antora user manual hosted on GitHub Pages ([0ab56a0](https://github.com/joke/percolate/commit/0ab56a0ded2baf89be930706eff24400de7f7ffe))
* **docs:** adopt org.antora plugin + opt-in docTags generation ([168da2d](https://github.com/joke/percolate/commit/168da2df33511d5a563982a73acb1a39c8c6d164))
* **docs:** own example fixtures in their module via antora-collector ([19e4053](https://github.com/joke/percolate/commit/19e4053eb6201433c95a4359c785f2416363401a))
* **docs:** reactive container example owned by the reactor module ([95b0a37](https://github.com/joke/percolate/commit/95b0a3702ea33d12ee84e3bc7c6ba404ee350f9d))
* **docs:** single-source generated output from real generation ([d53d386](https://github.com/joke/percolate/commit/d53d3866d25db42a78fbae23cb6aa99c2ecdaf82))
* **engine:** candidate-free target-driven strategy SPI ([f4f1252](https://github.com/joke/percolate/commit/f4f1252499545676bf312fe09b17f9dccc40391e))
* **engine:** direct container-return mappers + ship reactor-blocking ([c8f6c30](https://github.com/joke/percolate/commit/c8f6c3096b0a7e7119c3056b82e3c5b1498c5a4d))
* **engine:** forward target-bound source-path descent ([4411fd2](https://github.com/joke/percolate/commit/4411fd2921a66f9b0f28dbf4f6238784d4c5126e))
* **engine:** grounding-by-match type-variable ports (spike-gated, additive) ([9016bc7](https://github.com/joke/percolate/commit/9016bc7caec57927c1a5dad6be37ec79e84b9bd6))
* **engine:** per-binding self-call rule + reactive grounding views ([9b702a4](https://github.com/joke/percolate/commit/9b702a4f154471d05b7115022362489768444687))
* **engine:** SourceProjection SPI + target-driven StreamMap functor-lift ([d496235](https://github.com/joke/percolate/commit/d496235491dd41cd7ba802322bfabf2d4bd01230))
* **engine:** target-driven container family + reuse-only ports ([e7b0e32](https://github.com/joke/percolate/commit/e7b0e32eb72847b07757f348f09a402df2bcf340))
* **engine:** unify port sourcing into an explicit mode ([bf7ff84](https://github.com/joke/percolate/commit/bf7ff846d3c66c6f7ce48ffd5cce547a6f3593d4))
* extract SPI and builtin strategies into separate modules ([998afea](https://github.com/joke/percolate/commit/998afeadbd76a1ce3033805815d33751e8a0d4d6))
* fold source-path descent into the work-list; delete SeedStage ([2123062](https://github.com/joke/percolate/commit/21230624303879cfcd10c48907c15f3c91776188))
* implement expansion-pruning redesign with satisfy() validation ([073053a](https://github.com/joke/percolate/commit/073053aacedaa6870435db60c1cbee46fc93dfbf))
* make expansion a uniform demand work-list; collapse Container SPI ([d52371f](https://github.com/joke/percolate/commit/d52371fa4ba9b7ee8a01b5b1b930ea6f5066e637))
* make graph dumps readable; sharpen the codegen SPI surface ([fe385fa](https://github.com/joke/percolate/commit/fe385fa96b4e295b24c55a4dcbc397e0490ae5cc))
* **packaging:** consumer starter + BOM and module-aligned e2e tests ([12bb6d8](https://github.com/joke/percolate/commit/12bb6d8d68f87967a27d884df8584326db92db52))
* **processor,architecture-tests:** decompose engine stages into testable collaborators ([45f6e8d](https://github.com/joke/percolate/commit/45f6e8da5a5629f0544fff3409640228b20e72c0))
* **processor:** add @Map constant and defaultValue support ([01245b0](https://github.com/joke/percolate/commit/01245b0e8ba0848dae0731cf26c1fcc4d5d62d3a))
* **processor:** add annotation processing framework with Dagger wiring ([80d2f36](https://github.com/joke/percolate/commit/80d2f367ceb92732e95463807c201e88e0cd8e5f))
* **processor:** add bipartite Value/Operation graph core ([c099d53](https://github.com/joke/percolate/commit/c099d536e62ff1ce1f86ef3be81f4fe13457d13e))
* **processor:** add container expansion with element-scope graph and SPI bridges ([7cf0755](https://github.com/joke/percolate/commit/7cf0755a3e00d8cefefdbda48633ab30a7acdfb7))
* **processor:** add discovery stages pipeline with diagnostics ([8f95391](https://github.com/joke/percolate/commit/8f95391b1cda7ce0d8e72cd3136010857bff7af8))
* **processor:** add expansion engine, strategy SPI, and validation stages ([6d34bf9](https://github.com/joke/percolate/commit/6d34bf940734183c8e1ba2bff19f69ba5bf2ab46))
* **processor:** add method-call bridge strategy and iterative expansion ([8965c02](https://github.com/joke/percolate/commit/8965c0220b6558fe78526482aed5c0848a87aca8))
* **processor:** add parameters.final/methods.final/classes.final compile-time switches ([c598b63](https://github.com/joke/percolate/commit/c598b634a6ee928f20dc2b17f872215aa6ebe4b4))
* **processor:** add seed-graph, debug dump, and graph model stages ([1bdadb6](https://github.com/joke/percolate/commit/1bdadb64f0b0c4d0cd3128129cb5cd75e34ae2b3))
* **processor:** bind seed chain realisation; remove GetterRead ([b3da571](https://github.com/joke/percolate/commit/b3da5719d4f9575a9c5388e87741b070f8a3da0a))
* **processor:** complete Path B nested-slot lifecycle; archive nullability ([3aa9d19](https://github.com/joke/percolate/commit/3aa9d191e4fa66202d4d4339875c4c01c1de56a4))
* **processor:** compose lossless primitive conversions (box/unbox/widen) ([4685947](https://github.com/joke/percolate/commit/4685947885a03b0d79b61a4ecbaaf61329b8965f))
* **processor:** cut over to the bipartite Value/Operation engine ([7befbc0](https://github.com/joke/percolate/commit/7befbc0e915790151c658d49a1dd13947086f60a))
* **processor:** defer unrealizable mappers across rounds ([1532b8b](https://github.com/joke/percolate/commit/1532b8b86384d051232aaecd741024951fb60db5))
* **processor:** discovery adapter — javax.lang.model → owned TypeSpace (Phase 2, increment A) ([1130325](https://github.com/joke/percolate/commit/1130325609f50cd4b2bbe7862373fb9108d29c89))
* **processor:** emit mapper implementations via GenerateStage ([28d1bac](https://github.com/joke/percolate/commit/28d1bacf55e5e99208159ab13304cd030294dd62))
* **processor:** implement processing pipeline with stages, graph model, and SPI discovery ([d547729](https://github.com/joke/percolate/commit/d5477295ba50587d5a0bae81268f01329e1afce2))
* **processor:** JSpecify-aware nullability via engine-managed paired typing ([695658c](https://github.com/joke/percolate/commit/695658cb04dbc92e4ccf6a1a693d4ee7681f6167))
* **processor:** let type-divergent overloaded constructors compete by per-type leaves ([f5f2972](https://github.com/joke/percolate/commit/f5f2972ad818f2731e43d762a8c17063d929a7bd))
* **processor:** refactor expansion phases to derive-then-apply discipline ([50fbe2d](https://github.com/joke/percolate/commit/50fbe2d4a73e8f6fde45cdb2693b6a0869add58b))
* **processor:** render codegen from a cheapest-SAT plan view ([7e4f38d](https://github.com/joke/percolate/commit/7e4f38d0b93d37537931cd19f2b14bdb864c2919))
* **processor:** render per-scope debug graphs via JGraphT DOTExporter ([fe45c1c](https://github.com/joke/percolate/commit/fe45c1c6a663ce5d99b7a2a05766da19a5b4576a))
* **processor:** route graph Value identity through the owned model (Phase 2, increment C) ([26bfd40](https://github.com/joke/percolate/commit/26bfd40b0be114b5687f6c6155a313c7fcad66c2))
* **processor:** split container bridges; multi-fire per-match groups ([ed1d332](https://github.com/joke/percolate/commit/ed1d332b5115baa457bd675ed1e8b276dced75d5))
* **processor:** unify SAT into a single cost-vector extraction fold ([654797d](https://github.com/joke/percolate/commit/654797dc3d937ea460ea798d80fb1c7106c78920))
* **processor:** wire the discovery adapter into production (Phase 2, increment B) ([a1011ed](https://github.com/joke/percolate/commit/a1011edc30ea744be03115ecffb6da6104dbdec9))
* **reactor:** Project Reactor (Flux/Mono) containers as a third-party SPI plugin ([a259f43](https://github.com/joke/percolate/commit/a259f43af5f172384322e50ce8dbff461bfc95bc))
* **spi,processor,strategies-builtin,reactor:** complete type-query-seam Phases 3-5 ([6f5289a](https://github.com/joke/percolate/commit/6f5289a48b96acf5f7e5171af4bb7f3d01434d0b))
* **spi,processor:** give the 2 permanently-real-mirror specs a private javac substrate (Phase 2, increment J) ([009bbe3](https://github.com/joke/percolate/commit/009bbe33eb573e5427b8bafa5095ef44450ae7d0))
* **spi,processor:** spike the ResolveCtx type-query seam — SourceCandidates + ListContainer (type-query-seam Phase 2, GO) ([1f1c3c8](https://github.com/joke/percolate/commit/1f1c3c89e13c70ae10cc15f412e2110fa6e9e360))
* **spi,strategies-builtin:** scope the TypeName emitter to wildcard-free sites (Phase 2, increment I) ([a44c0e8](https://github.com/joke/percolate/commit/a44c0e8fc27f6c987429733dd5b30494885e1b8b))
* **spi:** add OperationSpec/Demand strategy foundation ([6a45985](https://github.com/joke/percolate/commit/6a459859f8ca973930fa3a24bf936ecf38f65149))
* **spi:** add TypeRef bridge accessors to ProduceDemand/DescendDemand (Phase 2, increment K) ([f0510b5](https://github.com/joke/percolate/commit/f0510b53bc37c3bf9fd18581eaddcd5bf132f075))
* **spi:** add TypeRef-backed Containers/TypeProbe overloads (Phase 2, increment E) ([280b968](https://github.com/joke/percolate/commit/280b968e18e64d4b684a26637699a176a00306fc))
* **spi:** add unified ExpansionStrategy surface (unify-expansion-spi group 2) ([69bb575](https://github.com/joke/percolate/commit/69bb57506abf3354b11752c054d38f22d74db9ff))
* **spi:** container-codegen SPI + composer stream weaving ([124bb91](https://github.com/joke/percolate/commit/124bb91c867b079ee370f2cf54d7deb92787d97c))
* **spi:** conversion + accessor archetype bases ([845ac9e](https://github.com/joke/percolate/commit/845ac9e0602fbdb174c3a75f7dd8d3c627546756))
* **spi:** dual-type Port/OperationSpec with derived TypeRef fields (Phase 2, increment F) ([5c4fe25](https://github.com/joke/percolate/commit/5c4fe25f8446041b637bbb5fb677e0da7ecd269d))
* **spi:** give MethodCandidate an adapter-resolved MethodSig (Phase 2, task 3.2 increment) ([e834141](https://github.com/joke/percolate/commit/e8341410745eaaf2da92a2b97bce06bef4e738b4))
* **spi:** land the owned type model in spi — evict-javax-model Phase 1 ([44ec123](https://github.com/joke/percolate/commit/44ec1237a35c7b734f700dfe11ab482296a3264e))
* **spi:** relocate JavaPoet into percolate-owned package ([3b423a3](https://github.com/joke/percolate/commit/3b423a32778fa68b31ff6a0f7dbcbaf548f81107))
* **spi:** reshape strategy SPI to OperationSpec; port builtins ([fbf113c](https://github.com/joke/percolate/commit/fbf113cc758b4ffcfb9e2fdd03a86ec2349c85c2))
* **spi:** spike the owned type model — TypeRef/TypeSpace prototype (GO) ([faf9dfb](https://github.com/joke/percolate/commit/faf9dfb6700307168fc60c684f60c5330dfd2b98))
* **spi:** unify expansion strategies behind one ExpansionStrategy SPI ([e4a1c95](https://github.com/joke/percolate/commit/e4a1c9507665557671abc4d337bd735ec10e74e1))
* **strategies-builtin,reactor,reactor-blocking,spi:** wrap long generated fluent chains at call boundaries ([58b498b](https://github.com/joke/percolate/commit/58b498bf8b95978a6f0a6fba1cead9de1aca6582))
* **strategies-builtin,spi,architecture-tests:** cutover strategies-builtin unit specs to the mocked ResolveCtx seam ([c42a043](https://github.com/joke/percolate/commit/c42a043fc87614dfc7948b8987674a23f7e26f9c))
* subgraph-scoped expansion; cross-group fixed-point ([ee7b3eb](https://github.com/joke/percolate/commit/ee7b3ebad4e890cb167d5ee76d156846b8e95135))
* weight-based property discovery; method/field/getter resolvers ([1d78fa1](https://github.com/joke/percolate/commit/1d78fa1669dde40a30838e6db120724122794c55))
* wire jqwik into expansion property specs via ExpansionPropertyBase ([2d69f98](https://github.com/joke/percolate/commit/2d69f989ab2c7b42b453aa9f205978972e45bfa1))


### Bug Fixes

* **docs:** bracket whole generated methods in doc include-tags ([69af16c](https://github.com/joke/percolate/commit/69af16c6c99439b913e337b7dc33826bf9b13b7a))
* **processor:** align element scopes so container element maps weave correctly ([d8ffdca](https://github.com/joke/percolate/commit/d8ffdca978e77293338e01b1ba16c21be6767b8c))
* **processor:** name container element slots in codegen ([1d7dd5f](https://github.com/joke/percolate/commit/1d7dd5f26f3c1347083e9541d8d2576ea0e61aab))
* **processor:** name the target field in requireNonNull crossing messages ([41575d4](https://github.com/joke/percolate/commit/41575d4b476de6ca72a2e21f5ad4d7463d5e07d3))
* **processor:** resolve all PMD violations ([fdce40d](https://github.com/joke/percolate/commit/fdce40d51c32dbad1ce3e2d439414fca10f36e54))
* **processor:** restore container conversion for differing-type directive bindings ([52347e4](https://github.com/joke/percolate/commit/52347e47db51d16647d8e9af94d71b07605f03ec))
* **processor:** wire GenerateStage into Dagger; widen RealisedSubgraph.delegate ([cbdb75b](https://github.com/joke/percolate/commit/cbdb75bb5ffcc82fe07a908b856f39e63252eabd))


### Build System

* automate release/publishing and drop percolate- artifactId prefix ([a7db450](https://github.com/joke/percolate/commit/a7db45005ae0b5b94a06a2734a2aa98a2c3c3601))
