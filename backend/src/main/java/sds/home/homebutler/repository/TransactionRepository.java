package sds.home.homebutler.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import sds.home.homebutler.model.Transaction;

import java.math.BigDecimal;
import java.util.List;

public interface TransactionRepository extends JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction>,
        TransactionRepositoryCustom {

    @Query("SELECT t.compte.id, SUM(t.montant) FROM Transaction t GROUP BY t.compte.id")
    List<Object[]> sumMontantParCompte();

    @Query("SELECT COALESCE(SUM(t.montant), 0) FROM Transaction t WHERE t.compte.id = :compteId")
    BigDecimal sumMontantByCompteId(Long compteId);

}
