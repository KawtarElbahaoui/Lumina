import { useMemo } from 'react'
import { useTranslation } from 'react-i18next'
import type { Symptome } from '../../api/types'
import { formatJourMois, nombre } from '../../lib/format'
import { couleurSymptome } from '../../lib/symptomes'

/** Un symptome par ligne : nombre de declarations (barre), intensite moyenne et maximale, derniere date. Calcule sur la periode affichee. */
export default function TableauSymptomes({ symptomes }: { symptomes: Symptome[] }) {
  const { t } = useTranslation()
  const lignes = useMemo(() => {
    const m = new Map<string, { type: string; nom: string; n: number; somme: number; avec: number; max: number | null; dernier: string }>()
    for (const s of symptomes) {
      const nom = s.typeSymptome === 'autre' ? (s.typeAutre?.trim() || t('autre')) : t(s.typeSymptome)
      const cle = s.typeSymptome === 'autre' ? `autre:${nom.toLowerCase()}` : s.typeSymptome
      const e = m.get(cle) ?? { type: s.typeSymptome, nom, n: 0, somme: 0, avec: 0, max: null, dernier: s.dateObservation }
      e.n++
      if (s.intensite != null) { e.somme += s.intensite; e.avec++; e.max = Math.max(e.max ?? 0, s.intensite) }
      if (s.dateObservation > e.dernier) e.dernier = s.dateObservation
      m.set(cle, e)
    }
    return [...m.values()].sort((a, b) => b.n - a.n)
  }, [symptomes, t])

  if (lignes.length === 0) return <p className="py-8 text-center text-sm text-slate-600">{t('s9_evol_vide')}</p>
  const plusGrand = lignes[0].n
  return (
    <div className="overflow-x-auto">
      <table className="w-full min-w-[34rem] text-sm">
        <thead>
          <tr className="border-b border-slate-200 text-start text-xs text-slate-600">
            <th className="py-2 pe-3 text-start font-semibold">{t('v17_col_symptome')}</th>
            <th className="w-2/5 py-2 pe-3 text-start font-semibold">{t('v17_col_nombre')}</th>
            <th className="py-2 pe-3 text-start font-semibold">{t('v17_col_moy')}</th>
            <th className="py-2 pe-3 text-start font-semibold">{t('v17_col_max')}</th>
            <th className="py-2 text-start font-semibold">{t('v17_col_dernier')}</th>
          </tr>
        </thead>
        <tbody>
          {lignes.map((l) => (
            <tr key={l.nom} className="border-b border-slate-100 last:border-0">
              <td className="py-3 pe-3 font-medium text-slate-900">
                <span className="me-2 inline-block size-2.5 rounded-full align-middle" style={{ background: couleurSymptome(l.type) }} />{l.nom}
              </td>
              <td className="py-3 pe-3">
                <div className="flex items-center gap-3">
                  <span className="h-2 flex-1 overflow-hidden rounded-full bg-slate-100"><span className="block h-full rounded-full bg-brand-500" style={{ width: `${(100 * l.n) / plusGrand}%` }} /></span>
                  <span className="w-6 text-end font-semibold text-slate-900">{l.n}</span>
                </div>
              </td>
              <td className="py-3 pe-3 text-slate-700">{l.avec ? `${nombre(l.somme / l.avec)}/10` : '—'}</td>
              <td className="py-3 pe-3 text-slate-700">{l.max != null ? `${l.max}/10` : '—'}</td>
              <td className="py-3 text-slate-700">{formatJourMois(l.dernier)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
