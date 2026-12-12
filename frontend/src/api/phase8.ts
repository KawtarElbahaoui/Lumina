import { api } from './client'

// ---------------------------------------------------------------- notifications
export type CategorieNotif = 'motivation' | 'rappel_rdv' | 'rappel_medicament' | 'evenement_association' | 'offre' | 'document' | 'parcours' | 'suivi'
/** Categories que la patiente peut activer ou couper dans ses preferences. */
export const CATEGORIES_NOTIF: CategorieNotif[] = ['rappel_rdv', 'rappel_medicament', 'motivation', 'evenement_association', 'offre']

export type Notif = {
  id: number; categorie: CategorieNotif; titre: string; corps: string
  contenuExterneId: number | null; rendezVousId: number | null; rappelMedicamentId: number | null
  datePlanifiee: string; dateEnvoi: string | null; statut: 'envoyee' | 'echec'; lue: boolean
  lien: string | null; nombreRappels: number; dateDernierRappel: string | null
}

/** Les 5 rubriques du centre de notifications. */
export type GroupeNotif = 'rdv' | 'documents' | 'rappels' | 'parcours' | 'suivi'
export const GROUPES_NOTIF: GroupeNotif[] = ['rdv', 'documents', 'rappels', 'parcours', 'suivi']
export const groupeNotif = (c: CategorieNotif): GroupeNotif =>
  c === 'rappel_rdv' ? 'rdv' : c === 'document' ? 'documents' : c === 'rappel_medicament' ? 'rappels' : c === 'suivi' ? 'suivi' : 'parcours'

/** Page a ouvrir pour une notification (son lien interne, sinon selon la categorie). */
export function destinationNotif(n: Pick<Notif, 'categorie' | 'lien'>): string {
  if (n.lien && n.lien.startsWith('/')) return n.lien
  switch (n.categorie) {
    case 'rappel_medicament': return '/rappels-medicaments'
    case 'rappel_rdv': return '/consultations'
    case 'evenement_association': case 'offre': return '/recommandations'
    case 'document': return '/documents'
    case 'suivi': return '/suivi'
    case 'parcours': return '/parcours'
    default: return '/notifications'
  }
}

export type ReglageRappel = { delaiJours: number; maxRappels: number }
export const lireReglageRappel = async () => (await api.get<ReglageRappel>('/notifications/reglage')).data
export const changerReglageRappel = async (r: ReglageRappel) => (await api.put<ReglageRappel>('/notifications/reglage', r)).data
export const listerNotifications = async (nonLues: boolean) =>
  (await api.get<Notif[]>('/notifications', { params: { nonLues, limit: 100 } })).data
export const compteurNotifications = async () => (await api.get<{ nonLues: number }>('/notifications/compteur')).data.nonLues
export const lireNotification = async (id: number) => (await api.post<Notif>(`/notifications/${id}/lecture`)).data
export const toutLire = async () => (await api.post<{ marquees: number }>('/notifications/lecture')).data

// ---------------------------------------------------------------- preferences
export type Frequence = 'faible' | 'normale' | 'quotidienne' | 'hebdomadaire'
export type Preference = { categorie: CategorieNotif; active: boolean; frequence: Frequence; delaiRappelHeures: number }
export const listerPreferences = async () => (await api.get<Preference[]>('/preferences-notification')).data
export const modifierPreference = async (categorie: string, p: Partial<Omit<Preference, 'categorie'>>) =>
  (await api.put<Preference>(`/preferences-notification/${categorie}`, p)).data

// ---------------------------------------------------------------- push
export type EtatPush = { serveurConfigure: boolean; clePublique: string | null; autorise: boolean; appareilAbonne: boolean }
export const etatPush = async () => (await api.get<EtatPush>('/push/etat')).data
export type Abonnement = { endpoint: string; p256dh: string; auth: string }
export const abonnerPush = async (a: Abonnement) => api.post('/push/abonnements', a)
export const retirerPush = async (a: Abonnement) => api.post('/push/abonnements/retrait', a)

// ---------------------------------------------------------------- rappels de medicaments (aucune dose)
export type Rappel = {
  id: number; nomMedicament: string; joursSemaine: number[]; horaires: string[]
  dateDebut: string | null; dateFin: string | null; statut: 'actif' | 'suspendu'; documentId: number | null
}
export type RappelSaisie = {
  nomMedicament: string; joursSemaine: number[]; horaires: string[]; dateDebut?: string; dateFin?: string; statut: 'actif' | 'suspendu'
}
export const listerRappels = async () => (await api.get<Rappel[]>('/rappels-medicaments')).data
export const creerRappel = async (r: RappelSaisie) => (await api.post<Rappel>('/rappels-medicaments', r)).data
export const modifierRappel = async (id: number, r: RappelSaisie) => (await api.put<Rappel>(`/rappels-medicaments/${id}`, r)).data
export const supprimerRappel = async (id: number) => api.delete(`/rappels-medicaments/${id}`)

// ---------------------------------------------------------------- recommandations
export type Recommandation = {
  id: number; categorie: string; titre: string; contenu: string; specialite: string | null; conditions: string | null
  lienOfficiel: string | null; imageUrl?: string | null; coordonnees: string | null; adresse: string | null; ville: string | null; region: string | null
  dateDebut: string | null; dateFin: string | null; dateMiseAJour: string; sourceNom: string
  /** 'verifie' : valide par l'equipe ; 'web' : trouve sur le web, non verifie. */
  origine: 'verifie' | 'web'
  /** 0 : meme ville que la patiente, 1 : meme region, 2 : ailleurs ou national (la zone vient du profil, cote serveur). */
  zone: 0 | 1 | 2
}
export const CATEGORIES_RECO = ['medecin_specialiste', 'association', 'table_ronde', 'evenement', 'conference', 'atelier', 'journee_sensibilisation']
export const listerRecommandations = async (f: { categorie: string; q: string }) =>
  (await api.get<Recommandation[]>('/recommandations', { params: { categorie: f.categorie || undefined, q: f.q || undefined, limit: 100 } })).data
/** Cherche de nouveaux evenements sur le web pour la zone du profil (au plus une fois par jour cote serveur). */
export const actualiserRecommandations = async () =>
  (await api.post<{ etat: 'ok' | 'deja_a_jour' | 'non_configure' | 'erreur'; ajoutes: number }>('/recommandations/actualiser')).data
