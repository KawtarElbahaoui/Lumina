import { CalendarClock, Pill } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router-dom'
import type { Rappel } from '../../api/phase8'
import type { Rdv } from '../../api/types'
import { cleJour, formatHeure } from '../../lib/format'

export type PointJour = { cle: string; minutes: number; titre: string; genre: 'prise' | 'rdv' }

/** Prises du jour (rappels actifs valables aujourd'hui) + rendez-vous du jour, tries par heure. Donnees reelles uniquement. */
export function pointsDuJour(rappels: Rappel[], rdv: Rdv[], maintenant: Date): PointJour[] {
  const jour = cleJour(maintenant)
  const isoDow = ((maintenant.getDay() + 6) % 7) + 1
  const points: PointJour[] = []
  for (const r of rappels) {
    if (r.statut !== 'actif' || !r.joursSemaine.includes(isoDow)) continue
    if ((r.dateDebut && r.dateDebut > jour) || (r.dateFin && r.dateFin < jour)) continue
    for (const h of r.horaires) {
      const [hh, mm] = h.split(':').map(Number)
      if (Number.isFinite(hh) && Number.isFinite(mm)) points.push({ cle: `p${r.id}-${h}`, minutes: hh * 60 + mm, titre: r.nomMedicament, genre: 'prise' })
    }
  }
  for (const x of rdv) {
    if (x.dateHeure.slice(0, 10) !== jour) continue
    const d = new Date(x.dateHeure)
    points.push({ cle: `r${x.id}`, minutes: d.getHours() * 60 + d.getMinutes(), titre: x.titre, genre: 'rdv' })
  }
  return points.sort((a, b) => a.minutes - b.minutes)
}

const hhmm = (min: number) => `${String(Math.floor(min / 60)).padStart(2, '0')}:${String(min % 60).padStart(2, '0')}`

/**
 * La frise de la journee : de 6 h a 22 h (elargie si besoin), un point par prise, un losange par rendez-vous,
 * un repere "maintenant". Les points passes sont attenues. On ne dit pas si une prise a ete faite : l'application ne le sait pas.
 */
export default function RubanJour({ points, maintenant }: { points: PointJour[]; maintenant: Date }) {
  const { t } = useTranslation()
  const nowMin = maintenant.getHours() * 60 + maintenant.getMinutes()
  const debut = Math.min(360, Math.floor(((points[0]?.minutes ?? 360) - 30) / 60) * 60)
  const fin = Math.max(1320, Math.ceil(((points[points.length - 1]?.minutes ?? 1320) + 30) / 60) * 60)
  const pct = (m: number) => ((Math.min(Math.max(m, debut), fin) - debut) / (fin - debut)) * 100
  const heures: number[] = []
  for (let h = Math.ceil(debut / 120) * 2; h * 60 <= fin; h += 2) heures.push(h)
  const prochain = points.find((p) => p.minutes >= nowMin)

  if (points.length === 0) {
    return (
      <div className="flex flex-col items-start gap-3 sm:flex-row sm:items-center sm:justify-between">
        <p className="text-sm text-slate-600">{t('v15_ruban_vide')}</p>
        <div className="flex gap-2">
          <Link to="/rappels-medicaments" className="btn-lumina inline-flex items-center gap-2 rounded-2xl px-4 py-2 text-sm font-semibold text-white"><Pill size={16} />{t('v15_ajouter_rappel')}</Link>
          <Link to="/consultations" className="inline-flex items-center gap-2 rounded-2xl border border-slate-200 bg-white px-4 py-2 text-sm font-semibold text-slate-700 hover:border-brand-200 hover:bg-brand-50"><CalendarClock size={16} />{t('v15_ajouter_rdv')}</Link>
        </div>
      </div>
    )
  }

  return (
    <div>
      <div className="overflow-x-auto pb-1">
        <div className="relative mx-3 h-[10.5rem] min-w-[640px]" dir="ltr" role="img"
          aria-label={points.map((p) => `${hhmm(p.minutes)} ${p.titre}`).join(', ')}>
          <div className="absolute inset-x-0 top-[4.75rem] h-1.5 rounded-full bg-brand-100" />
          <div className="absolute top-[4.75rem] h-1.5 rounded-full bg-gradient-to-r from-brand-400 to-brand-600" style={{ left: 0, width: `${pct(nowMin)}%` }} />
          {heures.map((h) => (
            <span key={h} className="absolute top-[6.2rem] -translate-x-1/2 text-[11px] text-slate-400" style={{ left: `${pct(h * 60)}%` }}>{String(h).padStart(2, '0')}h</span>
          ))}
          {points.map((p, i) => {
            const passe = p.minutes < nowMin
            const haut = i % 2 === 0
            return (
              <div key={p.cle} className="absolute -translate-x-1/2" style={{ left: `${pct(p.minutes)}%`, top: haut ? '1.75rem' : '7.7rem' }}>
                <div className={`flex flex-col items-center ${haut ? '' : 'flex-col-reverse'}`}>
                  <span className={`max-w-28 truncate rounded-full px-2.5 py-1 text-xs font-medium ${p.genre === 'rdv' ? 'bg-lueur-100 text-lueur-700' : 'bg-brand-50 text-brand-700'} ${passe ? 'opacity-50' : ''}`}
                    title={`${hhmm(p.minutes)} · ${p.titre}`}>{hhmm(p.minutes)} · {p.titre}</span>
                  <span className={`${haut ? 'h-5' : 'h-3'} w-px bg-slate-300`} />
                </div>
              </div>
            )
          })}
          {points.map((p) => (
            <span key={`m${p.cle}`} aria-hidden="true"
              className={`absolute top-[4.65rem] size-3.5 -translate-x-1/2 ${p.genre === 'rdv' ? 'rotate-45 rounded-sm bg-lueur-500' : 'rounded-full bg-brand-600'} ring-4 ring-white ${p.minutes < nowMin ? 'opacity-50' : ''}`}
              style={{ left: `${pct(p.minutes)}%` }} />
          ))}
          <div className="absolute inset-y-[1.4rem] w-0.5 -translate-x-1/2 bg-lueur-500" style={{ left: `${pct(nowMin)}%` }}>
            <span className="absolute -top-[1.4rem] start-1/2 -translate-x-1/2 whitespace-nowrap rounded-full bg-lueur-500 px-2 py-0.5 text-[10px] font-semibold text-white">{t('v15_maintenant')}</span>
          </div>
        </div>
      </div>
      <p className="mt-2 text-sm text-slate-600">
        {prochain
          ? t('v15_prochain_point', { titre: prochain.titre, heure: formatHeure(new Date(2000, 0, 1, Math.floor(prochain.minutes / 60), prochain.minutes % 60)) })
          : t('v15_journee_finie')}
      </p>
    </div>
  )
}
