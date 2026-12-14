<script setup>
import { computed, onBeforeUnmount, onMounted, reactive, ref, watch } from "vue";
import apiClient from "../api/client";
import { useCategoriesStore } from "../stores/categories";
import { useComptesStore } from "../stores/comptes";
import { messageFromError } from "../utils/errors";

// Nombre maximum de transactions chargées pour le graphique (limite Spring par défaut).
const TAILLE_MAX = 2000;

const SANS_CATEGORIE = { id: "aucune", libelle: "Sans catégorie", couleur: "#9A968C" };

const comptesStore = useComptesStore();
const categoriesStore = useCategoriesStore();

function isoDate(date) {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, "0");
  const d = String(date.getDate()).padStart(2, "0");
  return `${y}-${m}-${d}`;
}

function ilYaMois(nb) {
  const date = new Date();
  date.setMonth(date.getMonth() - nb);
  return date;
}

const filtres = reactive({
  dateDebut: isoDate(ilYaMois(3)),
  dateFin: isoDate(new Date()),
  compteId: "",
});

const transactions = ref([]);
const totalElements = ref(0);
const loading = ref(false);
const error = ref(null);

async function charger() {
  loading.value = true;
  error.value = null;
  try {
    const params = new URLSearchParams();
    params.set("size", TAILLE_MAX);
    params.set("sort", "dateOperation,desc");
    if (filtres.dateDebut) params.set("dateDebut", filtres.dateDebut);
    if (filtres.dateFin) params.set("dateFin", filtres.dateFin);
    if (filtres.compteId) params.set("compteId", filtres.compteId);
    const response = await apiClient.get("/transactions", { params });
    transactions.value = response.data.content;
    totalElements.value = response.data.page.totalElements;
  } catch (err) {
    error.value = messageFromError(err, "Impossible de charger les transactions.");
  } finally {
    loading.value = false;
  }
}

onMounted(() => {
  if (!comptesStore.comptes.length) comptesStore.fetchComptes();
  if (!categoriesStore.categories.length) categoriesStore.fetchCategories();
  charger();
});

watch(filtres, charger);

// ---- Géométrie --------------------------------------------------------------

const conteneur = ref(null);
const largeur = ref(800);
let observer = null;

onMounted(() => {
  observer = new ResizeObserver(([entry]) => {
    largeur.value = Math.max(320, Math.floor(entry.contentRect.width));
  });
  if (conteneur.value) observer.observe(conteneur.value);
});
onBeforeUnmount(() => observer?.disconnect());

const HAUTEUR = 560;
const MARGE = { haut: 16, droite: 24, bas: 36, gauche: 72 };

function categorieDe(transaction) {
  const id = transaction.categorie?.id;
  if (!id) return SANS_CATEGORIE;
  const categorie = categoriesStore.categories.find((c) => c.id === id) ?? transaction.categorie;
  return {
    id,
    libelle: categorie.libelle ?? `Catégorie ${id}`,
    couleur: categorie.couleur || SANS_CATEGORIE.couleur,
  };
}

const tousLesPoints = computed(() =>
  transactions.value
    .filter((t) => t.dateOperation)
    .map((t) => ({
      ...t,
      montantNum: Number(t.montant ?? 0),
      temps: new Date(`${t.dateOperation}T00:00:00`).getTime(),
      cat: categorieDe(t),
    })),
);

// Catégories présentes sur la période, dans l'ordre de la page Catégories ("Sans catégorie" en dernier).
const categoriesPresentes = computed(() => {
  const parId = new Map();
  for (const p of tousLesPoints.value) {
    if (!parId.has(p.cat.id)) parId.set(p.cat.id, { ...p.cat, nb: 0 });
    parId.get(p.cat.id).nb += 1;
  }
  const ordre = new Map(categoriesStore.categories.map((c, i) => [c.id, i]));
  return [...parId.values()].sort((a, b) => {
    const ia = a.id === SANS_CATEGORIE.id ? 1e9 : (ordre.get(a.id) ?? 1e9 - 1);
    const ib = b.id === SANS_CATEGORIE.id ? 1e9 : (ordre.get(b.id) ?? 1e9 - 1);
    return ia - ib || a.libelle.localeCompare(b.libelle, "fr");
  });
});

// Catégories masquées via la légende.
const masquees = ref(new Set());

function basculer(id) {
  const suivant = new Set(masquees.value);
  if (suivant.has(id)) suivant.delete(id);
  else suivant.add(id);
  masquees.value = suivant;
}

function toutAfficher() {
  masquees.value = new Set();
}

function toutMasquer() {
  masquees.value = new Set(categoriesPresentes.value.map((c) => c.id));
}

const points = computed(() => tousLesPoints.value.filter((p) => !masquees.value.has(p.cat.id)));

// Pas "agréable" (1, 2, 5 × 10^n) pour environ `nb` graduations.
function pasAgreable(etendue, nb) {
  const brut = etendue / nb;
  const puissance = 10 ** Math.floor(Math.log10(brut));
  const ratio = brut / puissance;
  const facteur = ratio <= 1 ? 1 : ratio <= 2 ? 2 : ratio <= 5 ? 5 : 10;
  return facteur * puissance;
}

// Axe des ordonnées : le montant, zéro toujours inclus, crédits en haut.
const echelleY = computed(() => {
  const montants = points.value.map((p) => p.montantNum);
  let min = Math.min(0, ...montants);
  let max = Math.max(0, ...montants);
  if (min === max) max = min + 100;
  const pas = pasAgreable(max - min, 6);
  min = Math.floor(min / pas) * pas;
  max = Math.ceil(max / pas) * pas;
  const graduations = [];
  for (let v = min; v <= max + pas / 2; v += pas) graduations.push(Math.round(v * 100) / 100);
  const y0 = MARGE.haut;
  const y1 = HAUTEUR - MARGE.bas;
  const vers = (v) => y1 - ((v - min) / (max - min)) * (y1 - y0);
  return { vers, graduations };
});

// Axe des abscisses : le temps, le plus ancien à gauche.
const echelleX = computed(() => {
  const debut = filtres.dateDebut
    ? new Date(`${filtres.dateDebut}T00:00:00`).getTime()
    : Math.min(...points.value.map((p) => p.temps), Date.now());
  const fin = filtres.dateFin
    ? new Date(`${filtres.dateFin}T00:00:00`).getTime()
    : Math.max(...points.value.map((p) => p.temps), Date.now());
  const etendue = Math.max(fin - debut, 24 * 3600 * 1000);
  const x0 = MARGE.gauche;
  const x1 = largeur.value - MARGE.droite;
  const vers = (t) => x0 + ((t - debut) / etendue) * (x1 - x0);

  // Graduations : un repère par mois, espacé selon la période et la largeur disponible.
  const mois = etendue / (30.44 * 24 * 3600 * 1000);
  const reperesMax = Math.max(2, Math.floor((x1 - x0) / 70));
  const pasMois = [1, 2, 3, 6, 12].find((p) => mois / p <= reperesMax) ?? 12;
  const graduations = [];
  const curseur = new Date(debut);
  curseur.setDate(1);
  curseur.setHours(0, 0, 0, 0);
  if (curseur.getTime() < debut) curseur.setMonth(curseur.getMonth() + 1);
  while (curseur.getTime() <= fin) {
    if (curseur.getMonth() % pasMois === 0) graduations.push(curseur.getTime());
    curseur.setMonth(curseur.getMonth() + 1);
  }
  return { vers, graduations };
});

// Une ligne par catégorie, reliant ses transactions dans l'ordre chronologique.
const series = computed(() => {
  const parId = new Map();
  for (const p of points.value) {
    if (!parId.has(p.cat.id)) parId.set(p.cat.id, []);
    parId.get(p.cat.id).push(p);
  }
  return categoriesPresentes.value
    .filter((c) => parId.has(c.id))
    .map((c) => {
      const pts = parId.get(c.id).slice().sort((a, b) => a.temps - b.temps || a.id - b.id);
      const d = pts
        .map((p, i) => `${i ? "L" : "M"}${echelleX.value.vers(p.temps).toFixed(1)},${echelleY.value.vers(p.montantNum).toFixed(1)}`)
        .join(" ");
      return { ...c, points: pts, d };
    });
});

// Catégorie mise en avant (survol d'un point ou d'une entrée de légende).
const survolLegende = ref(null);
const categorieActive = computed(() => survolLegende.value ?? survol.value?.cat.id ?? null);

const formatMois = new Intl.DateTimeFormat("fr-FR", { month: "short", year: "2-digit" });
const formatJour = new Intl.DateTimeFormat("fr-FR", { day: "2-digit", month: "long", year: "numeric" });
const formatEuro = new Intl.NumberFormat("fr-FR", { style: "currency", currency: "EUR" });
const formatAxe = new Intl.NumberFormat("fr-FR", { maximumFractionDigits: 0 });

const totaux = computed(() => {
  let credits = 0;
  let debits = 0;
  for (const p of points.value) {
    if (p.montantNum >= 0) credits += p.montantNum;
    else debits += p.montantNum;
  }
  return { credits, debits };
});

// ---- Survol -----------------------------------------------------------------

const survol = ref(null);

function survoler(point) {
  survol.value = point;
}

const metaSurvol = computed(() => {
  const t = survol.value;
  if (!t) return "";
  const compte = comptesStore.comptes.find((c) => c.id === t.compte?.id) ?? t.compte;
  return compte?.libelle ?? "";
});

const infobulle = computed(() => {
  if (!survol.value) return null;
  const y = echelleY.value.vers(survol.value.montantNum);
  const x = echelleX.value.vers(survol.value.temps);
  const aGauche = x > largeur.value / 2;
  return {
    style: {
      top: `${y}px`,
      left: aGauche ? "auto" : `${x + 12}px`,
      right: aGauche ? `${largeur.value - x + 12}px` : "auto",
    },
  };
});
</script>

<template>
  <header class="page-header">
    <h1>Graphiques</h1>
  </header>

  <div class="filtres">
    <label>
      Du
      <input v-model="filtres.dateDebut" type="date" class="filtre-input" />
    </label>
    <label>
      Au
      <input v-model="filtres.dateFin" type="date" class="filtre-input" />
    </label>
    <label>
      Compte
      <select v-model="filtres.compteId" class="filtre-input">
        <option value="">Tous les comptes</option>
        <option v-for="compte in comptesStore.comptes" :key="compte.id" :value="compte.id">
          {{ compte.libelle }}
        </option>
      </select>
    </label>
  </div>

  <p v-if="error" class="alert">{{ error }}</p>

  <section class="carte">
    <div class="carte__entete">
      <h2>Transactions</h2>
      <div class="totaux">
        <span>Débits <span class="amount amount--negative">{{ formatEuro.format(totaux.debits) }}</span></span>
        <span>Crédits <span class="amount amount--positive">{{ formatEuro.format(totaux.credits) }}</span></span>
      </div>
    </div>

    <div v-if="categoriesPresentes.length" class="legende">
      <button
        v-for="c in categoriesPresentes"
        :key="c.id"
        type="button"
        class="legende__item"
        :class="{ 'legende__item--masquee': masquees.has(c.id) }"
        :aria-pressed="!masquees.has(c.id)"
        :title="masquees.has(c.id) ? 'Afficher' : 'Masquer'"
        @click="basculer(c.id)"
        @mouseenter="survolLegende = masquees.has(c.id) ? null : c.id"
        @mouseleave="survolLegende = null"
      >
        <span class="pastille" :style="{ background: c.couleur }"></span>
        {{ c.libelle }}
        <span class="legende__nb">{{ c.nb }}</span>
      </button>
      <span class="legende__actions">
        <button type="button" class="lien" @click="toutAfficher">Tout afficher</button>
        ·
        <button type="button" class="lien" @click="toutMasquer">Tout masquer</button>
      </span>
    </div>

    <p v-if="totalElements > transactions.length" class="muted">
      {{ transactions.length }} transactions affichées sur {{ totalElements }} : réduisez la période pour tout voir.
    </p>

    <div ref="conteneur" class="graphique" :class="{ 'graphique--chargement': loading }">
      <svg :width="largeur" :height="HAUTEUR" role="img" aria-label="Transactions : date en abscisse, montant en ordonnée">
        <!-- Graduations des montants -->
        <g class="axe">
          <g v-for="v in echelleY.graduations" :key="`y${v}`">
            <line class="grille" :x1="MARGE.gauche" :x2="largeur - MARGE.droite" :y1="echelleY.vers(v)" :y2="echelleY.vers(v)" />
            <text :x="MARGE.gauche - 10" :y="echelleY.vers(v)" text-anchor="end" dominant-baseline="middle">
              {{ formatAxe.format(v) }} €
            </text>
          </g>
        </g>

        <!-- Grille temporelle -->
        <g class="axe">
          <g v-for="t in echelleX.graduations" :key="`x${t}`">
            <line class="grille" :x1="echelleX.vers(t)" :x2="echelleX.vers(t)" :y1="MARGE.haut" :y2="HAUTEUR - MARGE.bas" />
            <text :x="echelleX.vers(t)" :y="HAUTEUR - MARGE.bas + 20" text-anchor="middle">
              {{ formatMois.format(t) }}
            </text>
          </g>
        </g>

        <!-- Ligne du zéro -->
        <line class="zero" :x1="MARGE.gauche" :x2="largeur - MARGE.droite" :y1="echelleY.vers(0)" :y2="echelleY.vers(0)" />

        <!-- Une série par catégorie : ligne puis points -->
        <g
          v-for="s in series"
          :key="s.id"
          class="serie"
          :class="{ 'serie--estompee': categorieActive !== null && categorieActive !== s.id }"
        >
          <path class="serie__ligne" :d="s.d" :stroke="s.couleur" />
          <g v-for="p in s.points" :key="p.id" @mouseenter="survoler(p)" @mouseleave="survoler(null)">
            <circle class="cible" :cx="echelleX.vers(p.temps)" :cy="echelleY.vers(p.montantNum)" r="10" />
            <circle
              class="point"
              :class="{ 'point--actif': survol?.id === p.id }"
              :cx="echelleX.vers(p.temps)"
              :cy="echelleY.vers(p.montantNum)"
              :fill="s.couleur"
              r="4.5"
            />
          </g>
        </g>
      </svg>

      <div v-if="survol" class="infobulle" :style="infobulle.style">
        <div class="infobulle__date">{{ formatJour.format(survol.temps) }}</div>
        <div class="infobulle__libelle">{{ survol.libelle }}</div>
        <div class="infobulle__categorie">
          <span class="pastille" :style="{ background: survol.cat.couleur }"></span>
          {{ survol.cat.libelle }}
        </div>
        <div
          class="amount infobulle__montant"
          :class="survol.montantNum < 0 ? 'amount--negative' : 'amount--positive'"
        >
          {{ formatEuro.format(survol.montantNum) }}
        </div>
        <div v-if="metaSurvol" class="infobulle__meta">{{ metaSurvol }}</div>
      </div>

      <p v-if="!loading && !points.length" class="graphique__vide muted">Aucune transaction sur cette période.</p>
    </div>
  </section>
</template>

<style scoped>
.filtres {
  display: flex;
  gap: 16px;
  align-items: flex-end;
  margin-bottom: 20px;
}

.filtres label {
  display: flex;
  flex-direction: column;
  gap: 4px;
  font-size: 12px;
  color: var(--color-ink-soft);
}

.filtre-input {
  font: inherit;
  font-size: 14px;
  padding: 6px 8px;
  border: 1px solid var(--color-line);
  border-radius: 4px;
  background: var(--color-paper-raised);
  color: var(--color-ink);
}

.carte {
  background: var(--color-paper-raised);
  border: 1px solid var(--color-line);
  border-radius: 6px;
  padding: 20px 24px;
}

.carte__entete {
  display: flex;
  justify-content: space-between;
  align-items: baseline;
  margin-bottom: 12px;
}

.carte__entete h2 {
  margin: 0;
  font-family: var(--font-display);
  font-size: 18px;
  font-weight: 500;
}

.totaux {
  display: flex;
  gap: 20px;
  font-size: 13px;
  color: var(--color-ink-soft);
}

.legende {
  display: flex;
  flex-wrap: wrap;
  align-items: center;
  gap: 6px;
  margin-bottom: 12px;
  font-size: 13px;
}

.legende__item {
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 3px 10px;
  border: 1px solid var(--color-line);
  border-radius: 999px;
  background: var(--color-paper-raised);
  color: var(--color-ink);
  font-size: 13px;
}

.legende__item:hover {
  border-color: var(--color-ink-soft);
}

.legende__item--masquee {
  color: var(--color-ink-soft);
  text-decoration: line-through;
  opacity: 0.6;
}

.legende__item--masquee .pastille {
  background: transparent !important;
  box-shadow: inset 0 0 0 1.5px var(--color-ink-soft);
}

.legende__nb {
  color: var(--color-ink-soft);
  font-size: 12px;
  font-variant-numeric: tabular-nums;
}

.legende__actions {
  margin-left: 6px;
  color: var(--color-ink-soft);
  font-size: 12px;
}

.lien {
  border: none;
  background: none;
  padding: 0;
  color: var(--color-ink-soft);
  font-size: 12px;
  text-decoration: underline;
}

.lien:hover {
  color: var(--color-ink);
}

.pastille {
  display: inline-block;
  width: 9px;
  height: 9px;
  border-radius: 50%;
  flex-shrink: 0;
}

.serie {
  transition: opacity 0.15s;
}

.serie--estompee {
  opacity: 0.12;
}

.serie__ligne {
  fill: none;
  stroke-width: 2;
  stroke-linejoin: round;
  stroke-linecap: round;
  opacity: 0.75;
  pointer-events: none;
}

.infobulle__categorie {
  display: flex;
  align-items: center;
  gap: 6px;
  font-size: 12px;
  color: var(--color-ink);
}

.graphique {
  position: relative;
  width: 100%;
}

.graphique--chargement {
  opacity: 0.5;
}

.graphique svg {
  display: block;
}

.axe text {
  font-size: 11px;
  fill: var(--color-ink-soft);
  font-variant-numeric: tabular-nums;
}

.grille {
  stroke: var(--color-line);
  stroke-width: 1;
  opacity: 0.6;
}

.zero {
  stroke: var(--color-ink-soft);
  stroke-width: 1.5;
}

.cible {
  fill: transparent;
  cursor: pointer;
}

.point {
  stroke: var(--color-paper-raised);
  stroke-width: 2;
  pointer-events: none;
}

.point--actif {
  stroke: var(--color-ink);
}

.infobulle {
  position: absolute;
  transform: translateY(-50%);
  background: var(--color-paper-raised);
  border: 1px solid var(--color-line);
  border-radius: 6px;
  box-shadow: 0 4px 14px rgba(30, 29, 27, 0.12);
  padding: 8px 12px;
  font-size: 13px;
  pointer-events: none;
  max-width: 280px;
  z-index: 1;
}

.infobulle__date,
.infobulle__meta {
  color: var(--color-ink-soft);
  font-size: 12px;
}

.infobulle__libelle {
  color: var(--color-ink);
  font-weight: 500;
}

.infobulle__montant {
  font-size: 14px;
}

.graphique__vide {
  position: absolute;
  inset: 0;
  display: flex;
  align-items: center;
  justify-content: center;
  margin: 0;
}
</style>
