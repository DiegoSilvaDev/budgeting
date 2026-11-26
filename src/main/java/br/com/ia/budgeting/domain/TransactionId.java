package br.com.ia.budgeting.domain;

import java.util.UUID;

public record TransactionId(UUID id) {
    public TransactionId(){
        this(UUID.randomUUID());
    }

}
