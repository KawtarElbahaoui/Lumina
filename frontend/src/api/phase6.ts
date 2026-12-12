import { api } from './client'
import type { Rdv, Symptome } from './types'

export type ZoneCarte = {
  zoneId: number; code: string; libelleFr: string; libelleAr: string | null; nombre: number
  intensiteMoyenne: number | null; intensiteMax: number | null; dernierRessenti: string | null
}
export type NouveauSymptome = { typeSymptome: string; intensite?: number | null; commentaire?: string; zoneCorporelleId?: number }
export type Note = {
  id: number; statut: 'en_attente' | 'validee' | 'annulee'; dureeSecondes: number | null; langueDetectee: string | null
  transcriptionBrute: string | null; transcriptionCorrigee: string | null; createdAt: string
  avertissement: string | null; symptomeId: number | null
}
export type Question = { id: number; texte: string; ordre: number; abordee: boolean }
export type ResumeConsultation = { rendezVous: Rdv; nbQuestions: number; notesPresentes: boolean }
export type Consultation = {
  rendezVous: Rdv; notesPersonnelles: string | null; questions: Question[]; symptomesRecents: Symptome[]; joursSymptomes: number
}
export type Resume = {
  id: number; periodeDebut: string; periodeFin: string; rubriques: string[]; statut: 'apercu' | 'valide'
  generatedAt: string; dateValidation: string | null; documentId: number | null
}
export type DemandeResume = { periodeDebut: string; periodeFin: string; rubriques: string[]; rendezVousId?: number }

// consentements
export const lireConsentements = async () => (await api.get<Record<string, boolean>>('/consentements')).data
export const changerConsentement = async (type: string, accorde: boolean) => (await api.put(`/consentements/${type}`, { accorde })).data

// journal vocal
export const listerNotes = async (statut: string) => (await api.get<Note[]>('/notes-vocales', { params: { statut, limit: 10 } })).data
export async function envoyerAudio(audio: Blob, langue: string, dureeSecondes: number) {
  const f = new FormData()
  f.append('audio', audio, 'note')
  f.append('langue', langue)
  f.append('dureeSecondes', String(dureeSecondes))
  return (await api.post<Note>('/notes-vocales', f)).data // le navigateur ajoute lui-meme le bon Content-Type
}
export const validerNote = async (id: number, transcription: string, langue: string, symptome?: NouveauSymptome) =>
  (await api.post<Note>(`/notes-vocales/${id}/validation`, { transcription, langue, symptome })).data
export const annulerNote = async (id: number) => (await api.post<Note>(`/notes-vocales/${id}/annulation`)).data

// carte corporelle
export const resumeCarte = async (du?: string) => (await api.get<ZoneCarte[]>('/carte-corporelle/resume', { params: { du } })).data
export const ressentisZone = async (zoneId: number) => (await api.get<Symptome[]>(`/carte-corporelle/zones/${zoneId}/symptomes`)).data

// consultations
export const listerConsultations = async () => (await api.get<ResumeConsultation[]>('/consultations', { params: { limit: 200 } })).data
export const lireConsultation = async (rdvId: number) => (await api.get<Consultation>(`/consultations/${rdvId}`)).data
export const enregistrerNotes = async (rdvId: number, notesPersonnelles: string) =>
  (await api.put<Consultation>(`/consultations/${rdvId}/notes`, { notesPersonnelles })).data
export const ajouterQuestion = async (rdvId: number, texte: string) => (await api.post<Question>(`/consultations/${rdvId}/questions`, { texte })).data
export const modifierQuestion = async (rdvId: number, id: number, abordee: boolean) =>
  (await api.put<Question>(`/consultations/${rdvId}/questions/${id}`, { abordee })).data
export const supprimerQuestion = async (rdvId: number, id: number) => api.delete(`/consultations/${rdvId}/questions/${id}`)

// resume PDF
export const listerResumes = async () => (await api.get<Resume[]>('/resumes')).data
export const creerApercu = async (d: DemandeResume) => (await api.post<Resume>('/resumes/apercu', d)).data
export const validerResume = async (id: number) => (await api.post<Resume>(`/resumes/${id}/validation`)).data
export const supprimerResume = async (id: number) => api.delete(`/resumes/${id}`)
export const listerRdv = async () => (await api.get<Rdv[]>('/rendez-vous', { params: { limit: 200 } })).data
export const pdf = async (id: number, apercu: boolean) =>
  (await api.get<Blob>(`/resumes/${id}/${apercu ? 'apercu' : 'pdf'}`, { responseType: 'blob' })).data

/** Une erreur sur une reponse "blob" arrive en JSON a l'interieur d'un blob : on en lit le message. */
export async function messageErreurBlob(e: unknown): Promise<string | null> {
  const data = (e as { response?: { data?: unknown } }).response?.data
  if (data instanceof Blob) {
    try { return (JSON.parse(await data.text()) as { erreur?: string }).erreur ?? null } catch { return null }
  }
  return null
}
