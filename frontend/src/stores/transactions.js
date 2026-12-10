import { defineStore } from "pinia";
import apiClient from "../api/client";
import { messageFromError } from "../utils/errors";

const TRI_DEFAUT = ["dateOperation,desc", "id,desc"];

export const useTransactionsStore = defineStore("transactions", {
  state: () => ({
    transactions: [], // contenu de la page courante uniquement
    page: 0,
    size: 10,
    totalPages: 0,
    totalElements: 0,
    compteId: null,
    filtres: {}, // filtres des entêtes du tableau (voir fetchPage)
    loading: false,
    error: null,
  }),

  actions: {
    // Charge une page de transactions (paginé côté serveur : on n'envoie jamais tout
    // l'historique au front). Mémorise le contexte (compteId/page/size/filtres) pour permettre
    // un refetch() après création/modification/suppression.
    // filtres : { dateDebut, dateFin, compteId, libelle, categorieId, sansCategorie,
    // commentaire, montantMin, montantMax }, tous optionnels ; appliqués côté serveur avant
    // la pagination. Le compteId des filtres ne sert que sur la vue globale : sur la vue d'un
    // compte, c'est le compteId de la route qui s'applique.
    async fetchPage({ compteId = null, page = 0, size = this.size, filtres = this.filtres } = {}) {
      this.loading = true;
      this.error = null;
      this.compteId = compteId;
      this.page = page;
      this.size = size;
      this.filtres = { ...filtres };
      try {
        const params = new URLSearchParams();
        params.set("page", page);
        params.set("size", size);
        TRI_DEFAUT.forEach((tri) => params.append("sort", tri));
        Object.entries(filtres).forEach(([cle, valeur]) => {
          if (valeur !== null && valeur !== undefined && String(valeur).trim() !== "") {
            params.set(cle, String(valeur).trim());
          }
        });
        if (compteId) params.set("compteId", compteId);

        const response = await apiClient.get("/transactions", { params });
        this.transactions = response.data.content;
        this.totalPages = response.data.page.totalPages;
        this.totalElements = response.data.page.totalElements;
      } catch (err) {
        this.error = messageFromError(err, "Impossible de charger les transactions.");
      } finally {
        this.loading = false;
      }
    },

    refetch() {
      return this.fetchPage({ compteId: this.compteId, page: this.page, size: this.size, filtres: this.filtres });
    },

    async createTransaction(transaction) {
      const response = await apiClient.post("/transactions", transaction);
      return response.data;
    },

    async updateTransaction(id, transaction) {
      const response = await apiClient.put(`/transactions/${id}`, transaction);
      return response.data;
    },

    async deleteTransaction(id) {
      await apiClient.delete(`/transactions/${id}`);
    },

    // Récupère l'historique complet d'UN compte (hors pagination affichée), pour les besoins
    // ponctuels où il faut vraiment tout voir (ex. choisir une transaction existante à lier à
    // un chèque). Ne touche pas à l'état paginé de la page en cours.
    async fetchToutesPourCompte(compteId) {
      const params = new URLSearchParams();
      params.set("compteId", compteId);
      params.set("size", 1000);
      params.set("sort", "dateOperation,desc");
      const response = await apiClient.get("/transactions", { params });
      return response.data.content;
    },
  },
});
