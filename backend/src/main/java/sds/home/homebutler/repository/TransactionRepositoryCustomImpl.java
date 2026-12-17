package sds.home.homebutler.repository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import org.springframework.data.jpa.domain.Specification;
import sds.home.homebutler.model.Transaction;

import java.math.BigDecimal;

// Fragment de TransactionRepository : JpaSpecificationExecutor ne sait pas agréger, on construit
// donc la requête SUM à la main à partir de la même Specification que la liste paginée.
class TransactionRepositoryCustomImpl implements TransactionRepositoryCustom {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public BigDecimal sumMontant(Specification<Transaction> specification) {
        CriteriaBuilder cb = entityManager.getCriteriaBuilder();
        CriteriaQuery<BigDecimal> query = cb.createQuery(BigDecimal.class);
        Root<Transaction> root = query.from(Transaction.class);
        query.select(cb.coalesce(cb.sum(root.get("montant")), BigDecimal.ZERO));
        Predicate predicat = specification.toPredicate(root, query, cb);
        if (predicat != null) {
            query.where(predicat);
        }
        return entityManager.createQuery(query).getSingleResult();
    }

}
