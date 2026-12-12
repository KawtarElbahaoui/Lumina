import { useQuery } from '@tanstack/react-query'
import { ArrowRight, LayoutDashboard, ListChecks, Sparkles } from 'lucide-react'
import { useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useNavigate } from 'react-router-dom'
import { messageErreur } from '../../api/client'
import { chargerSymptomes, lireAnalyse } from '../../api/suivi'
import type { Symptome } from '../../api/types'
import Compteur from '../../components/Compteur'
import { Chargement, Erreur } from '../../components/Etats'
import { bornes, periodeInitiale, type Periode } from '../../lib/periode'
import { nombre } from '../../lib/format'
import AnalyseIntelligente from './AnalyseIntelligente'
import DetailSymptome, { LigneSymptome } from './DetailSymptome'
import { Evolution } from './Graphiques'
import MenuAjout from './MenuAjout'
import PeriodeSelecteur from './PeriodeSelecteur'
import TableauSymptomes from './TableauSymptomes'

/** Bloc du tableau : fond blanc, fine bordure, titre et filet. */
function Bloc({ id, titre, lien, texteLien, aide, className = '', children }: {
  id: string; titre: string; lien?: string; texteLien?: string; aide?: string; className?: string; children: ReactNode
}) {
  return (
    <section aria-labelledby={id} className={`min-w-0 rounded-2xl border border-slate-200 bg-white p-5 shadow-doux sm:p-6 ${className}`}>
      <header className="mb-4 flex items-start justify-between gap-3 border-b border-slate-100 pb-4">
        <div>
          <h2 id={id} className="font-display text-base font-semibold text-slate-900">{titre}</h2>
          {aide && <p className="mt-0.5 text-xs text-slate-500">{aide}</p>}
        </div>
        {lien && <Link to={lien} className="inline-flex shrink-0 items-center gap-1 text-sm font-semibold text-brand-700 hover:underline">{texteLien}<ArrowRight size={14} className="rtl:-scale-x-100" /></Link>}
      </header>
      {children}
    </section>
  )
}

export default function MonSuivi() {
  const { t } = useTranslation()
  const navigate = useNavigate()
  const [periode, setPeriode] = useState<Periode>(periodeInitiale)
  const [ouvert, setOuvert] = useState<Symptome | null>(null)
  const [onglet, setOnglet] = useState<'apercu' | 'analyse' | 'details'>('apercu')
  const { du, au } = bornes(periode)

  // Tout se recalcule quand la periode ou les donnees changent (les cles de requete contiennent les dates)
  const analyse = useQuery({ queryKey: ['suivi-analyse', du, au], queryFn: () => lireAnalyse(du, au) })
  const symptomes = useQuery({ queryKey: ['symptomes', du, au], queryFn: () => chargerSymptomes(du, au) })
  const ouvertFrais = ouvert ? (symptomes.data?.find((s) => s.id === ouvert.id) ?? null) : null

  const a = analyse.data
  const s = a?.stats
  const chiffres = s && [
    { libelle: t('s9_st_total'), valeur: <Compteur valeur={s.total} />, sous: s.enCours > 0 ? t('v16_en_cours_n', { n: s.enCours }) : undefined },
    { libelle: t('s9_st_types'), valeur: <Compteur valeur={s.typesDistincts} /> },
    { libelle: t('v16_intensite'), valeur: s.intensiteMoyenne != null ? <><Compteur valeur={s.intensiteMoyenne} formater={nombre} /><span className="text-xl font-medium text-white/60">/10</span></> : '—' },
    { libelle: t('s9_st_rec'), valeur: <Compteur valeur={s.recurrents} />, sous: t('s9_st_rec_aide') },
  ]

  return (
    <div className="space-y-4">
      {/* Accueil de la page : titre, actions, quatre chiffres de la periode */}
      <section className="bandeau rounded-3xl p-6 sm:p-9">
        <div aria-hidden="true" className="pointer-events-none absolute inset-0 -z-10 overflow-hidden rounded-3xl">
          <svg viewBox="0 0 400 120" preserveAspectRatio="none" className="absolute end-0 top-4 h-28 w-2/3 text-white/[0.22]" fill="none" stroke="currentColor" strokeWidth="3.5" strokeLinecap="round" strokeLinejoin="round">
            <path d="M0 80 H110 L125 80 L140 30 L158 108 L174 60 L184 80 H400" />
          </svg>
        </div>
        <div className="flex flex-wrap items-start justify-between gap-5">
          <div className="max-w-2xl">
            <h1 className="text-4xl font-semibold text-white sm:text-5xl">{t('m_suivi')}</h1>
            <p className="mt-3 text-base leading-relaxed text-white/80">{t('s9_sous')}</p>
          </div>
          <div className="flex flex-wrap items-center gap-3">
            <PeriodeSelecteur valeur={periode} onChange={setPeriode} />
            <MenuAjout />
          </div>
        </div>
        {chiffres && (
          <dl className="mt-8 grid grid-cols-2 gap-px overflow-hidden rounded-2xl bg-white/20 lg:grid-cols-4">
            {chiffres.map((c) => (
              <div key={c.libelle} className="bg-brand-900/60 px-5 py-4">
                <dt className="text-sm text-white/80">{c.libelle}</dt>
                <dd className="chiffre mt-1 text-4xl font-semibold text-white">{c.valeur}</dd>
                {c.sous && <p className="mt-0.5 text-xs text-white/70">{c.sous}</p>}
              </div>
            ))}
          </dl>
        )}
      </section>

      {(analyse.isPending || symptomes.isPending) && <Chargement />}
      {(analyse.isError || symptomes.isError) && <Erreur message={messageErreur(analyse.error ?? symptomes.error)} />}

      {a && symptomes.data && (
        <>
          <div role="tablist" aria-label={t('m_suivi')} className="flex gap-1 overflow-x-auto rounded-2xl border border-slate-200 bg-white p-1.5 shadow-doux">
            {([['apercu', LayoutDashboard, 'v18_t_apercu'], ['analyse', Sparkles, 'v18_t_analyse'], ['details', ListChecks, 'v18_t_details']] as const).map(([id, Icone, cle]) => (
              <button key={id} type="button" role="tab" aria-selected={onglet === id} onClick={() => setOnglet(id)}
                className={`inline-flex min-w-0 flex-1 items-center justify-center gap-2 whitespace-nowrap rounded-xl px-4 py-2.5 text-sm font-semibold transition ${onglet === id ? 'bg-brand-600 text-white shadow-sm' : 'text-slate-700 hover:bg-brand-50'}`}>
                <Icone size={16} aria-hidden="true" />{t(cle)}
              </button>
            ))}
          </div>

          {onglet === 'apercu' && (
            <div className="grid gap-4 lg:grid-cols-12">
              <Bloc id="t-evol" titre={t('s9_evol')} aide={t('s9_legende_aide')} className="lg:col-span-8">
                <Evolution symptomes={symptomes.data} du={a.du} au={a.au} />
              </Bloc>
              <Bloc id="t-der" titre={t('s9_dernieres')} lien="/suivi/historique" texteLien={t('voir_tout')} className="lg:col-span-4">
                {symptomes.data.length === 0
                  ? <p className="py-10 text-center text-sm text-slate-600">{t('v16_aucune')}</p>
                  : <ul className="divide-y divide-slate-100">{symptomes.data.slice(0, 6).map((x) => <LigneSymptome key={x.id} s={x} onOuvrir={setOuvert} />)}</ul>}
              </Bloc>
            </div>
          )}

          {onglet === 'analyse' && (
            <AnalyseIntelligente analyse={a} periode={{ du: a.du, au: a.au }}
              onCompleter={() => navigate(`/suivi/historique?incomplet=1&du=${a.du}&au=${a.au}`)} />
          )}

          {onglet === 'details' && (
            <Bloc id="t-tab" titre={t('v17_tab_titre')}>
              <TableauSymptomes symptomes={symptomes.data} />
            </Bloc>
          )}

          <p className="text-center text-xs text-slate-600">{t('avertissement')}</p>
        </>
      )}
      <DetailSymptome symptome={ouvertFrais} onClose={() => setOuvert(null)} />
    </div>
  )
}
