import { BedDouble, ClipboardCheck, CircleDot, ScanLine, Stethoscope, Syringe, type LucideIcon } from 'lucide-react'

export const TYPES_SYMPTOME = ['fatigue', 'douleur', 'nausee', 'sommeil', 'autre'] as const

// Couleurs distinctes pour reconnaitre un type de symptome d'un coup d'oeil (graphiques, pastilles)
export const COULEURS_SYMPTOME: Record<string, string> = {
  fatigue: '#d97706',
  douleur: '#e11d48',
  nausee: '#0d9488',
  sommeil: '#a21caf',
  autre: '#6b7394',
}
export const couleurSymptome = (type: string) => COULEURS_SYMPTOME[type] ?? '#6b7394'

export const ICONES_EVENEMENT: Record<string, LucideIcon> = {
  examen: ScanLine,
  consultation: Stethoscope,
  seance_traitement: Syringe,
  hospitalisation: BedDouble,
  suivi: ClipboardCheck,
  autre: CircleDot,
}
export const TYPES_EVENEMENT = ['examen', 'consultation', 'seance_traitement', 'hospitalisation', 'suivi', 'autre']
