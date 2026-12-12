import i18n from '../i18n'

const lieu = () => (i18n.language.startsWith('ar') ? 'ar-MA' : 'fr-FR')

/** "2026-12-05" (jour) ou date ISO complete -> objet Date local. */
export const versDate = (v: string) => new Date(v.length === 10 ? `${v}T00:00` : v)

const enDate = (v: string | Date) => (typeof v === 'string' ? versDate(v) : v)

export const formatCourt = (v: string | Date) =>
  new Intl.DateTimeFormat(lieu(), { day: 'numeric', month: 'short' }).format(enDate(v))

export const formatJourMois = (v: string | Date) =>
  new Intl.DateTimeFormat(lieu(), { day: 'numeric', month: 'long', year: 'numeric' }).format(enDate(v))

export const formatHeure = (v: string | Date) =>
  new Intl.DateTimeFormat(lieu(), { hour: '2-digit', minute: '2-digit' }).format(enDate(v))

export const formatLong = (v: string | Date) =>
  new Intl.DateTimeFormat(lieu(), { weekday: 'long', day: 'numeric', month: 'long' }).format(enDate(v))

export const jourSemaine = (index: number) =>
  // 2024-01-01 est un lundi : index 0 = lundi
  new Intl.DateTimeFormat(lieu(), { weekday: 'short' }).format(new Date(2024, 0, 1 + index))

export const moisCourt = (v: string | Date) => new Intl.DateTimeFormat(lieu(), { month: 'short' }).format(enDate(v))

export const nombre = (n: number) => new Intl.NumberFormat(lieu(), { maximumFractionDigits: 1 }).format(n)

export const cleJour = (d: Date) =>
  `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`

export const moyenne = (l: number[]) => (l.length ? l.reduce((a, b) => a + b, 0) / l.length : null)

export const initiales = (prenom?: string | null, nom?: string | null, email?: string) => {
  const lettres = `${prenom?.[0] ?? ''}${nom?.[0] ?? ''}`.trim()
  return (lettres || email?.[0] || 'L').toUpperCase()
}
