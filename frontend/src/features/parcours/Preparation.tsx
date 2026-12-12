import { useQuery } from '@tanstack/react-query'
import { Check, CircleAlert, CircleDashed, FileText, Sparkles } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router-dom'
import { lireAnalyse } from '../../api/suivi'
import type { Evenement } from '../../api/types'
import { cleJour, formatJourMois, nombre } from '../../lib/format'
import { ajouterJours, etatTache, planPreparation, prochaineAction } from './plan'

const CLE_STOCKAGE = 'lumina.parcours.taches'

/** Coches manuelles : gardees sur cet appareil (le navigateur peut refuser le stockage, l'ecran marche quand meme). */
function useCoches() {
  const [coches, setCoches] = useState<Record<string, boolean>>({})
  useEffect(() => {
    try { setCoches(JSON.parse(localStorage.getItem(CLE_STOCKAGE) ?? '{}')) } catch { /* stockage indisponible */ }
  }, [])
  const basculer = (id: string) => setCoches((c) => {
    const n = { ...c, [id]: !c[id] }
    try { localStorage.setItem(CLE_STOCKAGE, JSON.stringify(n)) } catch { /* ignore */ }
    return n
  })
  return [coches, basculer] as const
}

/** Plan de preparation de la prochaine etape + bilan automatique des declarations depuis l'etape precedente. */
export default function Preparation({ prochaine, precedente, nbDocuments }: { prochaine: Evenement; precedente: Evenement | null; nbDocuments: number }) {
  const { t } = useTranslation()
  const [coches, basculer] = useCoches()
  const aujourdhui = cleJour(new Date())
  const il7 = ajouterJours(aujourdhui, -6)

  // le bilan couvre la periode depuis l'etape precedente (au plus 365 jours), sinon les 30 derniers jours
  const debutBilan = precedente && precedente.dateEvenement <= aujourdhui
    ? (ajouterJours(aujourdhui, -365) > precedente.dateEvenement ? ajouterJours(aujourdhui, -365) : precedente.dateEvenement)
    : ajouterJours(aujourdhui, -29)
  const bilan = useQuery({ queryKey: ['parcours-bilan', debutBilan, aujourdhui], queryFn: () => lireAnalyse(debutBilan, aujourdhui) })
  const recents = useQuery({ queryKey: ['parcours-recents', il7, aujourdhui], queryFn: () => lireAnalyse(il7, aujourdhui) })

  const taches = planPreparation(prochaine)
  const fait = (id: string, auto?: string) =>
    !!coches[id] || (auto === 'documents' && nbDocuments > 0) || (auto === 'symptomes' && (recents.data?.stats.total ?? 0) > 0)
  const faites = new Set(taches.filter((x) => fait(x.id, x.auto)).map((x) => x.id))
  const prochainTache = prochaineAction(taches, faites)
  const pct = Math.round((100 * faites.size) / taches.length)

  const nomTop = (() => {
    const p = bilan.data?.repartition[0]
    return p ? (p.type === 'autre' && p.libelle ? p.libelle : t(p.type)) : null
  })()
  const stats = bilan.data?.stats

  return (
    <section aria-labelledby="t-prepa" className="grid overflow-hidden rounded-3xl border border-slate-200 bg-white shadow-doux lg:grid-cols-12">
      <div className="p-6 sm:p-7 lg:col-span-7">
        <div className="flex items-start justify-between gap-4">
          <div>
            <h2 id="t-prepa" className="font-display text-xl font-semibold text-slate-900">{t('v20_prepa_titre', { titre: prochaine.titre })}</h2>
            <p className="mt-1 text-sm text-slate-600">{t('v20_prepa_sous')}</p>
          </div>
          <div className="relative size-16 shrink-0" role="img" aria-label={`${pct} %`}>
            <svg viewBox="0 0 36 36" className="size-16 -rotate-90">
              <circle cx="18" cy="18" r="15.5" fill="none" strokeWidth="4" className="stroke-brand-100" />
              <circle cx="18" cy="18" r="15.5" fill="none" strokeWidth="4" strokeLinecap="round" className="stroke-brand-600 transition-all duration-700"
                strokeDasharray={`${(97.4 * pct) / 100} 97.4`} />
            </svg>
            <span className="absolute inset-0 flex items-center justify-center text-sm font-bold text-brand-700">{pct}%</span>
          </div>
        </div>

        <p className="mt-4 flex items-center gap-2 rounded-xl bg-brand-50 px-4 py-2.5 text-sm font-semibold text-brand-800">
          <Sparkles size={16} aria-hidden="true" />
          {prochainTache ? t('v20_prochaine_action', { tache: t(`v20_t_${prochainTache.cle}`) }) : t('v20_tout_fait')}
        </p>

        <ul className="mt-4 divide-y divide-slate-100">
          {taches.map((x) => {
            const f = faites.has(x.id)
            const e = etatTache(x, f, aujourdhui)
            const auto = f && !coches[x.id]
            return (
              <li key={x.id} className="flex items-center gap-3 py-2.5">
                <button type="button" role="checkbox" aria-checked={f} disabled={auto} onClick={() => basculer(x.id)}
                  aria-label={t(`v20_t_${x.cle}`)}
                  className={`flex size-7 shrink-0 items-center justify-center rounded-lg border-2 transition ${f ? 'border-brand-600 bg-brand-600 text-white' : e === 'en_retard' ? 'border-brand-600 text-brand-600' : 'border-slate-300 text-transparent hover:border-brand-400'}`}>
                  <Check size={15} aria-hidden="true" />
                </button>
                <div className="min-w-0 flex-1">
                  <p className={`text-sm font-medium ${f ? 'text-slate-500 line-through' : 'text-slate-900'}`}>{t(`v20_t_${x.cle}`)}</p>
                  <p className="text-xs text-slate-600">
                    {auto ? t('v20_auto') : e === 'en_retard' ? t('v20_e_retard') : e === 'aujourdhui' ? t('v20_e_auj') : t('v20_e_avant', { date: formatJourMois(x.echeance) })}
                  </p>
                </div>
                {!f && x.lien && <Link to={x.lien} className="shrink-0 rounded-lg px-2.5 py-1 text-xs font-semibold text-brand-700 ring-1 ring-brand-200 hover:bg-brand-50">→</Link>}
                {e === 'en_retard' && !f && <CircleAlert size={16} className="shrink-0 text-brand-600" aria-hidden="true" />}
                {e !== 'en_retard' && !f && <CircleDashed size={16} className="shrink-0 text-slate-400" aria-hidden="true" />}
              </li>
            )
          })}
        </ul>
        <p className="mt-3 text-xs text-slate-600">{t('v20_progression', { f: faites.size, n: taches.length })} · {t('v20_local')}</p>
      </div>

      <aside className="bg-brand-800 p-6 text-white sm:p-7 lg:col-span-5">
        <h3 className="font-display text-lg font-semibold">
          {precedente && precedente.dateEvenement <= aujourdhui ? t('v20_bilan_titre', { titre: precedente.titre }) : t('v20_bilan_30')}
        </h3>
        <p className="text-sm text-white/75">{formatJourMois(debutBilan)} → {formatJourMois(aujourdhui)}</p>
        {stats && stats.total > 0 ? (
          <>
            <div className="mt-5 grid grid-cols-2 gap-px overflow-hidden rounded-2xl bg-white/20">
              <div className="bg-brand-900/60 px-4 py-3"><p className="chiffre text-3xl font-semibold">{stats.total}</p><p className="text-xs text-white/75">{t('v20_bilan_decl')}</p></div>
              <div className="bg-brand-900/60 px-4 py-3"><p className="chiffre text-3xl font-semibold">{stats.intensiteMoyenne != null ? `${nombre(stats.intensiteMoyenne)}/10` : '—'}</p><p className="text-xs text-white/75">{t('v20_bilan_moy')}</p></div>
            </div>
            {nomTop && <p className="mt-4 text-sm text-white/90">{t('v20_bilan_top', { nom: nomTop })}</p>}
          </>
        ) : (
          <p className="mt-5 text-sm text-white/85">{bilan.isPending ? '…' : t('v20_bilan_vide')}</p>
        )}
        <div className="mt-6 flex flex-wrap gap-2">
          <Link to="/documents/resume" state={{ du: debutBilan, au: aujourdhui }} className="inline-flex items-center gap-2 rounded-xl bg-white px-4 py-2.5 text-sm font-semibold text-brand-800 transition hover:bg-brand-50">
            <FileText size={16} aria-hidden="true" />{t('v20_bilan_resume')}
          </Link>
          <Link to="/consultations" className="inline-flex items-center gap-2 rounded-xl px-4 py-2.5 text-sm font-semibold text-white ring-1 ring-white/40 transition hover:bg-white/10">{t('v20_bilan_questions')}</Link>
        </div>
      </aside>
    </section>
  )
}
