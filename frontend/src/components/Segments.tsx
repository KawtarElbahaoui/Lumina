import type { LucideIcon } from 'lucide-react'

/** Selecteur a segments : une pastille lumineuse marque le choix actif. */
export default function Segments<T extends string>({ options, valeur, onChange, etiquette }: {
  options: { valeur: T; libelle: string; compteur?: number; Icone?: LucideIcon }[]
  valeur: T; onChange: (v: T) => void; etiquette?: string
}) {
  return (
    <div className="inline-flex rounded-2xl bg-white p-1 shadow-doux ring-1 ring-slate-900/[0.04]" role="group" aria-label={etiquette}>
      {options.map(({ valeur: v, libelle, compteur, Icone }) => (
        <button key={v} type="button" aria-pressed={valeur === v} onClick={() => onChange(v)}
          className={`inline-flex items-center gap-2 rounded-xl px-4 py-2 text-sm font-semibold transition ${valeur === v ? 'btn-lumina text-white' : 'text-slate-600 hover:text-slate-900'}`}>
          {Icone && <Icone size={16} />}{libelle}
          {compteur != null && <span className={`text-xs ${valeur === v ? 'text-white/80' : 'text-slate-400'}`}>{compteur}</span>}
        </button>
      ))}
    </div>
  )
}
