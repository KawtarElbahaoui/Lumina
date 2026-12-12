import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Clock, FileText, MapPin, Stethoscope, Trash2 } from 'lucide-react'
import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useParams } from 'react-router-dom'
import { messageErreur } from '../../api/client'
import { ajouterQuestion, enregistrerNotes, lireConsultation, modifierQuestion, supprimerQuestion } from '../../api/phase6'
import { Chargement, Erreur } from '../../components/Etats'
import PageHeader from '../../components/PageHeader'
import Pastille from '../../components/Pastille'
import { bouton, boutonIcone, boutonLeger, carte, champ } from '../../components/ui'
import { formatHeure, formatJourMois, formatLong } from '../../lib/format'

export default function ConsultationDetail() {
  const { t } = useTranslation()
  const rdvId = Number(useParams().rdvId)
  const cache = useQueryClient()
  const cle = ['consultation', rdvId]
  const fiche = useQuery({ queryKey: cle, queryFn: () => lireConsultation(rdvId), enabled: Number.isFinite(rdvId) })
  const [notes, setNotes] = useState('')
  const [question, setQuestion] = useState('')
  const [erreur, setErreur] = useState('')
  const [info, setInfo] = useState('')
  useEffect(() => { if (fiche.data) setNotes(fiche.data.notesPersonnelles ?? '') }, [fiche.data])

  const maj = () => {
    cache.invalidateQueries({ queryKey: cle })
    cache.invalidateQueries({ queryKey: ['consultations-prep'] })
  }
  const echec = (e: unknown) => setErreur(messageErreur(e))
  const sauver = useMutation({ mutationFn: () => enregistrerNotes(rdvId, notes), onSuccess: () => { setInfo(t('fait')); maj() }, onError: echec })
  const ajout = useMutation({ mutationFn: () => ajouterQuestion(rdvId, question), onSuccess: () => { setQuestion(''); setErreur(''); maj() }, onError: echec })
  const coche = useMutation({ mutationFn: (v: { id: number; abordee: boolean }) => modifierQuestion(rdvId, v.id, v.abordee), onSuccess: maj, onError: echec })
  const retire = useMutation({ mutationFn: (id: number) => supprimerQuestion(rdvId, id), onSuccess: maj, onError: echec })

  const retour = <Link to="/consultations" className={boutonLeger}>{t('m_consultations')}</Link>
  if (fiche.isPending) return <><PageHeader titre={t('preparer_titre')}>{retour}</PageHeader><Chargement /></>
  if (fiche.isError) return <><PageHeader titre={t('preparer_titre')}>{retour}</PageHeader><Erreur message={messageErreur(fiche.error)} /></>
  const f = fiche.data
  const rdv = f.rendezVous

  return (
    <>
      <PageHeader titre={rdv.titre} sousTitre={t('preparer_sous')}>
        {retour}
        <Link to="/documents/resume" state={{ rdvId }} className={bouton}><FileText size={18} />{t('creer_resume')}</Link>
      </PageHeader>
      <div className="w-full space-y-4">
        {erreur && <Erreur message={erreur} />}

        <section className={carte}>
          <ul className="space-y-1.5 text-sm text-slate-600">
            <li className="flex items-center gap-2"><Clock size={15} className="text-slate-400" />{formatLong(rdv.dateHeure)} · {formatHeure(rdv.dateHeure)}</li>
            {(rdv.professionnel || rdv.specialite) && (
              <li className="flex items-center gap-2"><Stethoscope size={15} className="text-slate-400" />{[rdv.professionnel, rdv.specialite].filter(Boolean).join(' · ')}</li>
            )}
            {rdv.lieu && <li className="flex items-center gap-2"><MapPin size={15} className="text-slate-400" />{rdv.lieu}</li>}
          </ul>
        </section>

        <section className={`${carte} space-y-3`}>
          <h2 className="font-semibold text-slate-900">{t('mes_questions')}</h2>
          <ul className="divide-y divide-slate-100">
            {f.questions.map((q) => (
              <li key={q.id} className="flex items-start gap-3 py-2.5">
                <input type="checkbox" className="mt-1 size-4 accent-brand-600" checked={q.abordee} aria-label={t('question_abordee')}
                  onChange={(e) => coche.mutate({ id: q.id, abordee: e.target.checked })} />
                <span dir="auto" className={`flex-1 text-sm ${q.abordee ? 'text-slate-400 line-through' : 'text-slate-800'}`}>{q.texte}</span>
                <button type="button" className={`${boutonIcone} hover:bg-rose-50 hover:text-rose-600`} aria-label={t('supprimer')} title={t('supprimer')}
                  onClick={() => retire.mutate(q.id)}><Trash2 size={16} /></button>
              </li>
            ))}
            {f.questions.length === 0 && <li className="py-3 text-sm text-slate-500">{t('aucune_question')}</li>}
          </ul>
          <div className="flex gap-2">
            <input className={`${champ} mt-0`} dir="auto" maxLength={1000} placeholder={t('question_ph')} value={question}
              onChange={(e) => setQuestion(e.target.value)} onKeyDown={(e) => { if (e.key === 'Enter' && question.trim()) ajout.mutate() }} />
            <button type="button" className={bouton} disabled={!question.trim() || ajout.isPending} onClick={() => ajout.mutate()}>{t('ajouter')}</button>
          </div>
        </section>

        <section className={`${carte} space-y-3`}>
          <h2 className="font-semibold text-slate-900">{t('mes_notes')}</h2>
          <textarea className={champ} rows={5} maxLength={10000} dir="auto" value={notes} onChange={(e) => { setNotes(e.target.value); setInfo('') }} />
          <div className="flex items-center justify-end gap-3">
            {info && <span role="status" className="text-sm text-teal-700">{info}</span>}
            <button type="button" className={bouton} disabled={sauver.isPending} onClick={() => sauver.mutate()}>{t('enregistrer')}</button>
          </div>
        </section>

        <section className={carte}>
          <h2 className="font-semibold text-slate-900">{t('symptomes_recents', { n: f.joursSymptomes })}</h2>
          {f.symptomesRecents.length === 0 ? <p className="mt-3 text-sm text-slate-500">{t('aucune_entree_recente')}</p> : (
            <ul className="mt-2 divide-y divide-slate-100">
              {f.symptomesRecents.map((s) => (
                <li key={s.id} className="py-2.5 text-sm">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="font-medium text-slate-800">{s.typeSymptome === 'autre' ? (s.typeAutre ?? t('autre')) : t(s.typeSymptome)}</span>
                    <Pastille valeur={s.intensite} />
                  </div>
                  <p className="text-xs text-slate-500">{formatJourMois(s.dateObservation)} · {formatHeure(s.dateObservation)}</p>
                  {s.commentaire && <p dir="auto" className="mt-1 text-slate-600">{s.commentaire}</p>}
                </li>
              ))}
            </ul>
          )}
        </section>
        <p className="text-center text-xs text-slate-400">{t('avertissement')}</p>
      </div>
    </>
  )
}
