import { useTranslation } from 'react-i18next'
import type { ReactNode } from 'react'

export const niveauIntensite = (v: number | null) => (v == null ? null : v <= 3 ? 'faible' : v <= 6 ? 'moyen' : 'fort')

/** Intensite (0 a 10) avec un repere de couleur : legere, moderee, forte. */
export default function Pastille({ valeur }: { valeur: number | null }) {
  const { t } = useTranslation()
  const niveau = niveauIntensite(valeur)
  if (valeur == null || !niveau) return <span className="text-xs text-slate-400">{t('non_precise')}</span>
  const styles = {
    faible: 'bg-teal-50 text-teal-700 ring-teal-600/20',
    moyen: 'bg-amber-50 text-amber-700 ring-amber-600/20',
    fort: 'bg-rose-50 text-rose-700 ring-rose-600/20',
  }
  return (
    <span className={`inline-flex items-center gap-1 whitespace-nowrap rounded-full px-2.5 py-0.5 text-xs font-semibold ring-1 ring-inset ${styles[niveau]}`}>
      {valeur}/10 <span className="font-medium opacity-80">· {t(`niveau_${niveau}`)}</span>
    </span>
  )
}

export function Badge({ ton, children }: { ton: 'brand' | 'teal' | 'slate' | 'amber'; children: ReactNode }) {
  const tons = {
    brand: 'bg-brand-50 text-brand-700 ring-brand-600/20',
    teal: 'bg-teal-50 text-teal-700 ring-teal-600/20',
    slate: 'bg-slate-100 text-slate-600 ring-slate-500/20',
    amber: 'bg-amber-50 text-amber-700 ring-amber-600/20',
  }
  return <span className={`inline-flex items-center whitespace-nowrap rounded-full px-2.5 py-0.5 text-xs font-semibold ring-1 ring-inset ${tons[ton]}`}>{children}</span>
}
