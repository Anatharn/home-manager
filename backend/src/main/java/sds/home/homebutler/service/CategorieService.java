package sds.home.homebutler.service;

import org.springframework.stereotype.Service;

import sds.home.homebutler.model.Categorie;
import sds.home.homebutler.repository.CategorieRepository;

import java.text.Collator;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@Service
public class CategorieService {

    private final CategorieRepository categorieRepository;

    public CategorieService(CategorieRepository categorieRepository) {
        this.categorieRepository = categorieRepository;
    }

    public List<Categorie> findAll() {
        // Tri en Java plutôt qu'en SQL : le Collator français ignore la casse et les accents
        // ("Électricité" se range avec les "E"), quel que soit le classement de la base.
        Collator collator = Collator.getInstance(Locale.FRENCH);
        collator.setStrength(Collator.PRIMARY);
        return categorieRepository.findAll().stream()
                .sorted(Comparator.comparing(
                        (Categorie categorie) -> categorie.getLibelle() != null ? categorie.getLibelle() : "",
                        collator))
                .toList();
    }

    public Optional<Categorie> findById(Long id) {
        return categorieRepository.findById(id);
    }

    public Categorie save(Categorie categorie) {
        return categorieRepository.save(categorie);
    }

    public void deleteById(Long id) {
        categorieRepository.deleteById(id);
    }

}
