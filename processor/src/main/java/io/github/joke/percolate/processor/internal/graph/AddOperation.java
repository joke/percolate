package io.github.joke.percolate.processor.internal.graph;

import io.github.joke.percolate.spi.Codegen;
import io.github.joke.percolate.spi.DirectiveInput;
import io.github.joke.percolate.spi.MemberRequest;
import io.github.joke.percolate.spi.MethodCandidate;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import lombok.Value;

// Adds one Operation atomically: the Operation vertex, its output Dep edge into the produced
// io.github.joke.percolate.processor.internal.graph.Value (named by .output), and exactly one port edge per
// PortBinding — each feeding Value resolved through the AddValue get-or-create rule. If a .childScope declaration is
// present, the Operation also gets an element edge from its result in the scope of that element. .consumed
// carries the DirectiveInputs the emitting strategy stamped as read (see
// io.github.joke.percolate.spi.OperationSpec.getConsumed()). .memberRequests carries the class-level member
// requests the emitting strategy declared (see io.github.joke.percolate.spi.OperationSpec.getMemberRequests()).
// .callTarget is the method the operation calls, if it is a call.
@Value
public class AddOperation implements GraphDelta {
    String label;
    Codegen codegen;
    int weight;
    boolean partial;
    List<PortBinding> ports;
    AddValue output;
    Optional<ChildScopeDecl> childScope;
    Set<DirectiveInput> consumed;
    List<MemberRequest> memberRequests;
    Optional<MethodCandidate> callTarget;
}
