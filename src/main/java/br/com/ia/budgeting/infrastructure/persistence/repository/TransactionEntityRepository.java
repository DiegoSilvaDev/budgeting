    package br.com.ia.budgeting.infrastructure.persistence.repository;

    import br.com.ia.budgeting.domain.Category;
    import br.com.ia.budgeting.infrastructure.persistence.entity.TransactionEntity;
    import org.springframework.data.repository.CrudRepository;

    import java.util.List;
    import java.util.UUID;

    public interface TransactionEntityRepository extends CrudRepository<TransactionEntity, UUID> {
        List<TransactionEntity> findAllByCategory(Category category);
    }
