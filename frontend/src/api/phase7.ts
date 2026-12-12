import type { AxiosError } from 'axios'
import { api } from './client'

// ---------------------------------------------------------------- coffre-fort
export type TypeDocument = 'ordonnance' | 'compte_rendu' | 'resultat_examen' | 'convocation' | 'resume_personnel' | 'autre'
export const TYPES_DOCUMENT: TypeDocument[] = ['ordonnance', 'compte_rendu', 'resultat_examen', 'convocation', 'autre']

export type Doc = {
  id: number; nom: string; typeDocument: TypeDocument; categorie: string | null; description: string | null
  dateDocument: string | null; nomFichier: string; typeMime: string; tailleOctets: number
  origine: 'import' | 'photo' | 'genere'; evenementId: number | null; createdAt: string
}
export type InfosDocument = {
  nom: string; typeDocument: string; categorie?: string; description?: string; dateDocument?: string
}

export const listerDocuments = async (q: string, type: string) =>
  (await api.get<Doc[]>('/documents', { params: { q: q || undefined, type: type || undefined, limit: 200 } })).data
export const lireDocument = async (id: number) => (await api.get<Doc>(`/documents/${id}`)).data

export async function envoyerDocument(fichier: File, infos: InfosDocument, origine: 'import' | 'photo') {
  const f = new FormData()
  f.append('fichier', fichier, fichier.name)
  f.append('nom', infos.nom)
  f.append('typeDocument', infos.typeDocument)
  f.append('origine', origine)
  if (infos.categorie) f.append('categorie', infos.categorie)
  if (infos.description) f.append('description', infos.description)
  if (infos.dateDocument) f.append('dateDocument', infos.dateDocument)
  return (await api.post<Doc>('/documents', f)).data // le navigateur ajoute lui-meme le bon Content-Type
}
export const modifierDocument = async (id: number, infos: InfosDocument) => (await api.put<Doc>(`/documents/${id}`, infos)).data
export const supprimerDocument = async (id: number) => api.delete(`/documents/${id}`)

/** Le fichier ne se lit que par cet appel (jeton + verification du proprietaire) : jamais par une adresse publique. */
export const fichierDocument = async (id: number, enLigne = false) =>
  (await api.get<Blob>(`/documents/${id}/fichier`, { params: { inline: enLigne }, responseType: 'blob' })).data

export async function telechargerDocument(d: Doc) {
  const a = document.createElement('a')
  a.href = URL.createObjectURL(await fichierDocument(d.id))
  a.download = d.nomFichier
  a.click()
  URL.revokeObjectURL(a.href)
}

// ---------------------------------------------------------------- OCR
export type DonneesOcr = { date: string | null; professionnel: string | null; texte: string | null }
export type Ocr = {
  id: number; documentId: number; statut: 'a_verifier' | 'confirmee' | 'rejetee'; scoreConfiance: number | null
  texteBrut: string | null; donneesExtraites: DonneesOcr | null; champsIncertains: string[]
  donneesCorrigees: DonneesOcr | null; dateConfirmation: string | null; createdAt: string; avertissement: string | null
}

export const lancerOcr = async (documentId: number) => (await api.post<Ocr>(`/documents/${documentId}/ocr`)).data

/** null quand le document n'a encore jamais ete lu (le serveur repond 404). */
export async function derniereLectureOcr(documentId: number) {
  try {
    return (await api.get<Ocr>(`/documents/${documentId}/ocr`)).data
  } catch (e) {
    if ((e as AxiosError).response?.status === 404) return null
    throw e
  }
}
export const confirmerOcr = async (id: number, d: DonneesOcr) => (await api.post<Ocr>(`/ocr/${id}/confirmation`, d)).data
export const rejeterOcr = async (id: number) => (await api.post<Ocr>(`/ocr/${id}/rejet`)).data

// ---------------------------------------------------------------- assistant
export type Message = { id: number; role: 'patiente' | 'assistant'; contenu: string; validePatiente: boolean | null; createdAt: string }
export type Conversation = { id: number; titre: string | null; createdAt: string; messages: Message[] | null }
export type Echange = { question: Message; reponse: Message; refus: boolean }
export type Partage = 'symptomes' | 'rendez_vous' | 'parcours'

export const listerConversations = async () => (await api.get<Conversation[]>('/assistant/conversations')).data
export const creerConversation = async () => (await api.post<Conversation>('/assistant/conversations', {})).data
export const lireConversation = async (id: number) => (await api.get<Conversation>(`/assistant/conversations/${id}`)).data
export const supprimerConversation = async (id: number) => api.delete(`/assistant/conversations/${id}`)
export const envoyerMessage = async (conversationId: number, contenu: string, partager: Partage[]) =>
  (await api.post<Echange>(`/assistant/conversations/${conversationId}/messages`, { contenu, partager })).data
export const validerSynthese = async (messageId: number, valide: boolean) =>
  (await api.post<Message>(`/assistant/messages/${messageId}/validation`, { valide })).data
