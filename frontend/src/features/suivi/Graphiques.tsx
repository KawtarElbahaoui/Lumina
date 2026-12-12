import { useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router-dom'
import { CartesianGrid, Cell, Line, LineChart, Pie, PieChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import type { Part } from '../../api/suivi'
import type { Symptome } from '../../api/types'
import { carte } from '../../components/ui'
import { formatCourt, formatJourMois, nombre } from '../../lib/format'
import { cleJour } from '../../lib/format'
import { couleurSymptome, TYPES_SYMPTOME } from '../../lib/symptomes'

/** Tous les jours de du a au (AAAA-MM-JJ). */
function jourParJour(du: string, au: string): string[] {
  const l: string[] = []
  const d = new Date(`${du}T00:00`)
  const fin = new Date(`${au}T00:00`)
  while (d <= fin && l.length < 400) { l.push(cleJour(d)); d.setDate(d.getDate() + 1) }
  return l
}

/** Courbes de l'intensite moyenne par jour, une couleur par symptome ; legende cliquable pour afficher / masquer. */
export function Evolution({ symptomes, du, au }: { symptomes: Symptome[]; du: string; au: string }) {
  const { t } = useTranslation()
  const [masques, setMasques] = useState<string[]>([])

  const { lignes, presents } = useMemo(() => {
    const cumul = new Map<string, { somme: number; n: number }>()
    const presents = new Set<string>()
    for (const s of symptomes) {
      if (s.intensite == null) continue // pas d'intensite : pas de point (jamais de zero invente)
      const j = cleJour(new Date(s.dateObservation))
      const k = `${j}|${s.typeSymptome}`
      const c = cumul.get(k) ?? { somme: 0, n: 0 }
      c.somme += s.intensite; c.n += 1
      cumul.set(k, c)
      presents.add(s.typeSymptome)
    }
    const lignes = jourParJour(du, au).map((jour) => {
      const l: Record<string, number | string | undefined> = { jour }
      for (const type of TYPES_SYMPTOME) {
        const c = cumul.get(`${jour}|${type}`)
        if (c) { l[type] = Math.round((c.somme / c.n) * 10) / 10; l[`n_${type}`] = c.n }
      }
      return l
    })
    return { lignes, presents: TYPES_SYMPTOME.filter((x) => presents.has(x)) }
  }, [symptomes, du, au])

  const bascule = (type: string) => setMasques((m) => (m.includes(type) ? m.filter((x) => x !== type) : [...m, type]))

  if (presents.length === 0) {
    return <p className="py-16 text-center text-sm text-slate-400">{t('s9_evol_vide')}</p>
  }
  return (
    <div>
      <div className="mb-3 flex flex-wrap gap-2" role="group" aria-label={t('s9_legende_aide')}>
        {presents.map((type) => {
          const actif = !masques.includes(type)
          return (
            <button key={type} type="button" aria-pressed={actif} onClick={() => bascule(type)}
              className={`inline-flex items-center gap-2 rounded-full px-3 py-1.5 text-sm font-medium ring-1 ring-inset transition ${actif ? 'bg-white text-slate-800 ring-slate-300' : 'bg-slate-100 text-slate-400 line-through ring-slate-200'}`}>
              <span className="size-2.5 rounded-full" style={{ background: actif ? couleurSymptome(type) : '#c8cde0' }} />{t(type)}
            </button>
          )
        })}
      </div>
      <div className="h-72 w-full" dir="ltr">
        <ResponsiveContainer>
          <LineChart data={lignes} margin={{ top: 8, right: 12, bottom: 0, left: -18 }}>
            <CartesianGrid strokeDasharray="3 3" stroke="#e8e9f2" vertical={false} />
            <XAxis dataKey="jour" tickFormatter={(v: string) => formatCourt(v)} tick={{ fontSize: 11, fill: '#6a6c85' }} minTickGap={24} />
            <YAxis domain={[0, 10]} ticks={[0, 2, 4, 6, 8, 10]} tick={{ fontSize: 11, fill: '#6a6c85' }} />
            <Tooltip content={(props) => {
              const { active, payload, label } = props as unknown as {
                active?: boolean; payload?: { dataKey: string; value: number; payload: Record<string, number> }[]; label?: string
              }
              if (!active || !payload?.length) return null
              return (
                <div className="rounded-xl border border-slate-200 bg-white px-3 py-2 text-xs shadow-lg">
                  <p className="mb-1 font-semibold text-slate-800">{label ? formatJourMois(label) : ''}</p>
                  {payload.map((p) => (
                    <p key={p.dataKey} className="flex items-center gap-2 text-slate-600">
                      <span className="size-2 rounded-full" style={{ background: couleurSymptome(p.dataKey) }} />
                      {t(p.dataKey)} : <b className="text-slate-900">{nombre(p.value)}/10</b>
                      {p.payload[`n_${p.dataKey}`] > 1 && <span className="text-slate-400">({p.payload[`n_${p.dataKey}`]} {t('s9_declarations')})</span>}
                    </p>
                  ))}
                </div>
              )
            }} />
            {presents.filter((x) => !masques.includes(x)).map((type) => (
              <Line key={type} type="monotone" dataKey={type} stroke={couleurSymptome(type)} strokeWidth={2.5} connectNulls
                dot={{ r: 3.5, strokeWidth: 0, fill: couleurSymptome(type) }} activeDot={{ r: 6 }} isAnimationActive />
            ))}
          </LineChart>
        </ResponsiveContainer>
      </div>
      {masques.length === presents.length && <p className="mt-2 text-center text-xs text-slate-400">{t('s9_tout_masque')}</p>}
    </div>
  )
}

/** Donut : declarations par type, total au centre, pourcentages en legende ; un clic ouvre les declarations de ce type. */
export function Repartition({ parts, total, du, au }: { parts: Part[]; total: number; du: string; au: string }) {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const ouvrir = (type: string) => navigate(`/suivi/historique?type=${type}&du=${du}&au=${au}`)
  if (total === 0) return <p className={`${carte} py-12 text-center text-sm text-slate-400`}>{t('s9_evol_vide')}</p>
  return (
    <div className="flex flex-col items-center gap-5 sm:flex-row">
      <div className="relative size-52 shrink-0" dir="ltr">
        <ResponsiveContainer>
          <PieChart>
            <Pie data={parts} dataKey="nombre" nameKey="type" innerRadius="64%" outerRadius="100%" paddingAngle={2} stroke="none"
              className="cursor-pointer" onClick={(p: unknown) => { const type = (p as { type?: string }).type; if (type) ouvrir(type) }}>
              {parts.map((p) => <Cell key={p.type} fill={couleurSymptome(p.type)} />)}
            </Pie>
          </PieChart>
        </ResponsiveContainer>
        <div className="pointer-events-none absolute inset-0 flex flex-col items-center justify-center">
          <span className="text-3xl font-bold text-slate-900">{total}</span>
          <span className="text-xs text-slate-500">{t('s9_declarations')}</span>
        </div>
      </div>
      <ul className="w-full space-y-1.5">
        {parts.map((p) => (
          <li key={p.type}>
            <button type="button" onClick={() => ouvrir(p.type)} title={t('s9_voir_declarations')}
              className="flex w-full items-center gap-3 rounded-xl px-3 py-2 text-start text-sm transition hover:bg-brand-50">
              <span className="size-3 shrink-0 rounded-full" style={{ background: couleurSymptome(p.type) }} />
              <span className="flex-1 font-medium text-slate-800">{t(p.type)}</span>
              <span className="text-slate-500">{p.nombre}</span>
              <span className="w-14 text-end font-semibold text-slate-900">{nombre(p.pourcentage)} %</span>
            </button>
          </li>
        ))}
      </ul>
    </div>
  )
}
