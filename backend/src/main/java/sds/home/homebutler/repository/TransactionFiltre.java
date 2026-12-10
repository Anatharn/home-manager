package sds.home.homebutler.repository;

import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import sds.home.homebutler.model.Transaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Critères de filtrage de la liste des transactions (filtres des entêtes du tableau). Tous les
 * critères sont optionnels : un critère null (ou une chaîne vide) est ignoré.
 *
 * @param sansCategorie si vrai, ne garde que les transactions sans catégorie (prioritaire sur categorieId)
 */
public record TransactionFiltre(
        Long compteId,
        LocalDate dateDebut,
        LocalDate dateFin,
        String libelle,
        Long categorieId,
        Boolean sansCategorie,
        String commentaire,
        BigDecimal montantMin,
        BigDecimal montantMax) {

    private static final char ECHAPPEMENT = '\\';

    public Specification<Transaction> toSpecification() {
        return (root, query, cb) -> {
            List<Predicate> predicats = new ArrayList<>();
            if (compteId != null) {
                predicats.add(cb.equal(root.get("compte").get("id"), compteId));
            }
            if (dateDebut != null) {
                predicats.add(cb.greaterThanOrEqualTo(root.get("dateOperation"), dateDebut));
            }
            if (dateFin != null) {
                predicats.add(cb.lessThanOrEqualTo(root.get("dateOperation"), dateFin));
            }
            if (estRenseigne(libelle)) {
                predicats.add(cb.like(cb.lower(root.get("libelle")), motifContient(libelle), ECHAPPEMENT));
            }
            if (Boolean.TRUE.equals(sansCategorie)) {
                predicats.add(cb.isNull(root.get("categorie")));
            } else if (categorieId != null) {
                predicats.add(cb.equal(root.get("categorie").get("id"), categorieId));
            }
            if (estRenseigne(commentaire)) {
                predicats.add(cb.like(cb.lower(root.get("commentaire")), motifContient(commentaire), ECHAPPEMENT));
            }
            if (montantMin != null) {
                predicats.add(cb.greaterThanOrEqualTo(root.get("montant"), montantMin));
            }
            if (montantMax != null) {
                predicats.add(cb.lessThanOrEqualTo(root.get("montant"), montantMax));
            }
            return cb.and(predicats.toArray(Predicate[]::new));
        };
    }

    private static boolean estRenseigne(String valeur) {
        return valeur != null && !valeur.isBlank();
    }

    // Recherche "contient", insensible à la casse ; % et _ saisis par l'utilisateur sont pris
    // littéralement (échappés) plutôt que comme jokers SQL.
    private static String motifContient(String valeur) {
        String echappe = valeur.trim().toLowerCase()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + echappe + "%";
    }

}
