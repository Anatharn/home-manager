package sds.home.homebutler.controller;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import sds.home.homebutler.model.Transaction;
import sds.home.homebutler.repository.TransactionFiltre;
import sds.home.homebutler.service.TransactionService;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;

@RestController
@RequestMapping("/api/transactions")
public class TransactionController {

    private final TransactionService transactionService;

    public TransactionController(TransactionService transactionService) {
        this.transactionService = transactionService;
    }

    // Paginé : évite d'envoyer tout l'historique des transactions au front. Tri par date
    // décroissante par défaut (les plus récentes d'abord), avec l'id en dernier recours pour
    // un ordre stable entre deux transactions à la même date. Les filtres (tous optionnels)
    // sont ceux des entêtes du tableau des transactions : ils s'appliquent avant la pagination,
    // pour porter sur tout l'historique et pas seulement sur la page affichée.
    @GetMapping
    public PagedModel<Transaction> getAll(
            @RequestParam(required = false) Long compteId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFin,
            @RequestParam(required = false) String libelle,
            @RequestParam(required = false) Long categorieId,
            @RequestParam(required = false) Boolean sansCategorie,
            @RequestParam(required = false) String commentaire,
            @RequestParam(required = false) BigDecimal montantMin,
            @RequestParam(required = false) BigDecimal montantMax,
            @PageableDefault(size = 50, sort = {"dateOperation", "id"}, direction = Sort.Direction.DESC) Pageable pageable) {
        TransactionFiltre filtre = new TransactionFiltre(compteId, dateDebut, dateFin, libelle, categorieId,
                sansCategorie, commentaire, montantMin, montantMax);
        Page<Transaction> page = transactionService.findAll(filtre, pageable);
        return new PagedModel<>(page);
    }

    // Montant total de TOUTES les transactions correspondant aux filtres (mêmes paramètres que
    // getAll), et pas seulement de la page affichée.
    @GetMapping("/total")
    public Map<String, BigDecimal> getTotal(
            @RequestParam(required = false) Long compteId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDebut,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFin,
            @RequestParam(required = false) String libelle,
            @RequestParam(required = false) Long categorieId,
            @RequestParam(required = false) Boolean sansCategorie,
            @RequestParam(required = false) String commentaire,
            @RequestParam(required = false) BigDecimal montantMin,
            @RequestParam(required = false) BigDecimal montantMax) {
        TransactionFiltre filtre = new TransactionFiltre(compteId, dateDebut, dateFin, libelle, categorieId,
                sansCategorie, commentaire, montantMin, montantMax);
        return Map.of("total", transactionService.sumMontant(filtre));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Transaction> getById(@PathVariable Long id) {
        return transactionService.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @PostMapping
    public Transaction create(@RequestBody Transaction transaction) {
        return transactionService.save(transaction);
    }

    @PutMapping("/{id}")
    public ResponseEntity<Transaction> update(@PathVariable Long id, @RequestBody Transaction transaction) {
        if (transactionService.findById(id).isEmpty()) {
            return ResponseEntity.notFound().build();
        }
        transaction.setId(id);
        return ResponseEntity.ok(transactionService.save(transaction));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        transactionService.deleteById(id);
        return ResponseEntity.noContent().build();
    }

}
