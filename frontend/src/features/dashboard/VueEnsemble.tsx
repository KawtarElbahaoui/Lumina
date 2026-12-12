import { useQuery } from '@tanstack/react-query'
import {
  ArrowRight, Bell, CalendarClock, CalendarPlus, Compass, FileUp, HeartPulse, Map as IconeCarte, Pill,
  Smile, Stethoscope, Sun, Wind, type LucideIcon,
} from 'lucide-react'
import type { CSSProperties, ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router-dom'
import { api, messageErreur } from '../../api/client'
import { listerRappels } from '../../api/phase8'
import type { Dashboard, Evenement } from '../../api/types'
import DateBloc from '../../components/DateBloc'
import { Chargement, Erreur } from '../../components/Etats'
import { useAuth } from '../../hooks/useAuth'
import { formatCourt, formatHeure, formatLong } from '../../lib/format'
import DiaporamaEntete from './DiaporamaEntete'
import Humeur from './Humeur'
import ParcoursAnime from './ParcoursAnime'
import PourVous from './PourVous'
import Respiration from './Respiration'
import RubanJour, { pointsDuJour } from './RubanJour'
import SemaineSuivi from './SemaineSuivi'

const decalage = (ms: number) => ({ '--d': `${ms}ms` }) as CSSProperties
const salut = (h: number) => (h < 5 ? 's9_salut_nuit' : h < 12 ? 's9_salut_matin' : h < 18 ? 's9_salut_aprem' : 's9_salut_soir')

/** nombre de jours calendaires entre aujourd'hui et une date (0 = aujourd'hui). */
function joursAvant(iso: string, maintenant: Date) {
  const a = new Date(maintenant.getFullYear(), maintenant.getMonth(), maintenant.getDate()).getTime()
  const d = new Date(iso)
  return Math.round((new Date(d.getFullYear(), d.getMonth(), d.getDate()).getTime() - a) / 86400000)
}

/** Carte du tableau de bord : fond blanc, fine bordure, pastille rose, titre, filet, lien d'action. */
function Carte({ Icone, titre, lien, texteLien, retard = 0, className = '', children }: {
  Icone: LucideIcon; titre: string; lien?: string; texteLien?: string; retard?: number; className?: string; children: ReactNode
}) {
  return (
    <section style={decalage(retard)} className={`anim-entree flex min-w-0 flex-col rounded-2xl border border-slate-200 bg-white p-5 shadow-doux sm:p-6 ${className}`}>
      <header className="mb-4 flex items-center gap-3 border-b border-slate-100 pb-4">
        <span className="flex size-9 shrink-0 items-center justify-center rounded-lg bg-brand-50 text-brand-600"><Icone size={18} /></span>
        <h3 className="min-w-0 flex-1 font-display text-base font-semibold leading-snug text-slate-900">{titre}</h3>
        {lien && (
          <Link to={lien} className="inline-flex shrink-0 items-center gap-1 text-sm font-semibold text-brand-700 hover:underline">
            {texteLien}<ArrowRight size={14} className="rtl:-scale-x-100" />
          </Link>
        )}
      </header>
      <div className="flex min-h-0 flex-1 flex-col justify-center">{children}</div>
    </section>
  )
}

/** Titre de section : un libelle, une phrase, un filet. Pas de fond, pour laisser la place aux cartes. */
function Rubrique({ titre, sous, children }: { titre: string; sous: string; children: ReactNode }) {
  return (
    <section>
      <div className="mb-4 flex items-baseline gap-x-4 gap-y-1 border-b border-brand-200 pb-3 max-sm:flex-col">
        <h2 className="font-display text-xl font-semibold text-slate-900">{titre}</h2>
        <p className="text-sm text-slate-600">{sous}</p>
      </div>
      {children}
    </section>
  )
}

/** Chiffre du jour : blanc, un seul accent rose sur le nombre. */
function Tuile({ Icone, valeur, libelle, lien, retard }: { Icone: LucideIcon; valeur: ReactNode; libelle: string; lien: string; retard: number }) {
  return (
    <Link to={lien} style={decalage(retard)}
      className="anim-entree group flex items-center gap-4 rounded-2xl border border-slate-200 bg-white p-4 shadow-doux transition hover:border-brand-300 sm:p-5">
      <span className="flex size-11 shrink-0 items-center justify-center rounded-xl bg-brand-50 text-brand-600 transition group-hover:bg-brand-100"><Icone size={21} /></span>
      <span className="min-w-0">
        <span className="chiffre block text-3xl font-bold leading-none text-brand-700">{valeur}</span>
        <span className="mt-1.5 block text-sm leading-snug text-slate-600">{libelle}</span>
      </span>
    </Link>
  )
}

/** Ruban rose de sensibilisation, dessine en filigrane dans l'accueil. */
function Ruban({ className }: { className: string }) {
  return (
    <svg aria-hidden="true" viewBox="0 0 100 140" fill="none" stroke="currentColor" strokeWidth="11" strokeLinecap="round" strokeLinejoin="round" className={`pointer-events-none absolute ${className}`}>
      <path d="M50 14C25 14 17 42 33 63L69 127" />
      <path d="M50 14C75 14 83 42 67 63L31 127" />
    </svg>
  )
}

export default function VueEnsemble() {
  const { t } = useTranslation()
  const { patiente } = useAuth()
  const maintenant = new Date()
  const nowMin = maintenant.getHours() * 60 + maintenant.getMinutes()

  const dashboard = useQuery({ queryKey: ['dashboard'], queryFn: async () => (await api.get<Dashboard>('/dashboard')).data })
  const evenements = useQuery({ queryKey: ['evenements', 'accueil'], queryFn: async () => (await api.get<Evenement[]>('/evenements', { params: { limit: 200 } })).data })
  const rappels = useQuery({ queryKey: ['rappels', 'accueil'], queryFn: listerRappels })

  if (dashboard.error) return <Erreur message={messageErreur(dashboard.error)} />
  if (!dashboard.data) return <Chargement />
  const data = dashboard.data

  const prochainRdv = data.prochainsRendezVous.find((r) => new Date(r.dateHeure).getTime() >= Date.now() - 3600000) ?? data.prochainsRendezVous[0]
  const points = pointsDuJour(rappels.data ?? [], data.prochainsRendezVous, maintenant)
  const prisesAVenir = points.filter((p) => p.genre === 'prise' && p.minutes >= nowMin).length
  const prenom = patiente?.prenom ? `, ${patiente.prenom}` : ''
  const delai = prochainRdv ? joursAvant(prochainRdv.dateHeure, maintenant) : null
  const libelleDelai = delai === null ? '' : delai <= 0 ? t('v15_aujourdhui_rdv') : delai === 1 ? t('v15_demain') : t('v15_dans_jours', { n: delai })

  const actions = [
    { Icone: Stethoscope, texte: 'v15_a_symptome', lien: '/suivi' },
    { Icone: CalendarPlus, texte: 'v15_a_rdv', lien: '/consultations' },
    { Icone: FileUp, texte: 'v15_a_document', lien: '/documents' },
  ]

  return (
    <div className="space-y-4">
      {/* Accueil */}
      <section className="bandeau anim-entree overflow-hidden rounded-3xl p-5 sm:p-7">
        <DiaporamaEntete />
        <Ruban className="end-6 top-1/2 h-[135%] -translate-y-1/2 text-white/[0.09] sm:end-14" />
        <div className="relative">
          <p className="inline-flex items-center gap-2 text-sm text-white/80 first-letter:uppercase"><Sun size={15} />{formatLong(maintenant)}</p>
          <h1 className="mt-3 max-w-3xl text-4xl font-semibold text-white sm:text-5xl">{t(salut(maintenant.getHours()))}{prenom}</h1>
          {data.messageMotivation && (
            <p className="mt-4 flex max-w-xl items-start gap-3 border-s-2 border-white/40 ps-4 text-sm leading-relaxed text-white/90">
              {data.messageMotivation}
            </p>
          )}
          <nav aria-label={t('v15_actions')} className="mt-7 grid grid-cols-2 gap-2.5 sm:flex sm:flex-wrap">
            {actions.map(({ Icone, texte, lien }) => (
              <Link key={lien} to={lien} className="inline-flex items-center gap-2 rounded-xl bg-white px-4 py-2.5 text-sm font-semibold text-brand-800 transition hover:bg-brand-50">
                <Icone size={16} className="shrink-0 text-brand-600" /><span className="min-w-0">{t(texte)}</span>
              </Link>
            ))}
          </nav>
        </div>
      </section>

      {/* Quatre chiffres du jour */}
      <div className="grid grid-cols-2 gap-3 lg:grid-cols-4 lg:gap-4">
        <Tuile Icone={Pill} valeur={prisesAVenir} libelle={t('v15_c_prises')} lien="/rappels-medicaments" retard={80} />
        <Tuile Icone={CalendarClock} valeur={delai === null ? '–' : delai <= 0 ? t('v15_c_auj') : `J-${delai}`} libelle={t('v15_c_rdv')} lien="/consultations" retard={140} />
        <Tuile Icone={HeartPulse} valeur={data.symptomes7Jours.nombre} libelle={t('v15_c_symptomes')} lien="/suivi" retard={200} />
        <Tuile Icone={Bell} valeur={data.notificationsNonLues} libelle={t('v15_c_notifs')} lien="/notifications" retard={260} />
      </div>

      <Rubrique titre={t('v15_rub_auj')} sous={t('v15_rub_auj_sous')}>
        <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-12">
          <Carte Icone={Pill} titre={t('v15_ruban_titre')} className="md:col-span-2 lg:col-span-8" retard={100}>
            <RubanJour points={points} maintenant={maintenant} />
          </Carte>
          <Carte Icone={CalendarClock} titre={t('prochain_rdv')} className="lg:col-span-4" retard={160}>
            {prochainRdv ? (
              <>
                <div className="flex items-center gap-4">
                  <DateBloc date={prochainRdv.dateHeure} accent />
                  <div className="min-w-0">
                    <p className="truncate font-semibold text-slate-900">{prochainRdv.titre}</p>
                    <p className="text-sm text-slate-500">{formatCourt(prochainRdv.dateHeure)} · {formatHeure(prochainRdv.dateHeure)}</p>
                    {prochainRdv.professionnel && <p className="truncate text-xs text-slate-500">{prochainRdv.professionnel}</p>}
                  </div>
                </div>
                <p className="mt-4 self-start rounded-full bg-brand-50 px-3.5 py-1 text-sm font-semibold text-brand-700">{libelleDelai}</p>
                {prochainRdv.lieu && <p className="mt-3 text-sm text-slate-600">{prochainRdv.lieu}</p>}
              </>
            ) : <p className="text-sm text-slate-600">{t('s9_rdv_aucun')}</p>}
            <Link to="/consultations" className="mt-5 inline-flex items-center gap-1.5 self-start text-sm font-semibold text-brand-700 hover:underline">
              {t(prochainRdv ? 's9_rdv_voir' : 's9_rdv_ajouter')}<ArrowRight size={15} className="rtl:-scale-x-100" />
            </Link>
          </Carte>
        </div>
      </Rubrique>

      <Rubrique titre={t('v15_rub_sante')} sous={t('v15_rub_sante_sous')}>
        <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-12">
          <Carte Icone={HeartPulse} titre={t('v15_semaine_titre')} lien="/suivi" texteLien={t('v15_voir_suivi')} className="md:col-span-2 lg:col-span-7" retard={100}><SemaineSuivi /></Carte>
          <div className="grid gap-4 md:col-span-2 md:grid-cols-2 lg:col-span-5 lg:grid-cols-1">
            <Carte Icone={Smile} titre={t('s9_h_question')} retard={160}><Humeur /></Carte>
            <Carte Icone={Wind} titre={t('s9_r_titre')} retard={220}><Respiration /></Carte>
          </div>
        </div>
      </Rubrique>

      <Rubrique titre={t('v15_rub_parcours')} sous={t('v15_rub_parcours_sous')}>
        <div className="grid gap-4 md:grid-cols-2 lg:grid-cols-12">
          <Carte Icone={Compass} titre={t('m_parcours')} lien="/parcours" texteLien={t('voir_tout')} className="md:col-span-2 lg:col-span-7" retard={100}>
            <ParcoursAnime evenements={evenements.data ?? []} />
          </Carte>
          <Carte Icone={IconeCarte} titre={t('v15_pourvous')} lien="/recommandations" texteLien={t('v15_voir_tout')} className="lg:col-span-5" retard={160}><PourVous /></Carte>
        </div>
      </Rubrique>

      <p className="pt-1 text-center text-xs text-slate-500">{t('s9_pied')}</p>
    </div>
  )
}
