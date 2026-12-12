import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { api, messageErreur } from '../../api/client'
import { enregistrerSymptome } from '../../api/suivi'
import type { Symptome, Zone } from '../../api/types'
import { Erreur } from '../../components/Etats'
import Modal from '../../components/Modal'
import { bouton, boutonLeger, champ, etiquette } from '../../components/ui'
import { TYPES_SYMPTOME } from '../../lib/symptomes'

/** "2026-12-05T10:30" (heure locale) a partir d'une date ISO. */
export const versLocal = (iso: string) => {
  const d = new Date(iso)
  d.setMinutes(d.getMinutes() - d.getTimezoneOffset())
  return d.toISOString().slice(0, 16)
}
const maintenantLocal = () => versLocal(new Date().toISOString())

export function useZones() {
  return useQuery({ queryKey: ['zones'], queryFn: async () => (await api.get<Zone[]>('/zones-corporelles')).data, staleTime: Infinity })
}

export function useRafraichirSuivi() {
  const cache = useQueryClient()
  return () => Promise.all(['symptomes', '/symptomes', 'suivi-analyse', 'dashboard', 'notes'].map((k) => cache.invalidateQueries({ queryKey: [k] })))
}

/** Option A : saisie manuelle (nouvelle declaration ou modification d'une declaration existante). */
export default function FormulaireSymptome({ ouvert, symptome, onClose }: { ouvert: boolean; symptome?: Symptome | null; onClose: () => void }) {
  const { t, i18n } = useTranslation()
  const zones = useZones()
  const rafraichir = useRafraichirSuivi()
  const [type, setType] = useState(symptome?.typeSymptome ?? 'fatigue')
  const [autre, setAutre] = useState(symptome?.typeAutre ?? '')
  const [intensite, setIntensite] = useState<number>(symptome?.intensite ?? 5)
  const [sansIntensite, setSansIntensite] = useState(symptome != null && symptome.intensite == null)
  const [quand, setQuand] = useState(symptome ? versLocal(symptome.dateObservation) : maintenantLocal())
  const [enCours, setEnCours] = useState(symptome?.enCours ?? false)
  const [duree, setDuree] = useState<string>(symptome?.dureeMinutes != null ? String(symptome.dureeMinutes) : '')
  const [zone, setZone] = useState<string>(symptome?.zoneCorporelleId != null ? String(symptome.zoneCorporelleId) : '')
  const [commentaire, setCommentaire] = useState(symptome?.commentaire ?? '')
  const [erreur, setErreur] = useState('')

  const envoi = useMutation({
    mutationFn: () => enregistrerSymptome(symptome?.id, {
      typeSymptome: type, typeAutre: type === 'autre' ? autre.trim() : null,
      intensite: sansIntensite ? null : intensite, dateObservation: new Date(quand).toISOString(),
      enCours, dureeMinutes: duree === '' ? null : Number(duree), zoneCorporelleId: zone === '' ? null : Number(zone),
      commentaire: commentaire.trim() || null,
    }),
    onSuccess: async () => { await rafraichir(); onClose() },
    onError: (e) => setErreur(messageErreur(e)),
  })

  const futur = new Date(quand).getTime() > Date.now() + 5 * 60_000
  const invalide = (type === 'autre' && autre.trim() === '') || quand === '' || futur || (duree !== '' && (Number(duree) < 0 || Number(duree) > 100000))

  return (
    <Modal ouvert={ouvert} titre={t(symptome ? 's9_f_modifier' : 's9_f_nouveau')} onClose={onClose}>
      <form className="space-y-4" onSubmit={(e) => { e.preventDefault(); setErreur(''); envoi.mutate() }}>
        {erreur && <Erreur message={erreur} />}
        <label className="block"><span className={etiquette}>{t('type')}</span>
          <select className={champ} value={type} onChange={(e) => setType(e.target.value)}>
            {TYPES_SYMPTOME.map((v) => <option key={v} value={v}>{t(v)}</option>)}
          </select>
        </label>
        {type === 'autre' && (
          <label className="block"><span className={etiquette}>{t('s9_f_precisez')}</span>
            <input className={champ} maxLength={100} value={autre} onChange={(e) => setAutre(e.target.value)} /></label>
        )}
        <div>
          <div className="flex items-center justify-between">
            <span className={etiquette}>{t('s9_f_intensite')}</span>
            <span className="rounded-full bg-brand-50 px-2.5 py-0.5 text-sm font-semibold text-brand-700">{sansIntensite ? '—' : `${intensite}/10`}</span>
          </div>
          <input type="range" min={0} max={10} step={1} value={intensite} disabled={sansIntensite} aria-label={t('s9_f_intensite')}
            onChange={(e) => setIntensite(Number(e.target.value))} className="mt-2 w-full accent-brand-600" />
          <label className="mt-1 flex items-center gap-2 text-xs text-slate-500">
            <input type="checkbox" checked={sansIntensite} onChange={(e) => setSansIntensite(e.target.checked)} />{t('s9_f_sans_intensite')}
          </label>
        </div>
        <label className="block"><span className={etiquette}>{t('s9_f_quand')}</span>
          <input type="datetime-local" className={champ} value={quand} max={maintenantLocal()} onChange={(e) => setQuand(e.target.value)} /></label>
        {futur && <p className="-mt-2 text-xs text-rose-600">{t('s9_f_futur')}</p>}
        <fieldset>
          <legend className={etiquette}>{t('s9_f_etat')}</legend>
          <div className="mt-1.5 grid grid-cols-2 gap-2">
            {[true, false].map((v) => (
              <button key={String(v)} type="button" aria-pressed={enCours === v} onClick={() => setEnCours(v)}
                className={`rounded-xl px-3 py-2.5 text-sm font-medium ring-1 ring-inset transition ${enCours === v ? 'bg-brand-600 text-white ring-brand-600' : 'bg-white text-slate-700 ring-slate-300 hover:bg-brand-50'}`}>
                {t(v ? 's9_f_en_cours' : 's9_f_termine')}
              </button>
            ))}
          </div>
        </fieldset>
        <label className="block"><span className={etiquette}>{t('s9_f_duree')}</span>
          <input type="number" min={0} max={100000} inputMode="numeric" className={champ} value={duree} placeholder={t('s9_f_facultatif')} onChange={(e) => setDuree(e.target.value)} /></label>
        <label className="block"><span className={etiquette}>{t('zone')}</span>
          <select className={champ} value={zone} onChange={(e) => setZone(e.target.value)}>
            <option value="">{t('s9_f_zone_aucune')}</option>
            {(zones.data ?? []).map((z) => <option key={z.id} value={z.id}>{i18n.language.startsWith('ar') ? z.libelleAr : z.libelleFr}</option>)}
          </select>
        </label>
        <label className="block"><span className={etiquette}>{t('commentaire')}</span>
          <textarea className={champ} rows={3} maxLength={5000} dir="auto" value={commentaire} onChange={(e) => setCommentaire(e.target.value)} /></label>
        <div className="flex justify-end gap-2 pt-1">
          <button type="button" className={boutonLeger} onClick={onClose}>{t('annuler')}</button>
          <button type="submit" className={bouton} disabled={invalide || envoi.isPending}>{t('enregistrer')}</button>
        </div>
      </form>
    </Modal>
  )
}
