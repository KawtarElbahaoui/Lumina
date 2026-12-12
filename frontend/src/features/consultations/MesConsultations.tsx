import { useQuery } from '@tanstack/react-query'
import { CalendarCheck, CalendarDays, CalendarPlus, Check, Clock, FileText, LayoutList, ListChecks, MapPin, Plus, Stethoscope } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router-dom'
import { messageErreur } from '../../api/client'
import type { Rdv } from '../../api/types'
import Actions from '../../components/Actions'
import ConfirmerSuppression from '../../components/ConfirmerSuppression'
import DateBloc from '../../components/DateBloc'
import Segments from '../../components/Segments'
import { Chargement, Erreur, Vide } from '../../components/Etats'
import type { Champ, Valeurs } from '../../components/Formulaire'
import FormModal from '../../components/FormModal'
import PageHeader from '../../components/PageHeader'
import { Badge } from '../../components/Pastille'
import { bouton, boutonLeger, carte } from '../../components/ui'
import { listerConsultations } from '../../api/phase6'
import { useCrud } from '../../hooks/useCrud'
import { formatHeure, formatLong } from '../../lib/format'
import { telechargerIcs } from '../../lib/ics'
import CalendrierRdv from './CalendrierRdv'

type Onglet = 'a_venir' | 'historique'
const JOUR = 86_400_000
const debutDeJour = (d: Date) => new Date(d.getFullYear(), d.getMonth(), d.getDate()).getTime()

export default function MesConsultations() {
  const { t } = useTranslation()
  const crud = useCrud<Rdv>('/rendez-vous')
  const prep = useQuery({ queryKey: ['consultations-prep'], queryFn: listerConsultations })
  const questions = new Map((prep.data ?? []).map((c) => [c.rendezVous.id, c.nbQuestions]))
  const [onglet, setOnglet] = useState<Onglet>('a_venir')
  const [vue, setVue] = useState<'liste' | 'calendrier'>('liste')
  const [recherche, setRecherche] = useState('')
  const [creation, setCreation] = useState(false)
  const [edition, setEdition] = useState<Rdv | null>(null)
  const [suppression, setSuppression] = useState<Rdv | null>(null)

  const maintenant = Date.now()
  const liste = crud.liste ?? []
  const venir = liste.filter((r) => r.statut === 'prevu' && new Date(r.dateHeure).getTime() >= maintenant)
  const histo = liste.filter((r) => !venir.includes(r)).reverse()
  const q = recherche.trim().toLowerCase()
  const affiches = (onglet === 'a_venir' ? venir : histo).filter((r) =>
    q === '' || [r.titre, r.lieu, r.professionnel, r.specialite].some((x) => x?.toLowerCase().includes(q)))
  const effectue = (r: Rdv) => crud.enregistrer(r.id, { ...r, statut: 'effectue' } as unknown as Valeurs)
  const prochain = venir[0]

  const jours = prochain ? Math.round((debutDeJour(new Date(prochain.dateHeure)) - debutDeJour(new Date())) / JOUR) : 0
  const compte = jours === 0 ? t('aujourdhui') : jours === 1 ? t('demain') : t('dans_jours', { n: jours })

  const champs: Champ[] = [
    { nom: 'titre', libelle: 'titre', requis: true, longueur: 200 },
    { nom: 'dateHeure', libelle: 'dateHeure', type: 'datetime-local', requis: true },
    { nom: 'lieu', libelle: 'lieu', longueur: 255 },
    { nom: 'professionnel', libelle: 'professionnel', longueur: 150 },
    { nom: 'specialite', libelle: 'specialite', longueur: 100 },
    { nom: 'statut', libelle: 'statut', type: 'select', options: ['prevu', 'effectue', 'annule'].map((v) => ({ valeur: v, texte: t(v) })) },
    { nom: 'notes', libelle: 'notes', type: 'textarea' },
  ]
  const fermer = () => { setCreation(false); setEdition(null) }
  const boutonAjout = <button type="button" className={bouton} onClick={() => setCreation(true)}><Plus size={18} />{t('ajouter_rdv')}</button>
  const ton = (s: string) => (s === 'prevu' ? 'brand' : s === 'effectue' ? 'teal' : 'slate')

  return (
    <>
      <PageHeader titre={t('m_consultations')} sousTitre={t('sous_consult')}><Link to="/documents/resume" className={boutonLeger}><FileText size={18} />{t('resume_pdf')}</Link>
        {boutonAjout}
      </PageHeader>
      {crud.erreur && <Erreur message={messageErreur(crud.erreur)} />}
      {crud.chargement && <Chargement />}
      {!crud.chargement && !crud.erreur && liste.length === 0 && (
        <Vide Icone={CalendarPlus} titre={t('vide_rdv')} texte={t('vide_rdv_txt')} action={boutonAjout} />
      )}

      {liste.length > 0 && (
        <div className="space-y-4">
          {prochain && (
            <section className="bandeau flex flex-wrap items-center gap-6 overflow-hidden rounded-[2rem] p-7 sm:p-9">
              <div className="relative z-10 flex size-24 shrink-0 flex-col items-center justify-center rounded-3xl bg-white text-ink shadow-eleve">
                <span className="chiffre text-4xl font-bold leading-none">{new Date(prochain.dateHeure).getDate()}</span>
                <span className="mt-1 text-xs font-bold uppercase text-brand-600">{new Date(prochain.dateHeure).toLocaleDateString(undefined, { month: 'short' })}</span>
              </div>
              <div className="relative z-10 min-w-0 flex-1">
                <p className="text-sm font-semibold text-abricot">{t('prochain_rdv')}</p>
                <h2 className="mt-1 text-3xl font-bold leading-tight text-white sm:text-4xl">{prochain.titre}</h2>
                <p className="mt-2 text-white/75">{formatLong(prochain.dateHeure)} · {formatHeure(prochain.dateHeure)}</p>
              </div>
              <span className="relative z-10 rounded-2xl bg-white/12 px-5 py-3 text-lg font-bold text-white ring-1 ring-white/20 backdrop-blur">{compte}</span>
            </section>
          )}

          <div className="flex flex-wrap items-center gap-3">
            <Segments etiquette={t('q11_vue')} valeur={vue} onChange={setVue}
              options={[{ valeur: 'liste', libelle: t('q11_vue_liste'), Icone: LayoutList }, { valeur: 'calendrier', libelle: t('q11_vue_calendrier'), Icone: CalendarDays }]} />
            {vue === 'liste' && <>
              <Segments valeur={onglet} onChange={setOnglet}
                options={[{ valeur: 'a_venir', libelle: t('a_venir'), compteur: venir.length }, { valeur: 'historique', libelle: t('historique'), compteur: histo.length }]} />
              <input type="search" value={recherche} onChange={(e) => setRecherche(e.target.value)} placeholder={t('q11_rechercher')} aria-label={t('q11_rechercher')}
                className="min-w-48 flex-1 rounded-2xl border border-white bg-white px-4 py-3 text-sm shadow-doux outline-none transition focus:border-brand-400 focus:ring-4 focus:ring-brand-100" />
            </>}
          </div>

          {vue === 'calendrier' && <CalendrierRdv rdvs={liste.filter((r) => r.statut !== 'annule')} onOuvrir={(r) => setEdition(r)} />}
          {vue === 'liste' && affiches.length === 0 && <p className="py-10 text-center text-sm text-slate-500">{t('vide')}</p>}
          {vue === 'liste' && <ul className="grid grid-cols-[repeat(auto-fill,minmax(min(100%,22rem),1fr))] gap-4">
            {affiches.map((r) => (
              <li key={r.id} className={`${carte} carte-vivante anim-entree flex gap-4 border-s-4 ${r.statut === 'prevu' ? '!border-s-brand-400' : r.statut === 'effectue' ? '!border-s-teal-400' : '!border-s-slate-300'} ${r.statut === 'annule' ? 'opacity-70' : ''}`}>
                <DateBloc date={r.dateHeure} accent={r === prochain} />
                <div className="min-w-0 flex-1">
                  <div className="flex items-start justify-between gap-2">
                    <h3 className="text-lg font-bold text-slate-900">{r.titre}</h3>
                    <Actions onModifier={() => setEdition(r)} onSupprimer={() => setSuppression(r)} />
                  </div>
                  <div className="mt-1 flex flex-wrap items-center gap-2"><Badge ton={ton(r.statut)}>{t(r.statut)}</Badge></div>
                  <ul className="mt-3 space-y-1.5 text-sm text-slate-600">
                    <li className="flex items-center gap-2"><Clock size={15} className="text-slate-400" />{formatLong(r.dateHeure)} · {formatHeure(r.dateHeure)}</li>
                    {(r.professionnel || r.specialite) && (
                      <li className="flex items-center gap-2"><Stethoscope size={15} className="text-slate-400" />{[r.professionnel, r.specialite].filter(Boolean).join(' · ')}</li>
                    )}
                    {r.lieu && <li className="flex items-center gap-2"><MapPin size={15} className="text-slate-400" />{r.lieu}</li>}
                  </ul>
                  {r.notes && <p className="mt-3 rounded-xl bg-slate-50 px-3 py-2 text-sm text-slate-600">{r.notes}</p>}
                  <div className="mt-3 flex flex-wrap items-center gap-2">
                    <Link to={`/consultations/${r.id}`} className={boutonLeger}><ListChecks size={16} />{t('preparer')}</Link>
                    {r.statut === 'prevu' && <button type="button" className={boutonLeger} onClick={() => telechargerIcs(r, t('q11_ics_rappel'))}><CalendarCheck size={16} />{t('q11_agenda')}</button>}
                    {r.statut === 'prevu' && new Date(r.dateHeure).getTime() < maintenant && <button type="button" className={boutonLeger} onClick={() => effectue(r)}><Check size={16} />{t('q11_effectue')}</button>}
                    {(questions.get(r.id) ?? 0) > 0 && <Badge ton="brand">{t('n_questions', { n: questions.get(r.id) })}</Badge>}
                  </div>
                </div>
              </li>
            ))}
          </ul>}
        </div>
      )}

      <FormModal ouvert={creation || edition != null} titre={t(edition ? 'modifier_rdv' : 'ajouter_rdv')}
        champs={champs} initial={(edition as unknown as Valeurs) ?? undefined} onClose={fermer}
        envoyer={(v) => crud.enregistrer(edition?.id, v)} />
      <ConfirmerSuppression ouvert={suppression != null} onClose={() => setSuppression(null)}
        onConfirmer={() => crud.supprimer(suppression!.id)} />
    </>
  )
}
