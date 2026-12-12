import { useQuery } from '@tanstack/react-query'
import { CalendarClock, FileText, List, Plus, Route, Search, Waypoints } from 'lucide-react'
import { Fragment, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router-dom'
import { listerDocuments } from '../../api/phase7'
import { messageErreur } from '../../api/client'
import type { Evenement } from '../../api/types'
import Actions from '../../components/Actions'
import ConfirmerSuppression from '../../components/ConfirmerSuppression'
import DateBloc from '../../components/DateBloc'
import { Chargement, Erreur, Vide } from '../../components/Etats'
import type { Champ, Valeurs } from '../../components/Formulaire'
import FormModal from '../../components/FormModal'
import { Badge } from '../../components/Pastille'
import Modal from '../../components/Modal'
import Chemin from './Chemin'
import Preparation from './Preparation'
import { bouton } from '../../components/ui'
import { useCrud } from '../../hooks/useCrud'
import { formatCourt, formatJourMois } from '../../lib/format'
import { ICONES_EVENEMENT, TYPES_EVENEMENT } from '../../lib/symptomes'

type Filtre = 'tous' | 'a_venir' | 'passe'

const cleMois = (iso: string) => iso.slice(0, 7)

export default function MonParcours() {
  const { t, i18n } = useTranslation()
  const crud = useCrud<Evenement>('/evenements')
  const [vue, setVue] = useState<'chemin' | 'liste'>('chemin')
  const [detail, setDetail] = useState<Evenement | null>(null)
  const [filtre, setFiltre] = useState<Filtre>('tous')
  const [type, setType] = useState('')
  const [recherche, setRecherche] = useState('')
  const docs = useQuery({ queryKey: ['documents', 'parcours'], queryFn: () => listerDocuments('', '') })
  const docsParEvenement = new Map<number, { id: number; nom: string }[]>()
  for (const d of docs.data ?? []) if (d.evenementId != null) docsParEvenement.set(d.evenementId, [...(docsParEvenement.get(d.evenementId) ?? []), { id: d.id, nom: d.nom }])
  const nbDocs = [...docsParEvenement.values()].reduce((n, l) => n + l.length, 0)
  const [creation, setCreation] = useState(false)
  const [edition, setEdition] = useState<Evenement | null>(null)
  const [suppression, setSuppression] = useState<Evenement | null>(null)

  const liste = [...(crud.liste ?? [])].sort((a, b) => a.dateEvenement.localeCompare(b.dateEvenement))
  const q = recherche.trim().toLowerCase()
  const visibles = liste.filter((e) =>
    (filtre === 'tous' || e.statut === filtre) && (type === '' || e.type === type)
    && (q === '' || e.titre.toLowerCase().includes(q) || (e.description ?? '').toLowerCase().includes(q)))
  const nbPasses = liste.filter((e) => e.statut === 'passe').length
  const nbAVenir = liste.length - nbPasses
  const progression = liste.length ? Math.round((nbPasses / liste.length) * 100) : 0
  const prochaine = liste.find((e) => e.statut === 'a_venir')
  const joursAvant = prochaine ? Math.max(0, Math.round((new Date(`${prochaine.dateEvenement}T00:00`).getTime() - new Date().setHours(0, 0, 0, 0)) / 86_400_000)) : 0
  const precedente = [...liste].reverse().find((e) => e.statut === 'passe') ?? null
  const premierAVenirVisible = visibles.find((e) => e.statut === 'a_venir')
  const parType = TYPES_EVENEMENT.map((v) => ({ type: v, n: liste.filter((e) => e.type === v).length })).filter((x) => x.n > 0).sort((a, b) => b.n - a.n)
  const plusGrand = parType[0]?.n ?? 1

  // regroupement par mois, dans l'ordre chronologique
  const mois: { cle: string; elements: Evenement[] }[] = []
  for (const e of visibles) {
    const cle = cleMois(e.dateEvenement)
    const dernier = mois[mois.length - 1]
    if (dernier && dernier.cle === cle) dernier.elements.push(e)
    else mois.push({ cle, elements: [e] })
  }
  const nomMois = (cle: string) => new Intl.DateTimeFormat(i18n.language.startsWith('ar') ? 'ar-MA' : 'fr-FR', { month: 'long', year: 'numeric' }).format(new Date(`${cle}-15T12:00`))

  const champs: Champ[] = [
    { nom: 'type', libelle: 'type', type: 'select', requis: true, options: TYPES_EVENEMENT.map((v) => ({ valeur: v, texte: t(v) })) },
    { nom: 'dateEvenement', libelle: 'date', type: 'date', requis: true },
    { nom: 'titre', libelle: 'titre', requis: true, longueur: 200 },
    { nom: 'description', libelle: 'description', type: 'textarea' },
  ]
  const fermer = () => { setCreation(false); setEdition(null) }
  const boutonAjout = <button type="button" className={bouton} onClick={() => setCreation(true)}><Plus size={18} />{t('ajouter_evenement')}</button>

  const chiffres = [
    { libelle: t('v19_total'), valeur: liste.length },
    { libelle: t('passe'), valeur: nbPasses },
    { libelle: t('a_venir'), valeur: nbAVenir },
    { libelle: t('v19_docs'), valeur: nbDocs },
  ]

  return (
    <div className="space-y-4">
      {/* Accueil : titre, chiffres, frise de toutes les etapes */}
      <section className="bandeau rounded-3xl p-6 sm:p-9">
        <div aria-hidden="true" className="pointer-events-none absolute inset-0 -z-10 overflow-hidden rounded-3xl">
          <svg viewBox="0 0 400 140" preserveAspectRatio="none" className="absolute end-0 top-2 h-32 w-3/5 text-white/[0.18]" fill="none" stroke="currentColor" strokeWidth="3" strokeLinecap="round" strokeDasharray="2 9">
            <path d="M0 110 C60 110 70 30 130 40 S200 120 260 80 S330 10 400 30" />
          </svg>
        </div>
        <div className="flex flex-wrap items-start justify-between gap-5">
          <div className="max-w-2xl">
            <h1 className="text-4xl font-semibold text-white sm:text-5xl">{t('m_parcours')}</h1>
            <p className="mt-3 text-base leading-relaxed text-white/80">{t('sous_parcours')}</p>
          </div>
          {boutonAjout}
        </div>
        {liste.length > 0 && (
          <>
            <dl className="mt-8 grid grid-cols-2 gap-px overflow-hidden rounded-2xl bg-white/20 lg:grid-cols-4">
              {chiffres.map((c) => (
                <div key={c.libelle} className="bg-brand-900/60 px-5 py-4">
                  <dt className="text-sm text-white/80">{c.libelle}</dt>
                  <dd className="chiffre mt-1 text-4xl font-semibold text-white">{c.valeur}</dd>
                </div>
              ))}
            </dl>
          </>
        )}
      </section>

      {crud.erreur && <Erreur message={messageErreur(crud.erreur)} />}
      {crud.chargement && <Chargement />}
      {!crud.chargement && !crud.erreur && liste.length === 0 && (
        <Vide Icone={Route} titre={t('vide_parcours')} texte={t('vide_parcours_txt')} action={boutonAjout} />
      )}

      {liste.length > 0 && (
        <>
          {prochaine
            ? <Preparation prochaine={prochaine} precedente={precedente} nbDocuments={(docsParEvenement.get(prochaine.id) ?? []).length} />
            : <p className="rounded-2xl border border-dashed border-brand-300 bg-brand-50/60 p-5 text-sm text-brand-800">{t('v20_sans_prochaine')}</p>}

          <div role="tablist" aria-label={t('m_parcours')} className="inline-flex max-w-full overflow-x-auto rounded-2xl border border-slate-200 bg-white p-1.5 shadow-doux">
            {([['chemin', Waypoints, 'v20_vue_chemin'], ['liste', List, 'v20_vue_liste']] as const).map(([id, Icone, cle]) => (
              <button key={id} type="button" role="tab" aria-selected={vue === id} onClick={() => setVue(id)}
                className={`inline-flex items-center gap-2 rounded-xl px-5 py-2.5 text-sm font-semibold transition ${vue === id ? 'bg-brand-600 text-white shadow-sm' : 'text-slate-700 hover:bg-brand-50'}`}>
                <Icone size={16} aria-hidden="true" />{t(cle)}
              </button>
            ))}
          </div>

          {vue === 'chemin' && (
            <section aria-labelledby="t-chemin" className="rounded-3xl border border-slate-200 bg-white p-5 shadow-doux sm:p-7">
              <h2 id="t-chemin" className="mb-2 font-display text-lg font-semibold text-slate-900">{t('v20_chemin_titre')}</h2>
              <Chemin liste={liste} onOuvrir={setDetail} />
            </section>
          )}

          {vue === 'liste' && (
            <div className="grid items-start gap-4 xl:grid-cols-[minmax(0,1fr)_21rem]">
              <div className="space-y-4">
            <div className="flex flex-wrap items-center gap-3 rounded-2xl border border-slate-200 bg-white p-2 shadow-doux">
              <div className="inline-flex rounded-xl bg-slate-100 p-1" role="group">
                {(['tous', 'a_venir', 'passe'] as Filtre[]).map((f) => (
                  <button key={f} type="button" aria-pressed={filtre === f} onClick={() => setFiltre(f)}
                    className={`rounded-lg px-4 py-2 text-sm font-semibold transition ${filtre === f ? 'bg-brand-600 text-white shadow-sm' : 'text-slate-700 hover:text-slate-900'}`}>
                    {t(f)}
                  </button>
                ))}
              </div>
              <label className="relative min-w-48 flex-1">
                <Search size={16} className="pointer-events-none absolute start-3.5 top-1/2 -translate-y-1/2 text-slate-500" />
                <input type="search" value={recherche} onChange={(e) => setRecherche(e.target.value)} placeholder={t('q11_rechercher')} aria-label={t('q11_rechercher')}
                  className="w-full rounded-xl border border-slate-200 bg-white py-2.5 pe-4 ps-10 text-sm outline-none transition focus:border-brand-400 focus:ring-4 focus:ring-brand-100" />
              </label>
            </div>
            <div className="flex flex-wrap gap-2" role="group" aria-label={t('type')}>
              {['', ...TYPES_EVENEMENT].map((v) => (
                <button key={v || 'tous'} type="button" aria-pressed={type === v} onClick={() => setType(v)}
                  className={`rounded-full px-3.5 py-1.5 text-xs font-semibold transition ${type === v ? 'bg-brand-700 text-white' : 'bg-white text-slate-700 ring-1 ring-slate-200 hover:ring-brand-300'}`}>
                  {v === '' ? t('tous') : t(v)}
                </button>
              ))}
            </div>

            {visibles.length === 0 && <p className="py-8 text-center text-sm text-slate-600">{t('v19_aucune_etape')}</p>}

            {mois.map(({ cle, elements }) => (
              <section key={cle} aria-label={nomMois(cle)}>
                <h2 className="mb-3 flex items-center gap-3 text-sm font-semibold capitalize text-brand-800">
                  <span>{nomMois(cle)}</span><span className="rounded-full bg-brand-50 px-2 py-0.5 text-xs text-brand-700">{elements.length}</span>
                  <span aria-hidden="true" className="h-px flex-1 bg-brand-200" />
                </h2>
                <ol className="space-y-3">
                  {elements.map((e) => {
                    const Icone = ICONES_EVENEMENT[e.type] ?? CalendarClock
                    const venir = e.statut === 'a_venir'
                    const marque = premierAVenirVisible?.id === e.id && visibles.some((x) => x.statut === 'passe')
                    return (
                      <Fragment key={e.id}>
                        {marque && (
                          <li aria-hidden="true" className="flex items-center gap-3 py-1 text-xs font-bold text-brand-700">
                            <span className="h-px flex-1 bg-brand-600" /><span className="rounded-full bg-brand-600 px-3 py-1 text-white">{t('v19_aujourdhui')}</span><span className="h-px flex-1 bg-brand-600" />
                          </li>
                        )}
                        <li className={`flex gap-4 rounded-2xl border bg-white p-4 shadow-doux transition hover:border-brand-300 sm:p-5 ${venir ? 'border-brand-200' : 'border-slate-200'}`}>
                          <DateBloc date={e.dateEvenement} accent={venir} />
                          <div className="min-w-0 flex-1">
                            <div className="flex items-start justify-between gap-3">
                              <div className="min-w-0">
                                <h3 className="text-base font-semibold leading-snug text-slate-900">{e.titre}</h3>
                                <div className="mt-2 flex flex-wrap items-center gap-2">
                                  <span className="inline-flex items-center gap-1.5 rounded-full bg-brand-50 px-2.5 py-1 text-xs font-semibold text-brand-700"><Icone size={13} aria-hidden="true" />{t(e.type)}</span>
                                  <Badge ton={venir ? 'brand' : 'slate'}>{t(e.statut)}</Badge>
                                </div>
                              </div>
                              <Actions onModifier={() => setEdition(e)} onSupprimer={() => setSuppression(e)} />
                            </div>
                            {e.description && <p className="mt-3 text-sm leading-relaxed text-slate-700">{e.description}</p>}
                            {(docsParEvenement.get(e.id) ?? []).length > 0 && (
                              <div className="mt-3 flex flex-wrap gap-2 border-t border-slate-100 pt-3">
                                {docsParEvenement.get(e.id)!.map((d) => (
                                  <Link key={d.id} to={`/documents/${d.id}`} className="inline-flex max-w-full items-center gap-1.5 rounded-lg bg-slate-50 px-3 py-1.5 text-xs font-semibold text-brand-700 ring-1 ring-slate-200 transition hover:bg-brand-50">
                                    <FileText size={13} /><span className="truncate">{d.nom}</span>
                                  </Link>
                                ))}
                              </div>
                            )}
                          </div>
                        </li>
                      </Fragment>
                    )
                  })}
                </ol>
              </section>
            ))}
              </div>
              <aside className="space-y-4 xl:sticky xl:top-6">
            {parType.length > 0 && (
              <section className="rounded-2xl border border-slate-200 bg-white p-5 shadow-doux">
                <h2 className="mb-3 border-b border-slate-100 pb-3 text-sm font-semibold text-slate-900">{t('v19_par_type')}</h2>
                <ul className="space-y-3">
                  {parType.map(({ type: v, n }) => {
                    const Icone = ICONES_EVENEMENT[v] ?? CalendarClock
                    return (
                      <li key={v} className="flex items-center gap-3 text-sm">
                        <span className="flex size-8 shrink-0 items-center justify-center rounded-lg bg-brand-50 text-brand-600"><Icone size={15} aria-hidden="true" /></span>
                        <span className="w-28 shrink-0 truncate text-slate-800">{t(v)}</span>
                        <span className="h-2 flex-1 overflow-hidden rounded-full bg-slate-100"><span className="block h-full rounded-full bg-brand-500" style={{ width: `${(100 * n) / plusGrand}%` }} /></span>
                        <span className="w-5 text-end font-semibold text-slate-900">{n}</span>
                      </li>
                    )
                  })}
                </ul>
              </section>
            )}
              </aside>
            </div>
          )}
        </>
      )}

      <Modal ouvert={detail != null} titre={t('v20_detail')} onClose={() => setDetail(null)}>
        {detail && (() => {
          const IcD = ICONES_EVENEMENT[detail.type] ?? CalendarClock
          const venir = detail.statut === 'a_venir'
          return (
            <div className="space-y-4">
              <div className="flex items-start gap-4">
                <DateBloc date={detail.dateEvenement} accent={venir} />
                <div className="min-w-0 flex-1">
                  <h3 className="text-lg font-semibold text-slate-900">{detail.titre}</h3>
                  <div className="mt-2 flex flex-wrap items-center gap-2">
                    <span className="inline-flex items-center gap-1.5 rounded-full bg-brand-50 px-2.5 py-1 text-xs font-semibold text-brand-700"><IcD size={13} aria-hidden="true" />{t(detail.type)}</span>
                    <Badge ton={venir ? 'brand' : 'slate'}>{t(detail.statut)}</Badge>
                  </div>
                </div>
                <Actions onModifier={() => { setEdition(detail); setDetail(null) }} onSupprimer={() => { setSuppression(detail); setDetail(null) }} />
              </div>
              {detail.description && <p className="text-sm leading-relaxed text-slate-700">{detail.description}</p>}
              {(docsParEvenement.get(detail.id) ?? []).length > 0 && (
                <div className="flex flex-wrap gap-2 border-t border-slate-100 pt-3">
                  {docsParEvenement.get(detail.id)!.map((d) => (
                    <Link key={d.id} to={`/documents/${d.id}`} className="inline-flex max-w-full items-center gap-1.5 rounded-lg bg-slate-50 px-3 py-1.5 text-xs font-semibold text-brand-700 ring-1 ring-slate-200 hover:bg-brand-50">
                      <FileText size={13} /><span className="truncate">{d.nom}</span>
                    </Link>
                  ))}
                </div>
              )}
            </div>
          )
        })()}
      </Modal>

      <FormModal ouvert={creation || edition != null} titre={t(edition ? 'modifier_evenement' : 'ajouter_evenement')}
        champs={champs} initial={(edition as unknown as Valeurs) ?? undefined} onClose={fermer}
        envoyer={(v) => crud.enregistrer(edition?.id, v)} />
      <ConfirmerSuppression ouvert={suppression != null} onClose={() => setSuppression(null)}
        onConfirmer={() => crud.supprimer(suppression!.id)} />
    </div>
  )
}
