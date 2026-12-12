import { api } from './client'
import type { Symptome } from './types'

export type Stats = {
  total: number; typesDistincts: number; intensiteMoyenne: number | null; recurrents: number; enCours: number
  joursAvecEntree: number; totalPrecedent: number; intensiteMoyennePrecedente: number | null
}
export type Part = { type: string; libelle: string | null; nombre: number; pourcentage: number }
export type CarteAnalyse = {
  id: 'changement' | 'lendemain' | 'episode' | 'pente' | 'inhabituels' | 'semaine' | 'serie' | 'apres_evenement' | 'regularite' | 'tendance' | 'pic' | 'moment' | 'ensemble' | 'zone' | 'evolution' | 'action'
  cle: string; params: Record<string, unknown> | null; actions: string[] | null
}
export type JourSerie = { date: string; nombre: number; intensiteMax: number | null }
export type SymptomeStat = {
  type: string; libelle: string | null; nombre: number; jours: number; intensiteMoyenne: number | null; intensiteMax: number | null
  precedente: number | null; etat: 'hausse' | 'baisse' | 'stable' | 'nouveau' | null; enCours: boolean
}
export type PointAborder = { id: 'en_cours' | 'nouveau' | 'hausse' | 'recurrent' | 'pic'; params: Record<string, unknown> | null }
export type Synthese = {
  serie: JourSerie[]; symptomes: SymptomeStat[]
  nouveaux: { type: string; libelle: string | null }[]; disparus: { type: string; libelle: string | null }[]
  aborder: PointAborder[]; conseils: { type: 'fatigue' | 'douleur' | 'nausee' | 'sommeil'; alertes: ('intense' | 'hausse' | 'longue')[] }[]; completude: { total: number; avecIntensite: number; avecZone: number; avecDuree: number }
}
export type Analyse = { du: string; au: string; jours: number; stats: Stats; repartition: Part[]; cartes: CarteAnalyse[]; synthese: Synthese }

export const lireAnalyse = async (du: string, au: string) => (await api.get<Analyse>('/suivi/analyse', { params: { du, au } })).data

/** Toutes les declarations d'une periode (pages de 200, 1000 au plus). Sans dates : tout l'historique. */
export async function chargerSymptomes(du?: string, au?: string, type?: string): Promise<Symptome[]> {
  const tout: Symptome[] = []
  for (let offset = 0; offset < 1000; offset += 200) {
    const page = (await api.get<Symptome[]>('/symptomes', { params: { du, au, type: type || undefined, limit: 200, offset } })).data
    tout.push(...page)
    if (page.length < 200) break
  }
  return tout
}

export type SymptomeSaisie = {
  typeSymptome: string; typeAutre?: string | null; intensite?: number | null; dureeMinutes?: number | null
  enCours: boolean; zoneCorporelleId?: number | null; dateObservation?: string | null; commentaire?: string | null
}
export const enregistrerSymptome = async (id: number | undefined, s: SymptomeSaisie) =>
  (id ? await api.put<Symptome>(`/symptomes/${id}`, s) : await api.post<Symptome>('/symptomes', s)).data
export const supprimerSymptome = async (id: number) => api.delete(`/symptomes/${id}`)

export type Proposition = {
  typeSymptome: string; intensite: number | null; dureeMinutes: number | null; enCours: boolean
  zoneCorporelleId: number | null; dateObservation: string | null; extrait: string
}
export const extraireSymptomes = async (texte: string) => (await api.post<Proposition[]>('/suivi/extraction', { texte })).data
export const validerNoteAvecSymptomes = async (id: number, transcription: string, langue: string, symptomes: SymptomeSaisie[]) =>
  (await api.post(`/notes-vocales/${id}/validation`, { transcription, langue, symptomes })).data
