package io.github.joke.percolate.docs.mapannotation;

import io.github.joke.percolate.Map;
import io.github.joke.percolate.Mapper;

// tag::returnvalue-mapper[]
@Mapper
public interface RecipientMapper {

    @Map(source = "invoice.recipient.email")
    String email(Invoice invoice);
}
// end::returnvalue-mapper[]

final class Invoice {
    private final Recipient recipient;

    Invoice(Recipient recipient) {
        this.recipient = recipient;
    }

    public Recipient getRecipient() {
        return recipient;
    }
}

final class Recipient {
    private final String email;

    Recipient(String email) {
        this.email = email;
    }

    public String getEmail() {
        return email;
    }
}
