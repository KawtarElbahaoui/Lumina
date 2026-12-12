/**
 * Plan de preparation automatique d'une etape du parcours.
 * Les taches sont deduites du TYPE et de la DATE de l'etape (J-3, J-2, J-1) : elles sont organisationnelles, jamais medicales.
 * Certaines se cochent toutes seules quand les donnees de la patiente le montrent (document ajoute, symptome note).
 */
export type Auto = 'documents' | 'symptomes'
export type Tache = { id: string; cle: string; echeance: string; lien?: string; auto?: Auto }
export type Etat = 'faite' | 'en_retard' | 'aujourdhui' | 'a_venir'

/** Ajoute n jours a une date ISO (AAAA-MM-JJ), sans decalage de fuseau. */
export function ajouterJours(iso: string, n: number): string {
  const [a, m, j] = iso.slice(0, 10).split('-').map(Number)
  return new Date(Date.UTC(a, m - 1, j + n)).toISOString().slice(0, 10)
}

const COMMUNES: [string, number, string?, Auto?][] = [
  ['documents', -3, '/documents', 'documents'],
  ['questions', -3, '/consultations'],
  ['trajet', -2],
  ['symptomes', -1, '/suivi', 'symptomes'],
  ['verifier', -1],
]
const SPECIFIQUES: Record<string, [string, number][]> = {
  seance_traitement: [['affaires', -1]],
  hospitalisation: [['affaires', -1]],
  examen: [['consignes', -2]],
  consultation: [['resultats', -2]],
  suivi: [['resultats', -2]],
}

export function planPreparation(e: { id: number; type: string; dateEvenement: string }): Tache[] {
  const base = [...COMMUNES, ...(SPECIFIQUES[e.type] ?? []).map(([c, o]) => [c, o] as [string, number])]
  return base
    .map(([cle, offset, lien, auto]) => ({ id: `${e.id}:${cle}`, cle, echeance: ajouterJours(e.dateEvenement, offset), lien, auto }))
    .sort((x, y) => x.echeance.localeCompare(y.echeance) || x.cle.localeCompare(y.cle))
}

export function etatTache(t: Tache, faite: boolean, aujourdhui: string): Etat {
  if (faite) return 'faite'
  return t.echeance < aujourdhui ? 'en_retard' : t.echeance === aujourdhui ? 'aujourdhui' : 'a_venir'
}

/** Premiere tache non faite : d'abord celles en retard, puis la plus proche. */
export function prochaineAction(taches: Tache[], faites: Set<string>): Tache | null {
  return taches.filter((t) => !faites.has(t.id)).sort((a, b) => a.echeance.localeCompare(b.echeance))[0] ?? null
}
