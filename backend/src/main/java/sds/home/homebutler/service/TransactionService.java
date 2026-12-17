package sds.home.homebutler.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import sds.home.homebutler.model.Transaction;
import sds.home.homebutler.repository.TransactionFiltre;
import sds.home.homebutler.repository.TransactionRepository;

import java.math.BigDecimal;
import java.util.Optional;

@Service
public class TransactionService {

    private final TransactionRepository transactionRepository;

    public TransactionService(TransactionRepository transactionRepository) {
        this.transactionRepository = transactionRepository;
    }

    public Page<Transaction> findAll(TransactionFiltre filtre, Pageable pageable) {
        return transactionRepository.findAll(filtre.toSpecification(), pageable);
    }

    public BigDecimal sumMontant(TransactionFiltre filtre) {
        return transactionRepository.sumMontant(filtre.toSpecification());
    }

    public Optional<Transaction> findById(Long id) {
        return transactionRepository.findById(id);
    }

    public Transaction save(Transaction transaction) {
        return transactionRepository.save(transaction);
    }

    public void deleteById(Long id) {
        transactionRepository.deleteById(id);
    }

}
