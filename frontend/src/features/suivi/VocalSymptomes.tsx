import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { CheckCircle2, Mic, Plus, ShieldCheck, Square, Trash2 } from 'lucide-react'
import { useEffect, useMemo, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { messageErreur } from '../../api/client'
import { annulerNote, changerConsentement, envoyerAudio, lireConsentements, type Note } from '../../api/phase6'
import { extraireSymptomes, validerNoteAvecSymptomes, type Proposition } from '../../api/suivi'
import { Chargement, Erreur } from '../../components/Etats'
import Modal from '../../components/Modal'
import { bouton, boutonIcone, boutonLeger, champ, etiquette } from '../../components/ui'
import { useAuth } from '../../hooks/useAuth'
import { useEnregistreurAudio } from '../../hooks/useEnregistreurAudio'
import { TYPES_SYMPTOME } from '../../lib/symptomes'
import { useRafraichirSuivi, useZones, versLocal } from './FormulaireSymptome'

type Ligne = { cle: number; type: string; intensite: string; duree: string; enCours: boolean; zone: string; quand: string; extrait?: string }
const TYPES_VOIX = TYPES_SYMPTOME.filter((v) => v !== 'autre')
const minutes = (s: number) => `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`
let compteur = 0

const depuis = (p: Proposition): Ligne => ({
  cle: ++compteur, type: p.typeSymptome, intensite: p.intensite == null ? '' : String(p.intensite),
  duree: p.dureeMinutes == null ? '' : String(p.dureeMinutes), enCours: p.enCours,
  zone: p.zoneCorporelleId == null ? '' : String(p.zoneCorporelleId),
  quand: p.dateObservation ?? versLocal(new Date().toISOString()), extrait: p.extrait,
})

/**
 * Option B : saisie vocale. Enregistrer -> transcrire -> relire et corriger -> reperer les symptomes -> verifier -> VALIDER.
 * Rien n'est enregistre dans le suivi avant le clic final sur "Valider et enregistrer".
 */
export default function VocalSymptomes({ ouvert, onClose }: { ouvert: boolean; onClose: () => void }) {
  const { t, i18n } = useTranslation()
  const { patiente } = useAuth()
  const cache = useQueryClient()
  const rafraichir = useRafraichirSuivi()
  const zones = useZones()
  const rec = useEnregistreurAudio()
  const [langue, setLangue] = useState(patiente?.langue ?? 'fr')
  const [note, setNote] = useState<Note | null>(null)
  const [texte, setTexte] = useState('')
  const [lignes, setLignes] = useState<Ligne[] | null>(null)
  const [fini, setFini] = useState(false)
  const [erreur, setErreur] = useState('')

  const consentements = useQuery({ queryKey: ['consentements'], queryFn: lireConsentements })
  const urlAudio = useMemo(() => (rec.audio ? URL.createObjectURL(rec.audio) : null), [rec.audio])
  useEffect(() => () => { if (urlAudio) URL.revokeObjectURL(urlAudio) }, [urlAudio])
  const echec = (e: unknown) => setErreur(messageErreur(e))

  const accord = useMutation({ mutationFn: () => changerConsentement('transcription_vocale', true),
    onSuccess: () => cache.invalidateQueries({ queryKey: ['consentements'] }), onError: echec })
  const envoi = useMutation({ mutationFn: () => envoyerAudio(rec.audio!, langue, rec.secondes),
    onSuccess: (n) => { setNote(n); setTexte(n.transcriptionBrute ?? ''); setLignes(null); rec.recommencer(); if (n.avertissement) setErreur(n.avertissement) }, onError: echec })
  const analyse = useMutation({ mutationFn: () => extraireSymptomes(texte),
    onSuccess: (l) => setLignes(l.map(depuis)), onError: echec })
  const validation = useMutation({
    mutationFn: () => validerNoteAvecSymptomes(note!.id, texte, langue, (lignes ?? []).map((l) => ({
      typeSymptome: l.type, intensite: l.intensite === '' ? null : Number(l.intensite), dureeMinutes: l.duree === '' ? null : Number(l.duree),
      enCours: l.enCours, zoneCorporelleId: l.zone === '' ? null : Number(l.zone), dateObservation: new Date(l.quand).toISOString(),
    }))),
    onSuccess: async () => { await rafraichir(); setFini(true) }, onError: echec })
  const annulation = useMutation({ mutationFn: () => annulerNote(note!.id),
    onSuccess: async () => { await rafraichir(); onClose() }, onError: echec })

  const maj = (cle: number, c: Partial<Ligne>) => setLignes((l) => (l ?? []).map((x) => (x.cle === cle ? { ...x, ...c } : x)))
  const ajouterLigne = () => setLignes((l) => [...(l ?? []), depuis({ typeSymptome: 'fatigue', intensite: null, dureeMinutes: null, enCours: false, zoneCorporelleId: null, dateObservation: null, extrait: '' })])
  const lignesOk = (lignes ?? []).length > 0 && (lignes ?? []).every((l) =>
    (l.intensite === '' || (Number(l.intensite) >= 0 && Number(l.intensite) <= 10)) && (l.duree === '' || Number(l.duree) >= 0) && new Date(l.quand).getTime() <= Date.now() + 5 * 60_000)

  return (
    <Modal ouvert={ouvert} titre={t('s9_v_titre')} onClose={onClose}>
      <div className="space-y-5">
        {erreur && <Erreur message={erreur} />}
        {consentements.isPending && <Chargement />}
        {consentements.isError && <Erreur message={messageErreur(consentements.error)} />}

        {fini ? (
          <div className="space-y-4 text-center">
            <CheckCircle2 className="mx-auto text-teal-600" size={44} />
            <p className="font-semibold text-slate-900">{t('s9_v_ok')}</p>
            <button type="button" className={bouton} onClick={onClose}>{t('fermer')}</button>
          </div>
        ) : consentements.data && consentements.data.transcription_vocale !== true ? (
          <section className="space-y-3">
            <h3 className="flex items-center gap-2 font-semibold text-slate-900"><ShieldCheck size={20} className="text-brand-600" />{t('consent_titre')}</h3>
            <p className="text-sm text-slate-600">{t('consent_txt')}</p>
            <button type="button" className={bouton} disabled={accord.isPending} onClick={() => accord.mutate()}>{t('consent_ok')}</button>
          </section>
        ) : consentements.data && !note ? (
          <section className="space-y-4">
            <label className="block"><span className={etiquette}>{t('langue_note')}</span>
              <select className={champ} value={langue} onChange={(e) => setLangue(e.target.value)} disabled={rec.etat === 'enregistrement'}>
                <option value="fr">Français</option><option value="ar">العربية</option><option value="ary">الدارجة (Darija)</option>
              </select>
            </label>
            {rec.erreur && <Erreur message={t(rec.erreur === 'refuse' ? 'micro_refuse' : 'micro_indisponible')} />}
            {rec.etat !== 'enregistrement' ? (
              <button type="button" onClick={rec.demarrer}
                className="flex w-full items-center justify-center gap-2 rounded-2xl bg-brand-600 px-4 py-4 text-base font-semibold text-white shadow-sm transition hover:bg-brand-700">
                <Mic size={20} />{t(rec.etat === 'termine' ? 's9_v_reprendre' : 's9_v_demarrer')}
              </button>
            ) : (
              <button type="button" onClick={rec.arreter} className="flex w-full items-center justify-center gap-2 rounded-2xl bg-ink px-4 py-4 text-base font-semibold text-white">
                <span className="size-2.5 animate-pulse rounded-full bg-rose-400" /><Square size={18} />{t('s9_v_arreter')} ({minutes(rec.secondes)} / {minutes(rec.dureeMax)})
              </button>
            )}
            {rec.audio && urlAudio && (
              <div className="space-y-3">
                <audio controls src={urlAudio} className="w-full" />
                <button type="button" className={`${bouton} w-full`} disabled={envoi.isPending} onClick={() => { setErreur(''); envoi.mutate() }}>
                  {t(envoi.isPending ? 'transcription_cours' : 'transcrire')}
                </button>
              </div>
            )}
          </section>
        ) : note ? (
          <>
            <section className="space-y-2">
              <h3 className="font-semibold text-slate-900">{t('s9_v_texte')}</h3>
              <p className="text-sm text-slate-500">{t('relire_aide')}</p>
              <textarea className={champ} rows={5} maxLength={5000} dir="auto" value={texte} onChange={(e) => { setTexte(e.target.value); setLignes(null) }} />
              <button type="button" className={boutonLeger} disabled={texte.trim() === '' || analyse.isPending} onClick={() => { setErreur(''); analyse.mutate() }}>
                {t(analyse.isPending ? 's9_v_analyse_cours' : 's9_v_extraire')}
              </button>
            </section>

            {lignes && (
              <section className="space-y-3">
                <h3 className="font-semibold text-slate-900">{t('s9_v_trouves')}</h3>
                {lignes.length === 0 && <p className="rounded-xl bg-brand-50 px-4 py-3 text-sm text-brand-800">{t('s9_v_aucun')}</p>}
                {lignes.map((l) => (
                  <div key={l.cle} className="space-y-3 rounded-2xl border border-brand-100 bg-brand-50/40 p-4">
                    {l.extrait && <p dir="auto" className="text-xs italic text-slate-500">« {l.extrait} »</p>}
                    <div className="grid gap-3 sm:grid-cols-2">
                      <label><span className={etiquette}>{t('type')}</span>
                        <select className={champ} value={l.type} onChange={(e) => maj(l.cle, { type: e.target.value })}>
                          {TYPES_VOIX.map((v) => <option key={v} value={v}>{t(v)}</option>)}
                        </select></label>
                      <label><span className={etiquette}>{t('s9_f_intensite')}</span>
                        <input type="number" min={0} max={10} className={champ} value={l.intensite} placeholder={t('s9_f_facultatif')}
                          onChange={(e) => maj(l.cle, { intensite: e.target.value })} /></label>
                      <label><span className={etiquette}>{t('s9_f_duree')}</span>
                        <input type="number" min={0} className={champ} value={l.duree} placeholder={t('s9_f_facultatif')}
                          onChange={(e) => maj(l.cle, { duree: e.target.value })} /></label>
                      <label><span className={etiquette}>{t('zone')}</span>
                        <select className={champ} value={l.zone} onChange={(e) => maj(l.cle, { zone: e.target.value })}>
                          <option value="">{t('s9_f_zone_aucune')}</option>
                          {(zones.data ?? []).map((z) => <option key={z.id} value={z.id}>{i18n.language.startsWith('ar') ? z.libelleAr : z.libelleFr}</option>)}
                        </select></label>
                      <label className="sm:col-span-2"><span className={etiquette}>{t('s9_f_quand')}</span>
                        <input type="datetime-local" className={champ} value={l.quand} max={versLocal(new Date().toISOString())}
                          onChange={(e) => maj(l.cle, { quand: e.target.value })} /></label>
                    </div>
                    <div className="flex items-center justify-between">
                      <label className="flex items-center gap-2 text-sm text-slate-700">
                        <input type="checkbox" checked={l.enCours} onChange={(e) => maj(l.cle, { enCours: e.target.checked })} />{t('s9_f_en_cours')}
                      </label>
                      <button type="button" className={boutonIcone} aria-label={t('s9_v_retirer')} onClick={() => setLignes((x) => (x ?? []).filter((y) => y.cle !== l.cle))}>
                        <Trash2 size={18} /></button>
                    </div>
                  </div>
                ))}
                <button type="button" className={boutonLeger} onClick={ajouterLigne}><Plus size={16} />{t('s9_v_ajouter_ligne')}</button>
              </section>
            )}

            <p className="rounded-xl bg-slate-50 px-4 py-3 text-xs text-slate-500">{t('s9_v_rien')}</p>
            <div className="flex flex-wrap justify-end gap-2">
              <button type="button" className={boutonLeger} disabled={annulation.isPending} onClick={() => annulation.mutate()}>{t('annuler_note')}</button>
              <button type="button" className={bouton} disabled={!lignesOk || texte.trim() === '' || validation.isPending}
                onClick={() => { setErreur(''); validation.mutate() }}>{t('s9_v_valider')}</button>
            </div>
          </>
        ) : null}
      </div>
    </Modal>
  )
}
