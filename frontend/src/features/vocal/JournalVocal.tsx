import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Mic, ShieldCheck, Square } from 'lucide-react'
import { useEffect, useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link } from 'react-router-dom'
import { messageErreur } from '../../api/client'
import { annulerNote, changerConsentement, envoyerAudio, lireConsentements, listerNotes, validerNote, type Note } from '../../api/phase6'
import { Chargement, Erreur } from '../../components/Etats'
import PageHeader from '../../components/PageHeader'
import { Badge } from '../../components/Pastille'
import { bouton, boutonLeger, carte, champ, etiquette } from '../../components/ui'
import { useAuth } from '../../hooks/useAuth'
import { useEnregistreurAudio } from '../../hooks/useEnregistreurAudio'
import { formatHeure, formatJourMois } from '../../lib/format'
import { TYPES_SYMPTOME } from '../../lib/symptomes'

const minutes = (s: number) => `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`

export default function JournalVocal() {
  const { t } = useTranslation()
  const cache = useQueryClient()
  const { patiente } = useAuth()
  const rec = useEnregistreurAudio()
  const [langue, setLangue] = useState(patiente?.langue ?? 'fr')
  const [note, setNote] = useState<Note | null>(null)
  const [texte, setTexte] = useState('')
  const [avecSuivi, setAvecSuivi] = useState(false)
  const [typeSuivi, setTypeSuivi] = useState('fatigue')
  const [intensite, setIntensite] = useState(5)
  const [info, setInfo] = useState('')
  const [erreur, setErreur] = useState('')

  const consentements = useQuery({ queryKey: ['consentements'], queryFn: lireConsentements })
  const attente = useQuery({ queryKey: ['notes', 'en_attente'], queryFn: () => listerNotes('en_attente') })
  const validees = useQuery({ queryKey: ['notes', 'validee'], queryFn: () => listerNotes('validee') })
  const urlAudio = useMemo(() => (rec.audio ? URL.createObjectURL(rec.audio) : null), [rec.audio])
  useEffect(() => () => { if (urlAudio) URL.revokeObjectURL(urlAudio) }, [urlAudio])

  const rafraichir = () => {
    cache.invalidateQueries({ queryKey: ['notes'] })
    cache.invalidateQueries({ queryKey: ['/symptomes'] })
    cache.invalidateQueries({ queryKey: ['dashboard'] })
  }
  const echec = (e: unknown) => { setInfo(''); setErreur(messageErreur(e)) }
  const ouvrir = (n: Note) => { setNote(n); setTexte(n.transcriptionBrute ?? ''); setInfo(n.avertissement ?? ''); setErreur('') }

  const accord = useMutation({ mutationFn: () => changerConsentement('transcription_vocale', true),
    onSuccess: () => cache.invalidateQueries({ queryKey: ['consentements'] }), onError: echec })
  const envoi = useMutation({ mutationFn: () => envoyerAudio(rec.audio!, langue, rec.secondes),
    onSuccess: (n) => { ouvrir(n); rec.recommencer(); rafraichir() }, onError: echec })
  const validation = useMutation({
    mutationFn: () => validerNote(note!.id, texte, langue, avecSuivi ? { typeSymptome: typeSuivi, intensite } : undefined),
    onSuccess: () => { setNote(null); setTexte(''); setInfo(t('note_validee')); rafraichir() }, onError: echec })
  const annulation = useMutation({ mutationFn: (id: number) => annulerNote(id),
    onSuccess: () => { setNote(null); setTexte(''); setInfo(t('note_annulee')); rafraichir() }, onError: echec })

  const entete = <PageHeader titre={t('vocal_titre')} sousTitre={t('vocal_sous')}>
    <Link to="/suivi" className={boutonLeger}>{t('m_suivi')}</Link>
  </PageHeader>

  if (consentements.isPending) return <>{entete}<Chargement /></>
  if (consentements.isError) return <>{entete}<Erreur message={messageErreur(consentements.error)} /></>
  const autorise = consentements.data.transcription_vocale === true

  return (
    <>
      {entete}
      <div className="w-full space-y-4">
        {erreur && <Erreur message={erreur} />}
        {info && <p role="status" className="rounded-2xl border border-brand-200 bg-brand-50 px-5 py-4 text-sm text-brand-800">{info}</p>}

        {!autorise ? (
          <section className={`${carte} space-y-3`}>
            <h2 className="flex items-center gap-2 font-semibold text-slate-900"><ShieldCheck size={20} className="text-brand-600" />{t('consent_titre')}</h2>
            <p className="text-sm text-slate-600">{t('consent_txt')}</p>
            <button type="button" className={bouton} disabled={accord.isPending} onClick={() => accord.mutate()}>{t('consent_ok')}</button>
          </section>
        ) : !note ? (
          <section className={`${carte} space-y-4`}>
            <label className="block"><span className={etiquette}>{t('langue_note')}</span>
              <select className={champ} value={langue} onChange={(e) => setLangue(e.target.value)} disabled={rec.etat === 'enregistrement'}>
                <option value="fr">Français</option><option value="ar">العربية</option><option value="ary">الدارجة (Darija)</option>
              </select>
            </label>
            {rec.erreur && <Erreur message={t(rec.erreur === 'refuse' ? 'micro_refuse' : 'micro_indisponible')} />}
            {rec.etat !== 'enregistrement' ? (
              <button type="button" onClick={rec.demarrer}
                className="flex w-full items-center justify-center gap-2 rounded-2xl bg-brand-600 px-4 py-5 text-lg font-semibold text-white shadow-sm transition hover:bg-brand-700">
                <Mic size={22} />{t(rec.etat === 'termine' ? 'recommencer' : 'enregistrer_audio')}
              </button>
            ) : (
              <button type="button" onClick={rec.arreter}
                className="flex w-full items-center justify-center gap-2 rounded-2xl bg-ink px-4 py-5 text-lg font-semibold text-white">
                <Square size={20} />{t('arreter')} ({minutes(rec.secondes)} / {minutes(rec.dureeMax)})
              </button>
            )}
            {rec.audio && urlAudio && (
              <div className="space-y-3">
                <audio controls src={urlAudio} className="w-full" />
                <button type="button" className={`${bouton} w-full`} disabled={envoi.isPending} onClick={() => { setErreur(''); setInfo(''); envoi.mutate() }}>
                  {t(envoi.isPending ? 'transcription_cours' : 'transcrire')}
                </button>
              </div>
            )}
          </section>
        ) : (
          <section className={`${carte} space-y-4`}>
            <h2 className="font-semibold text-slate-900">{t('relire_titre')}</h2>
            <p className="text-sm text-slate-500">{t('relire_aide')}</p>
            <textarea className={champ} rows={6} maxLength={5000} dir="auto" value={texte} onChange={(e) => setTexte(e.target.value)} />
            <label className="flex items-center gap-2 text-sm text-slate-700">
              <input type="checkbox" checked={avecSuivi} onChange={(e) => setAvecSuivi(e.target.checked)} />{t('ajouter_suivi')}
            </label>
            {avecSuivi && (
              <div className="grid gap-4 sm:grid-cols-2">
                <label><span className={etiquette}>{t('type')}</span>
                  <select className={champ} value={typeSuivi} onChange={(e) => setTypeSuivi(e.target.value)}>
                    {TYPES_SYMPTOME.filter((v) => v !== 'autre').map((v) => <option key={v} value={v}>{t(v)}</option>)}
                  </select>
                </label>
                <label><span className={etiquette}>{t('intensite')}</span>
                  <input type="number" min={0} max={10} className={champ} value={intensite}
                    onChange={(e) => setIntensite(Math.min(10, Math.max(0, Number(e.target.value))))} />
                </label>
              </div>
            )}
            <div className="flex flex-wrap justify-end gap-2">
              <button type="button" className={boutonLeger} disabled={annulation.isPending} onClick={() => annulation.mutate(note.id)}>{t('annuler_note')}</button>
              <button type="button" className={bouton} disabled={validation.isPending || texte.trim() === ''}
                onClick={() => { setErreur(''); validation.mutate() }}>{t('valider_enregistrer')}</button>
            </div>
          </section>
        )}

        {!note && (attente.data?.length ?? 0) > 0 && (
          <section className={carte}>
            <h2 className="mb-3 font-semibold text-slate-900">{t('notes_attente')}</h2>
            <ul className="divide-y divide-slate-100">
              {attente.data!.map((n) => (
                <li key={n.id} className="flex items-center justify-between gap-3 py-2.5 text-sm">
                  <span className="text-slate-600">{formatJourMois(n.createdAt)} · {formatHeure(n.createdAt)}</span>
                  <button type="button" className={boutonLeger} onClick={() => ouvrir(n)}>{t('reprendre')}</button>
                </li>
              ))}
            </ul>
          </section>
        )}

        {(validees.data?.length ?? 0) > 0 && (
          <section className={carte}>
            <h2 className="mb-3 font-semibold text-slate-900">{t('dernieres_notes')}</h2>
            <ul className="divide-y divide-slate-100">
              {validees.data!.map((n) => (
                <li key={n.id} className="py-3">
                  <p className="flex items-center gap-2 text-xs text-slate-500">{formatJourMois(n.createdAt)} · {formatHeure(n.createdAt)}
                    {n.symptomeId && <Badge ton="brand">{t('m_suivi')}</Badge>}</p>
                  <p dir="auto" className="mt-1 text-sm text-slate-700">{n.transcriptionCorrigee}</p>
                </li>
              ))}
            </ul>
          </section>
        )}
        <p className="text-center text-xs text-slate-400">{t('avertissement')}</p>
      </div>
    </>
  )
}
