package sds.home.homebutler.repository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.annotation.Transactional;
import sds.home.homebutler.model.Categorie;
import sds.home.homebutler.model.Compte;
import sds.home.homebutler.model.Transaction;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Base H2 en mémoire : ne touche pas au fichier de données du profil dev. @Transactional annule
// les insertions après chaque test.
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:transaction-filtre;DB_CLOSE_DELAY=-1")
@Transactional
class TransactionFiltreTests {

    @Autowired
    private TransactionRepository transactionRepository;
    @Autowired
    private CompteRepository compteRepository;
    @Autowired
    private CategorieRepository categorieRepository;

    private Compte courant;
    private Compte livret;
    private Categorie courses;

    @BeforeEach
    void donnees() {
        courant = compteRepository.save(compte("Courant", "CC"));
        livret = compteRepository.save(compte("Livret", "LA"));
        courses = categorieRepository.save(new Categorie(null, "Courses", "#00aa00"));

        enregistrer("Supermarché 50%", "-42.50", "2026-01-05", courant, courses, "hebdo");
        enregistrer("Salaire", "2000.00", "2026-01-31", courant, null, null);
        enregistrer("Virement épargne", "150.00", "2026-02-10", livret, null, "Mensuel");
        enregistrer("SUPERMARCHE bio", "-12.00", "2026-02-15", courant, courses, null);
    }

    @Test
    void sansCritereRenvoieTout() {
        assertThat(libelles(filtre(null, null, null, null, null, null, null, null, null))).hasSize(4);
    }

    @Test
    void libelleInsensibleALaCasseEtJokersLitteraux() {
        assertThat(libelles(filtre(null, null, null, "superm", null, null, null, null, null)))
                .containsExactlyInAnyOrder("Supermarché 50%", "SUPERMARCHE bio");
        assertThat(libelles(filtre(null, null, null, "50%", null, null, null, null, null)))
                .containsExactly("Supermarché 50%");
        assertThat(libelles(filtre(null, null, null, "_", null, null, null, null, null))).isEmpty();
    }

    @Test
    void plageDeDatesInclusive() {
        assertThat(libelles(filtre(null, LocalDate.parse("2026-01-31"), LocalDate.parse("2026-02-10"),
                null, null, null, null, null, null)))
                .containsExactlyInAnyOrder("Salaire", "Virement épargne");
    }

    @Test
    void compteEtCategorie() {
        assertThat(libelles(filtre(livret.getId(), null, null, null, null, null, null, null, null)))
                .containsExactly("Virement épargne");
        assertThat(libelles(filtre(null, null, null, null, courses.getId(), null, null, null, null)))
                .containsExactlyInAnyOrder("Supermarché 50%", "SUPERMARCHE bio");
        assertThat(libelles(filtre(courant.getId(), null, null, null, null, true, null, null, null)))
                .containsExactly("Salaire");
    }

    @Test
    void commentaireEtMontants() {
        assertThat(libelles(filtre(null, null, null, null, null, null, "MENS", null, null)))
                .containsExactly("Virement épargne");
        assertThat(libelles(filtre(null, null, null, null, null, null, null, new BigDecimal("-20"), new BigDecimal("150"))))
                .containsExactlyInAnyOrder("Virement épargne", "SUPERMARCHE bio");
    }

    @Test
    void sommeDesMontantsFiltres() {
        assertThat(transactionRepository.sumMontant(
                filtre(courant.getId(), null, null, null, null, null, null, null, null).toSpecification()))
                .isEqualByComparingTo("1945.50");
        assertThat(transactionRepository.sumMontant(
                filtre(null, null, null, null, courses.getId(), null, null, null, null).toSpecification()))
                .isEqualByComparingTo("-54.50");
        assertThat(transactionRepository.sumMontant(
                filtre(null, null, null, "introuvable", null, null, null, null, null).toSpecification()))
                .isEqualByComparingTo("0");
    }

    private static TransactionFiltre filtre(Long compteId, LocalDate debut, LocalDate fin, String libelle,
                                            Long categorieId, Boolean sansCategorie, String commentaire,
                                            BigDecimal min, BigDecimal max) {
        return new TransactionFiltre(compteId, debut, fin, libelle, categorieId, sansCategorie, commentaire, min, max);
    }

    private List<String> libelles(TransactionFiltre filtre) {
        // Restreint aux comptes créés par ce test, au cas où la base contiendrait d'autres données.
        return transactionRepository.findAll(filtre.toSpecification(), Sort.by("id")).stream()
                .filter(t -> t.getCompte().getId().equals(courant.getId()) || t.getCompte().getId().equals(livret.getId()))
                .map(Transaction::getLibelle)
                .toList();
    }

    private static Compte compte(String libelle, String code) {
        Compte compte = new Compte();
        compte.setLibelle(libelle);
        compte.setCode(code);
        return compte;
    }

    private void enregistrer(String libelle, String montant, String date, Compte compte, Categorie categorie,
                             String commentaire) {
        transactionRepository.save(new Transaction(null, libelle, new BigDecimal(montant), LocalDate.parse(date),
                compte, categorie, commentaire));
    }

}
