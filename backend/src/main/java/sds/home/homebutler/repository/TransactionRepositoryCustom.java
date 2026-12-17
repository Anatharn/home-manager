package sds.home.homebutler.repository;

import org.springframework.data.jpa.domain.Specification;
import sds.home.homebutler.model.Transaction;

import java.math.BigDecimal;

public interface TransactionRepositoryCustom {

    /** Somme des montants des transactions satisfaisant la spécification (0 si aucune). */
    BigDecimal sumMontant(Specification<Transaction> specification);

}
