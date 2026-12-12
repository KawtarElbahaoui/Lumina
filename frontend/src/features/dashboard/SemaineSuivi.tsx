import { useQuery } from '@tanstack/react-query'
import { Plus } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router-dom'
import { chargerSymptomes } from '../../api/suivi'
import { cleJour, jourSemaine, moyenne, nombre } from '../../lib/format'

/** Les 7 derniers jours de declarations (les entrees "Humeur" ne sont pas des symptomes et sont ecartees). Aucun calcul medical. */
export default function SemaineSuivi() {
  const { t } = useTranslation()
  const fin = new Date()
  const debut = new Date(fin.getFullYear(), fin.getMonth(), fin.getDate() - 6)
  const donnees = useQuery({ queryKey: ['symptomes', 'semaine', cleJour(fin)], queryFn: () => chargerSymptomes(cleJour(debut), cleJour(fin)) })

  const lignes = (donnees.data ?? []).filter((s) => !(s.typeSymptome === 'autre' && s.typeAutre === 'Humeur'))
  const jours = Array.from({ length: 7 }, (_, i) => {
    const d = new Date(debut.getFullYear(), debut.getMonth(), debut.getDate() + i)
    const cle = cleJour(d)
    const duJour = lignes.filter((s) => s.dateObservation.slice(0, 10) === cle)
    return { cle, d, n: duJour.length, max: Math.max(0, ...duJour.map((s) => s.intensite ?? 0)) }
  })
  const plusHaut = Math.max(1, ...jours.map((j) => j.n))
  const moy = moyenne(lignes.map((s) => s.intensite).filter((x): x is number => x != null))
  const recents = [...lignes].sort((a, b) => b.dateObservation.localeCompare(a.dateObservation)).slice(0, 3)

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <div className="mb-4 flex items-start justify-between gap-3">
        <p className="text-sm text-slate-500">{donnees.isPending ? '…' : t('v15_semaine_sous', { n: lignes.length })}</p>
        {moy !== null && (
          <div className="text-end">
            <p className="chiffre text-3xl font-bold text-slate-900">{nombre(moy)}<span className="text-base font-medium text-slate-400">/10</span></p>
            <p className="text-xs text-slate-500">{t('v15_intensite_moy')}</p>
          </div>
        )}
      </div>

      {lignes.length === 0 && !donnees.isPending ? (
        <div className="flex flex-1 flex-col items-start justify-center gap-3 rounded-2xl bg-canvas p-5">
          <p className="text-sm text-slate-600">{t('v15_semaine_vide')}</p>
          <Link to="/suivi" className="btn-lumina inline-flex items-center gap-2 rounded-2xl px-4 py-2 text-sm font-semibold text-white"><Plus size={16} />{t('v15_a_symptome')}</Link>
        </div>
      ) : (
        <>
          <div className="flex min-h-28 flex-1 items-end gap-2" role="img" aria-label={jours.map((j) => `${jourSemaine((j.d.getDay() + 6) % 7)} ${j.n}`).join(', ')}>
            {jours.map((j, i) => (
              <div key={j.cle} className="flex h-full flex-1 flex-col items-center justify-end gap-1.5" title={`${jourSemaine((j.d.getDay() + 6) % 7)} : ${j.n}`}>
                <span className="text-[11px] font-semibold text-slate-500">{j.n || ''}</span>
                <span className={`w-full rounded-xl ${i === 6 ? 'bg-gradient-to-t from-brand-600 to-brand-400' : 'bg-brand-200'} ${j.n === 0 ? 'opacity-40' : ''}`}
                  style={{ height: `${j.n === 0 ? 6 : 12 + (j.n / plusHaut) * 72}%` }} />
              </div>
            ))}
          </div>
          <div className="mt-1.5 flex gap-2">
            {jours.map((j) => <span key={j.cle} className="flex-1 text-center text-[11px] text-slate-400">{jourSemaine((j.d.getDay() + 6) % 7)}</span>)}
          </div>
          <ul className="mt-4 divide-y divide-slate-100 text-sm">
            {recents.map((s) => (
              <li key={s.id} className="flex items-center justify-between gap-3 py-2">
                <span className="truncate font-medium text-slate-800">{s.typeSymptome === 'autre' ? (s.typeAutre ?? t('autre')) : t(s.typeSymptome)}</span>
                {s.intensite != null && <span className="rounded-full bg-brand-50 px-2.5 py-0.5 text-xs font-semibold text-brand-700">{s.intensite}/10</span>}
              </li>
            ))}
          </ul>
        </>
      )}
    </div>
  )
}
