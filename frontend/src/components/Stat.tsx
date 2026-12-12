import type { LucideIcon } from 'lucide-react'
import type { ReactNode } from 'react'
import { carte } from './ui'

/** Carte d'indicateur : icone, libelle, grande valeur et precision. */
export default function Stat({ Icone, libelle, valeur, precision, ton = 'brand', animeIcone = false }: {
  Icone: LucideIcon; libelle: string; valeur: ReactNode; precision?: ReactNode
  ton?: 'brand' | 'teal' | 'amber' | 'indigo'; animeIcone?: boolean
}) {
  const tons = {
    brand: 'bg-gradient-to-br from-brand-400 to-brand-700 text-white shadow-lg shadow-brand-500/30',
    teal: 'bg-gradient-to-br from-teal-400 to-teal-700 text-white shadow-lg shadow-teal-500/30',
    amber: 'bg-gradient-to-br from-lueur-300 to-lueur-500 text-white shadow-lg shadow-lueur-500/30',
    indigo: 'bg-gradient-to-br from-brand-400 to-brand-700 text-white shadow-lg shadow-brand-500/30',
  }
  return (
    <div className={`${carte} carte-vivante`}>
      <div className="flex items-center justify-between gap-3">
        <p className="text-sm font-semibold text-slate-500">{libelle}</p>
        <span className={`flex size-11 items-center justify-center rounded-2xl ${tons[ton]} ${animeIcone ? 'anim-sonne' : ''}`}><Icone size={18} /></span>
      </div>
      <p className="chiffre mt-4 text-5xl font-semibold text-slate-900">{valeur}</p>
      {precision && <div className="mt-1 text-xs text-slate-500">{precision}</div>}
    </div>
  )
}
