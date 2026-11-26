package br.com.ia.budgeting.infrastructure.persistence.http.request;

import br.com.ia.budgeting.application.input.PersistTransactionInput;
import br.com.ia.budgeting.domain.Category;

public record TransactionRequest(String description, Category category, long amount) {
    public PersistTransactionInput toInput() {
        return new PersistTransactionInput(description, amount, category);
    }
}
