import { Activity, ArrowRight, BatteryLow, CheckCircle2, Droplets, HeartPulse, Moon, ShieldAlert, Award, CalendarCheck, CalendarDays, Clock, Compass, Flame, Hourglass, Link2, MapPin, Repeat, ClipboardList, Shuffle, Sparkles, TrendingDown, TrendingUp, Minus, Zap, type LucideIcon } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router-dom'
import type { Analyse, CarteAnalyse, PointAborder, SymptomeStat } from '../../api/suivi'
import { boutonLeger } from '../../components/ui'
import { formatCourt, formatJourMois, nombre } from '../../lib/format'

const ICONES: Record<CarteAnalyse['id'], LucideIcon> = {
  tendance: TrendingUp, pente: TrendingUp, regularite: Repeat, pic: Flame, moment: Clock, ensemble: Link2, zone: MapPin, evolution: Activity,
  changement: Shuffle, lendemain: ArrowRight, episode: Hourglass, inhabituels: Zap, semaine: CalendarDays, apres_evenement: Compass, serie: Award, action: CalendarCheck,
}

// "tendance", "regularite" et "pic" sont repris dans la synthese du haut de page
const AUTRES: CarteAnalyse['id'][] = ['pente', 'changement', 'inhabituels', 'evolution', 'serie', 'moment', 'semaine', 'episode', 'zone', 'ensemble', 'lendemain', 'apres_evenement']

const ICONES_CONSEIL = { fatigue: BatteryLow, douleur: HeartPulse, nausee: Droplets, sommeil: Moon } as const
const SOURCES: Record<string, string> = {
  fatigue: 'https://www.cancer.org/treatment/treatments-and-side-effects/physical-side-effects/fatigue/managing-cancer-related-fatigue.html',
  douleur: 'https://www.cancer.org/cancer/managing-cancer/side-effects/pain/developing-a-pain-control-plan.html',
  nausee: 'https://www.cancer.org/cancer/side-effects/eating-problems/managing-nausea-vomiting.html',
  sommeil: 'https://www.cancer.org/treatment/treatments-and-side-effects/physical-side-effects/sleep-problems/managing-sleep-problems.html',
}

/** Niveau d'intensite : 0 non renseignee, 1 faible, 2 moyenne, 3 forte. */
const niveau = (v: number | null) => (v == null ? 0 : v <= 3 ? 1 : v <= 6 ? 2 : 3)
const COULEURS_BARRE = ['bg-white/65', 'bg-brand-200', 'bg-brand-400', 'bg-brand-600']
const COULEURS_PUCE = ['bg-white/65', 'bg-brand-200', 'bg-brand-400', 'bg-brand-600']

type Elt = { type: string; libelle: string | null; nombre?: number; jours?: number }

/**
 * "Analyse intelligente" : calcul automatique sur les declarations de la periode (aucune fenetre de discussion).
 * Les textes sont descriptifs : aucun diagnostic, aucune prediction, aucun conseil de traitement.
 */
export default function AnalyseIntelligente({ analyse, onCompleter, periode }: {
  analyse: Analyse; onCompleter: () => void; periode: { du: string; au: string }
}) {
  const { t, i18n } = useTranslation()

  function texte(c: CarteAnalyse): string {
    const p: Record<string, unknown> = { ...(c.params ?? {}) }
    const nom = (e: Elt) => (e.type === 'autre' && e.libelle ? e.libelle : t(e.type))
    if (c.id === 'regularite' && c.cle === 'avec_recurrence') {
      p.liste = ((c.params?.recurrents ?? []) as Elt[]).map((e) => `${nom(e)} (${e.jours} ${t('s9_jours')})`).join(', ')
    }
    if (c.id === 'pic') {
      p.nom = nom(c.params as unknown as Elt)
      p.date = formatJourMois(`${c.params?.date}T12:00:00`)
    }
    if (c.id === 'ensemble' || c.id === 'lendemain') {
      p.a = nom(c.params?.a as Elt); p.b = nom(c.params?.b as Elt)
    }
    if (c.id === 'zone') {
      p.zone = (i18n.language.startsWith('ar') && c.params?.libelleAr ? c.params.libelleAr : c.params?.libelleFr) as string
    }
    if (c.id === 'evolution') {
      p.liste = ((c.params?.liste ?? []) as (Elt & { etat: string; moyenne: number; precedente: number })[])
        .map((e) => `${nom(e)} ${nombre(e.moyenne)} (${t('s9_avant')} ${nombre(e.precedente)}, ${t(`s9_etat_${e.etat}`)})`).join(' ; ')
    }
    if (c.id === 'episode') {
      p.nom = nom(c.params as unknown as Elt)
      p.date = formatJourMois(`${c.params?.date}T12:00:00`)
    }
    if (c.id === 'changement') p.date = formatJourMois(`${c.params?.date}T12:00:00`)
    if (c.id === 'inhabituels') {
      p.liste = ((c.params?.liste ?? []) as { date: string; charge: number }[])
        .map((e) => `${formatJourMois(`${e.date}T12:00:00`)} (${nombre(e.charge)})`).join(', ')
      p.habituel = nombre(Number(c.params?.habituel ?? 0))
    }
    if (c.id === 'semaine') {
      p.jour = new Date(2024, 0, Number(c.params?.jour ?? 1)).toLocaleDateString(i18n.language, { weekday: 'long' })
    }
    for (const k of ['moyenne', 'precedente', 'general', 'moyenneApres', 'moyenneAutres', 'parSemaine', 'avant', 'apres']) if (typeof p[k] === 'number') p[k] = nombre(p[k] as number)
    return t(`s9_k_${c.id}_${c.cle}`, p as Record<string, string>)
  }

  const bouton = (a: string) => {
    switch (a) {
      case 'completer': return <button key={a} type="button" className={boutonLeger} onClick={onCompleter}>{t('s9_a_completer')}</button>
      case 'questions': return <Link key={a} to="/consultations" className={boutonLeger}>{t('s9_a_questions')}</Link>
      case 'resume': return <Link key={a} to="/documents/resume" state={{ du: periode.du, au: periode.au }} className={boutonLeger}>{t('s9_a_resume')}</Link>
      case 'declarations': return <Link key={a} to={`/suivi/historique?du=${periode.du}&au=${periode.au}`} className={boutonLeger}>{t('s9_a_declarations')}</Link>
      default: return null
    }
  }

  /** Le chiffre cle de chaque observation, affiche en grand. */
  function chiffre(c: CarteAnalyse): string | null {
    if (c.cle === 'insuffisant') return null
    const q = (k: string) => c.params?.[k]
    const n = (k: string) => nombre(Number(q(k) ?? 0))
    switch (c.id) {
      case 'tendance': return q('moyenne') != null ? `${n('moyenne')}/10` : null
      case 'pente': return `${c.cle === 'hausse' ? '+' : c.cle === 'baisse' ? '−' : '='}${c.cle === 'stable' ? '' : n('parSemaine')}`
      case 'changement': return `${n('avant')} → ${n('apres')}`
      case 'pic': return `${q('intensite')}/10`
      case 'inhabituels': return String(((q('liste') ?? []) as unknown[]).length)
      case 'regularite': return `${q('joursAvecEntree')}/${q('jours')}`
      case 'serie': return String(q('serie'))
      case 'moment': return `${q('nombre')}/${q('total')}`
      case 'semaine': return new Date(2024, 0, Number(q('jour') ?? 1)).toLocaleDateString(i18n.language, { weekday: 'short' })
      case 'episode': return String(q('jours'))
      case 'zone': return String(q('nombre'))
      case 'ensemble': return `${q('lien')} %`
      case 'lendemain': return `${q('cas')}/${q('sur')}`
      case 'apres_evenement': return `${n('moyenneApres')} / ${n('moyenneAutres')}`
      case 'evolution': return String(((q('liste') ?? []) as unknown[]).length)
      default: return null
    }
  }

  const action = analyse.cartes.find((c) => c.id === 'action')
  const cartes = analyse.cartes.filter((c) => AUTRES.includes(c.id))
  const { stats, synthese: sy } = analyse
  const sans = (o: object) => ({ ...o, interpolation: { escapeValue: false } })
  const nomDe = (e: { type: string; libelle: string | null }) => (e.type === 'autre' && e.libelle ? e.libelle : t(e.type))

  if (stats.total === 0) {
    return (
      <section aria-labelledby="titre-analyse" className="space-y-4">
        <div className="rounded-3xl border border-dashed border-brand-200 bg-white p-8 text-center shadow-doux">
          <span className="mx-auto flex size-14 items-center justify-center rounded-2xl bg-brand-50 text-brand-600"><ClipboardList size={26} /></span>
          <h2 id="titre-analyse" className="mt-4 font-display text-xl font-semibold text-slate-900">{t('an_vide_titre')}</h2>
          <p className="mx-auto mt-1 max-w-md text-sm text-slate-600">{t('an_vide_txt')}</p>
        </div>
        <p className="text-xs text-slate-600">{t('s9_analyse_pied')}</p>
      </section>
    )
  }

  // tendance de l'intensite moyenne par rapport a la periode precedente
  const diff = stats.intensiteMoyenne != null && stats.intensiteMoyennePrecedente != null ? stats.intensiteMoyenne - stats.intensiteMoyennePrecedente : null
  const sens = diff == null ? null : Math.abs(diff) < 0.5 ? 'stable' : diff > 0 ? 'hausse' : 'baisse'
  const IconeSens = sens === 'hausse' ? TrendingUp : sens === 'baisse' ? TrendingDown : Minus
  const c = sy.completude
  const pct = c.total > 0 ? Math.round((100 * (c.avecIntensite + c.avecZone)) / (2 * c.total)) : 0
  const maxJour = Math.max(1, ...sy.serie.map((j) => j.nombre))

  return (
    <section aria-labelledby="titre-analyse" className="space-y-4">
      {/* Synthese de la periode */}
      <div className="bandeau overflow-hidden rounded-3xl p-5 text-white shadow-eleve sm:p-7">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div className="min-w-0">
            <h2 id="titre-analyse" className="flex items-center gap-2 font-display text-xl font-semibold sm:text-2xl">
              <Sparkles size={20} aria-hidden="true" className="shrink-0 text-brand-300" />{t('an_titre')}
            </h2>
            <p className="mt-1 text-sm text-white/80">{t('an_phrase', sans({ n: stats.total, j: stats.joursAvecEntree, types: stats.typesDistincts }))}</p>
          </div>
          <span className="rounded-full bg-white/10 px-3 py-1 text-xs font-medium text-white/85">{formatCourt(analyse.du)} – {formatCourt(analyse.au)}</span>
        </div>

        <dl className="mt-5 grid grid-cols-2 gap-3 lg:grid-cols-4">
          {[
            [t('an_stat_jours'), `${stats.joursAvecEntree}/${analyse.jours}`],
            [t('an_stat_decl'), String(stats.total)],
            [t('an_stat_int'), stats.intensiteMoyenne != null ? `${nombre(stats.intensiteMoyenne)}/10` : '–'],
            [t('an_stat_types'), String(stats.typesDistincts)],
          ].map(([label, valeur]) => (
            <div key={label} className="rounded-2xl bg-white/10 p-3.5 backdrop-blur-sm">
              <dt className="text-xs text-white/75">{label}</dt>
              <dd className="chiffre mt-1 text-2xl font-bold leading-none sm:text-3xl">{valeur}</dd>
            </div>
          ))}
        </dl>
        <p className="mt-3 flex items-center gap-1.5 text-xs text-white/80">
          <IconeSens size={14} aria-hidden="true" className="shrink-0" />
          {sens ? t(`an_t_${sens}`, { prec: nombre(stats.intensiteMoyennePrecedente ?? 0) }) : t('an_t_aucune')}
        </p>

        <div className="mt-5 rounded-2xl bg-white/10 p-4">
          <div className="flex flex-wrap items-baseline justify-between gap-x-4">
            <h3 className="text-sm font-semibold">{t('an_serie')}</h3>
            <p className="text-xs text-white/70">{t('an_serie_aide')}</p>
          </div>
          <div role="img" aria-label={t('an_serie')} className="mt-3 flex h-24 items-end gap-px sm:h-28 sm:gap-0.5">
            {sy.serie.map((j) => {
              const titre = j.nombre === 0 ? t('an_barre_sans', { date: formatCourt(j.date) })
                : t('an_barre', { date: formatCourt(j.date), n: j.nombre, max: j.intensiteMax != null ? `${nombre(j.intensiteMax)}/10` : t('an_nd') })
              if (j.nombre === 0) return <span key={j.date} title={titre} className="h-1 min-w-0 flex-1 rounded-full bg-white/20" />
              const hauteur = j.intensiteMax != null ? 12 + (j.intensiteMax / 10) * 88 : 12 + (j.nombre / maxJour) * 50
              return <span key={j.date} title={titre} style={{ height: `${hauteur}%` }} className={`min-w-0 flex-1 rounded-t-md ${COULEURS_BARRE[niveau(j.intensiteMax)]}`} />
            })}
          </div>
          <div className="mt-2 flex justify-between text-[11px] text-white/70">
            <span>{formatCourt(analyse.du)}</span><span>{formatCourt(analyse.au)}</span>
          </div>
          <ul className="mt-3 flex flex-wrap gap-x-4 gap-y-1.5 text-[11px] text-white/80">
            {[[1, 'an_leg_faible'], [2, 'an_leg_moyen'], [3, 'an_leg_forte'], [0, 'an_leg_nd']].map(([n, cle]) => (
              <li key={cle} className="flex items-center gap-1.5"><span className={`size-2.5 rounded-sm ${COULEURS_PUCE[n as number]}`} />{t(cle as string)}</li>
            ))}
            <li className="flex items-center gap-1.5"><span className="h-1 w-3 rounded-full bg-white/20" />{t('an_leg_sans')}</li>
          </ul>
        </div>
      </div>

      {stats.total < 3 && <p className="rounded-2xl bg-slate-100 px-4 py-3 text-sm text-slate-700">{t('an_peu')}</p>}

      <div className="grid gap-4 lg:grid-cols-5">
        {/* Detail par symptome */}
        <article className="rounded-3xl border border-slate-200 bg-white p-5 shadow-doux lg:col-span-3">
          <h3 className="font-display text-lg font-semibold text-slate-900">{t('an_symptomes')}</h3>
          <ul className="mt-3 divide-y divide-slate-100">
            {sy.symptomes.map((x: SymptomeStat) => (
              <li key={`${x.type}-${x.libelle ?? ''}`} className="py-3">
                <div className="flex flex-wrap items-center gap-x-2 gap-y-1">
                  <span className="font-medium text-slate-900">{nomDe(x)}</span>
                  {x.etat && <span className={`rounded-full px-2 py-0.5 text-[11px] font-semibold ${x.etat === 'hausse' || x.etat === 'nouveau' ? 'bg-brand-50 text-brand-700' : 'bg-slate-100 text-slate-700'}`}>{t(`an_etat_${x.etat}`)}</span>}
                  {x.enCours && <span className="rounded-full bg-brand-800 px-2 py-0.5 text-[11px] font-semibold text-white">{t('an_en_cours')}</span>}
                </div>
                <div className="mt-1.5 flex items-center gap-3">
                  <div className="h-2 min-w-0 flex-1 overflow-hidden rounded-full bg-slate-100" role="img" aria-label={x.intensiteMoyenne != null ? t('an_int_moy', { v: nombre(x.intensiteMoyenne) }) : t('an_int_nd')}>
                    {x.intensiteMoyenne != null && <div style={{ width: `${Math.max(6, x.intensiteMoyenne * 10)}%` }} className="h-full rounded-full bg-gradient-to-r from-brand-300 to-brand-600" />}
                  </div>
                  <span className="chiffre w-14 shrink-0 text-end text-sm font-semibold text-slate-900">{x.intensiteMoyenne != null ? `${nombre(x.intensiteMoyenne)}/10` : '–'}</span>
                </div>
                <p className="mt-1 text-xs text-slate-600">{t('an_symptome_fois', { n: x.nombre, j: x.jours })}</p>
              </li>
            ))}
          </ul>
          {(sy.nouveaux.length > 0 || sy.disparus.length > 0) && (
            <div className="mt-2 space-y-3 border-t border-slate-100 pt-4">
              {([['an_nouveaux', sy.nouveaux, 'bg-brand-50 text-brand-700'], ['an_disparus', sy.disparus, 'bg-slate-100 text-slate-700']] as const).map(([cle, liste, classe]) => liste.length > 0 && (
                <div key={cle}>
                  <h4 className="text-xs font-semibold text-slate-700">{t(cle)}</h4>
                  <div className="mt-1.5 flex flex-wrap gap-1.5">{liste.map((e) => <span key={`${e.type}${e.libelle}`} className={`rounded-full px-2.5 py-1 text-xs font-medium ${classe}`}>{nomDe(e)}</span>)}</div>
                </div>
              ))}
            </div>
          )}
        </article>

        {/* Points a evoquer en consultation */}
        <article className="flex flex-col rounded-3xl border border-brand-200 bg-brand-50/60 p-5 shadow-doux lg:col-span-2">
          <h3 className="flex items-center gap-2 font-display text-lg font-semibold text-slate-900"><ClipboardList size={18} aria-hidden="true" className="text-brand-600" />{t('an_aborder')}</h3>
          <p className="mt-1 text-sm text-slate-600">{t('an_aborder_sous')}</p>
          {sy.aborder.length === 0 ? <p className="mt-4 text-sm text-slate-700">{t('an_ab_vide')}</p> : (
            <ul className="mt-4 space-y-2.5">
              {sy.aborder.map((p: PointAborder, i) => {
                const q = (p.params ?? {}) as Record<string, unknown>
                const valeurs: Record<string, unknown> = { nom: nomDe({ type: String(q.type), libelle: (q.libelle as string | null) ?? null }) }
                for (const k of ['jours', 'intensite']) if (q[k] != null) valeurs[k] = q[k]
                for (const k of ['moyenne', 'precedente']) if (typeof q[k] === 'number') valeurs[k] = nombre(q[k] as number)
                if (q.date) valeurs.date = formatJourMois(`${q.date}T12:00:00`)
                return (
                  <li key={`${p.id}${i}`} className="flex gap-2.5 rounded-xl bg-white p-3 text-sm leading-relaxed text-slate-800 shadow-doux">
                    <span aria-hidden="true" className="mt-1.5 size-2 shrink-0 rounded-full bg-brand-500" />
                    <span>{t(`an_ab_${p.id}`, sans(valeurs))}</span>
                  </li>
                )
              })}
            </ul>
          )}
          <div className="mt-auto flex flex-wrap gap-2 pt-4">
            <Link to="/consultations" className="btn-lumina rounded-xl px-4 py-2 text-sm font-semibold text-white">{t('s9_a_questions')}</Link>
            <Link to="/documents/resume" state={{ du: analyse.du, au: analyse.au }} className={boutonLeger}>{t('s9_a_resume')}</Link>
          </div>
        </article>
      </div>

      {/* Conseils de confort */}
      {sy.conseils.length > 0 && (
        <div>
          <h3 className="mb-1 flex items-center gap-3 text-sm font-semibold text-brand-800">
            <span>{t('an_conseils')}</span><span aria-hidden="true" className="h-px flex-1 bg-brand-200" />
          </h3>
          <p className="mb-3 text-sm text-slate-600">{t('an_conseils_sous')}</p>
          <div className="grid grid-cols-[repeat(auto-fill,minmax(min(100%,20rem),1fr))] gap-4">
            {sy.conseils.map((cs) => {
              const Icone = ICONES_CONSEIL[cs.type]
              return (
                <article key={cs.type} className="flex flex-col rounded-3xl border border-slate-200 bg-white p-5 shadow-doux">
                  <h4 className="flex items-center gap-2.5 font-display text-lg font-semibold text-slate-900">
                    <span className="flex size-9 items-center justify-center rounded-xl bg-brand-50 text-brand-600"><Icone size={18} aria-hidden="true" /></span>
                    {t(cs.type)}
                  </h4>
                  {cs.alertes.length > 0 && (
                    <div role="note" className="mt-3 rounded-2xl bg-brand-800 p-3.5 text-white">
                      <p className="flex items-center gap-2 text-sm font-semibold"><ShieldAlert size={16} aria-hidden="true" className="shrink-0 text-brand-300" />{t('an_alerte')}</p>
                      <p className="mt-1 text-xs text-white/80">{t('an_alerte_intro')}</p>
                      <ul className="mt-1 list-disc space-y-0.5 ps-5 text-xs text-white/90">{cs.alertes.map((a) => <li key={a}>{t(`an_al_${a}`)}</li>)}</ul>
                    </div>
                  )}
                  <ul className="mt-3 space-y-2">
                    {[1, 2, 3, 4].map((n) => (
                      <li key={n} className="flex gap-2 text-sm leading-relaxed text-slate-800">
                        <CheckCircle2 size={16} aria-hidden="true" className="mt-0.5 shrink-0 text-brand-500" /><span>{t(`an_cs_${cs.type}_${n}`)}</span>
                      </li>
                    ))}
                  </ul>
                  <details className="mt-3 rounded-xl bg-slate-50 p-3 text-sm text-slate-700">
                    <summary className="cursor-pointer font-semibold text-slate-900">{t('an_appeler')}</summary>
                    <p className="mt-2 leading-relaxed">{t(`an_cs_${cs.type}_appel`)}</p>
                  </details>
                  <a href={SOURCES[cs.type]} target="_blank" rel="noopener noreferrer" className="mt-auto pt-3 text-xs font-medium text-brand-700 underline-offset-2 hover:underline">{t('an_source')}</a>
                </article>
              )
            })}
          </div>
          <p className="mt-3 text-xs text-slate-600">{t('an_conseils_pied')}</p>
        </div>
      )}

      {/* Autres observations calculees */}
      {cartes.length > 0 && (
        <div>
          <h3 className="mb-3 flex items-center gap-3 text-sm font-semibold text-brand-800">
            <span>{t('an_autres')}</span><span aria-hidden="true" className="h-px flex-1 bg-brand-200" />
          </h3>
          <div className="grid grid-cols-[repeat(auto-fill,minmax(min(100%,20rem),1fr))] gap-3">
            {cartes.map((car) => {
              const Icone = ICONES[car.id]
              const gros = chiffre(car)
              return (
                <article key={car.id} className="flex overflow-hidden rounded-2xl border border-slate-200 bg-white shadow-doux">
                  <div className="flex w-24 shrink-0 flex-col items-center justify-center gap-1 bg-brand-50 px-2 py-3 text-center text-brand-700">
                    <Icone size={16} aria-hidden="true" />
                    {gros && <span className="chiffre text-xl font-bold leading-none">{gros}</span>}
                  </div>
                  <div className="min-w-0 flex-1 p-3.5">
                    <h4 className="text-sm font-semibold text-slate-900">{t(`s9_c_${car.id}`)}</h4>
                    <p className="mt-1 text-sm leading-relaxed text-slate-700">{texte(car)}</p>
                  </div>
                </article>
              )
            })}
          </div>
        </div>
      )}

      {/* Qualite des declarations + action */}
      <div className="grid gap-4 lg:grid-cols-5">
        <article className="rounded-3xl border border-slate-200 bg-white p-5 shadow-doux lg:col-span-2">
          <h3 className="font-display text-lg font-semibold text-slate-900">{t('an_compl')}</h3>
          <p className="chiffre mt-2 text-sm font-semibold text-brand-700">{t('an_compl_pct', { pct })}</p>
          <div className="mt-3 space-y-2.5">
            {([['an_compl_int', c.avecIntensite], ['an_compl_zone', c.avecZone], ['an_compl_duree', c.avecDuree]] as const).map(([cle, n]) => (
              <div key={cle}>
                <div className="flex justify-between text-xs text-slate-700"><span>{t(cle)}</span><span className="chiffre">{n}/{c.total}</span></div>
                <div className="mt-1 h-1.5 overflow-hidden rounded-full bg-slate-100"><div style={{ width: `${c.total ? (100 * n) / c.total : 0}%` }} className="h-full rounded-full bg-brand-500" /></div>
              </div>
            ))}
          </div>
          <p className="mt-3 text-xs text-slate-600">{t('an_compl_aide')}</p>
        </article>

        {action && (
          <div className="flex flex-col justify-center rounded-3xl bg-brand-800 p-5 text-white sm:p-6 lg:col-span-3">
            <h3 className="font-display text-lg font-semibold">{t('s9_c_action')}</h3>
            <p className="mt-1 text-sm text-white/85">{texte(action)}</p>
            {action.actions && action.actions.length > 0 && <div className="mt-4 flex flex-wrap gap-2">{action.actions.map(bouton)}</div>}
          </div>
        )}
      </div>
      <p className="text-xs text-slate-600">{t('s9_analyse_pied')}</p>
    </section>
  )
}
