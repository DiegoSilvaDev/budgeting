package br.com.ia.budgeting.application.input;

import br.com.ia.budgeting.domain.Category;

public record PersistTransactionInput(String description, long amount, Category category) {
}
