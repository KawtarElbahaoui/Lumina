export type Symptome = {
  id: number; dateObservation: string; typeSymptome: string; typeAutre: string | null
  intensite: number | null; dureeMinutes: number | null; commentaire: string | null; zoneCorporelleId: number | null
  enCours?: boolean; sourceSaisie?: string
}
export type Evenement = { id: number; type: string; dateEvenement: string; titre: string; description: string | null; statut: string }
export type Rdv = {
  id: number; titre: string; dateHeure: string; lieu: string | null; professionnel: string | null
  specialite: string | null; notes: string | null; statut: string
}
export type Zone = { id: number; libelleFr: string; libelleAr: string }
export type Dashboard = {
  prochainsRendezVous: Rdv[]; derniersSymptomes: Symptome[]; prochainEvenement: Evenement | null
  symptomes7Jours: { nombre: number; intensiteMoyenne: number | null }
  notificationsNonLues: number; messageMotivation: string | null
}
