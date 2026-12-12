import { ChevronLeft, ChevronRight } from 'lucide-react'
import { useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import type { Rdv } from '../../api/types'
import i18n from '../../i18n'
import { cleJour, formatHeure, jourSemaine } from '../../lib/format'

/** Calendrier du mois : un point par rendez-vous, un clic sur un jour affiche ses rendez-vous. */
export default function CalendrierRdv({ rdvs, onOuvrir }: { rdvs: Rdv[]; onOuvrir: (r: Rdv) => void }) {
  const { t } = useTranslation()
  const aujourdhui = cleJour(new Date())
  const [mois, setMois] = useState(() => { const d = new Date(); return new Date(d.getFullYear(), d.getMonth(), 1) })
  const [choisi, setChoisi] = useState(aujourdhui)

  const parJour = useMemo(() => {
    const m = new Map<string, Rdv[]>()
    for (const r of rdvs) { const k = cleJour(new Date(r.dateHeure)); m.set(k, [...(m.get(k) ?? []), r]) }
    return m
  }, [rdvs])

  const decalage = (mois.getDay() + 6) % 7 // lundi en premier
  const nbJours = new Date(mois.getFullYear(), mois.getMonth() + 1, 0).getDate()
  const cases = [...Array<null>(decalage).fill(null), ...Array.from({ length: nbJours }, (_, i) => new Date(mois.getFullYear(), mois.getMonth(), i + 1))]
  const titre = new Intl.DateTimeFormat(i18n.language.startsWith('ar') ? 'ar-MA' : 'fr-FR', { month: 'long', year: 'numeric' }).format(mois)
  const duJour = (parJour.get(choisi) ?? []).sort((a, b) => a.dateHeure.localeCompare(b.dateHeure))
  const aller = (n: number) => setMois(new Date(mois.getFullYear(), mois.getMonth() + n, 1))

  return (
    <div className="grid gap-4 lg:grid-cols-5">
      <section className="rounded-2xl border border-slate-200/80 bg-white p-4 shadow-sm lg:col-span-3" aria-label={titre}>
        <div className="mb-3 flex items-center justify-between">
          <button type="button" onClick={() => aller(-1)} aria-label={t('q11_mois_prec')} className="rounded-lg p-2 text-slate-500 hover:bg-brand-50"><ChevronLeft size={20} className="rtl:-scale-x-100" /></button>
          <h3 className="font-semibold capitalize text-slate-900">{titre}</h3>
          <button type="button" onClick={() => aller(1)} aria-label={t('q11_mois_suiv')} className="rounded-lg p-2 text-slate-500 hover:bg-brand-50"><ChevronRight size={20} className="rtl:-scale-x-100" /></button>
        </div>
        <div className="grid grid-cols-7 gap-1 text-center text-xs font-medium text-slate-400">
          {Array.from({ length: 7 }, (_, i) => <span key={i} className="py-1">{jourSemaine(i)}</span>)}
        </div>
        <div className="mt-1 grid grid-cols-7 gap-1">
          {cases.map((d, i) => {
            if (!d) return <span key={`v${i}`} />
            const k = cleJour(d); const n = parJour.get(k)?.length ?? 0
            return (
              <button key={k} type="button" onClick={() => setChoisi(k)} aria-pressed={choisi === k}
                className={`relative flex aspect-square flex-col items-center justify-center rounded-xl text-sm transition ${
                  choisi === k ? 'bg-brand-600 font-semibold text-white' : k === aujourdhui ? 'bg-brand-50 font-semibold text-brand-700' : 'text-slate-700 hover:bg-slate-100'}`}>
                {d.getDate()}
                {n > 0 && <span className={`absolute bottom-1.5 size-1.5 rounded-full ${choisi === k ? 'bg-white' : 'bg-brand-500'}`} />}
              </button>
            )
          })}
        </div>
        <button type="button" onClick={() => { setMois(new Date(new Date().getFullYear(), new Date().getMonth(), 1)); setChoisi(aujourdhui) }}
          className="mt-3 text-sm font-medium text-brand-600 hover:text-brand-700">{t('aujourdhui')}</button>
      </section>

      <section className="rounded-2xl border border-slate-200/80 bg-white p-4 shadow-sm lg:col-span-2">
        <h3 className="mb-3 font-semibold text-slate-900">{new Intl.DateTimeFormat(i18n.language.startsWith('ar') ? 'ar-MA' : 'fr-FR', { weekday: 'long', day: 'numeric', month: 'long' }).format(new Date(`${choisi}T00:00`))}</h3>
        {duJour.length === 0 ? <p className="py-6 text-center text-sm text-slate-400">{t('q11_rien_ce_jour')}</p> : (
          <ul className="space-y-2">
            {duJour.map((r) => (
              <li key={r.id}>
                <button type="button" onClick={() => onOuvrir(r)} className="flex w-full items-center gap-3 rounded-xl bg-brand-50/60 px-3 py-2.5 text-start transition hover:bg-brand-50">
                  <span className="text-sm font-bold text-brand-700">{formatHeure(r.dateHeure)}</span>
                  <span className="min-w-0 flex-1"><span className="block truncate text-sm font-medium text-slate-900">{r.titre}</span>
                    {r.lieu && <span className="block truncate text-xs text-slate-500">{r.lieu}</span>}</span>
                </button>
              </li>
            ))}
          </ul>
        )}
      </section>
    </div>
  )
}
