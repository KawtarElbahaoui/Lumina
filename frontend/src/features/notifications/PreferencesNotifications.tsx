import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { BellRing } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { changerConsentement } from '../../api/phase6'
import { messageErreur } from '../../api/client'
import { etatPush, listerPreferences, modifierPreference, type Frequence, type Preference } from '../../api/phase8'
import { Erreur } from '../../components/Etats'
import { Badge } from '../../components/Pastille'
import { carte, champ, etiquette } from '../../components/ui'
import { activerPush, desactiverPush, pushPrisEnCharge } from '../../lib/push'

const FREQUENCES: Frequence[] = ['faible', 'normale', 'quotidienne', 'hebdomadaire']

function Interrupteur({ actif, onChange, libelle, desactive }: { actif: boolean; onChange: (v: boolean) => void; libelle: string; desactive?: boolean }) {
  return (
    <button type="button" role="switch" aria-checked={actif} aria-label={libelle} disabled={desactive} onClick={() => onChange(!actif)}
      className={`relative inline-flex h-6 w-11 shrink-0 items-center rounded-full transition disabled:opacity-50 ${actif ? 'bg-brand-600' : 'bg-slate-300'}`}>
      <span className={`inline-block size-5 rounded-full bg-white shadow transition ${actif ? 'ltr:translate-x-5 rtl:-translate-x-5' : 'ltr:translate-x-0.5 rtl:-translate-x-0.5'}`} />
    </button>
  )
}

/** Autorisation du push (explicite) + choix par categorie de notification. */
export default function PreferencesNotifications() {
  const { t } = useTranslation()
  const cache = useQueryClient()
  const [erreur, setErreur] = useState('')
  const [info, setInfo] = useState('')
  const prefs = useQuery({ queryKey: ['preferences-notif'], queryFn: listerPreferences })
  const push = useQuery({ queryKey: ['push-etat'], queryFn: etatPush })

  const changerPref = useMutation({
    mutationFn: (v: { categorie: string; p: Partial<Preference> }) => modifierPreference(v.categorie, v.p),
    onSuccess: () => cache.invalidateQueries({ queryKey: ['preferences-notif'] }),
    onError: (e) => setErreur(messageErreur(e)),
  })

  const basculerPush = useMutation({
    mutationFn: async (activer: boolean) => {
      setErreur(''); setInfo('')
      if (!activer) {
        await desactiverPush()
        await changerConsentement('notifications_push', false)
        return
      }
      const etat = push.data
      if (!etat?.serveurConfigure || !etat.clePublique) throw new Error(t('n8_push_serveur'))
      if (!pushPrisEnCharge()) throw new Error(t('n8_push_navigateur'))
      await changerConsentement('notifications_push', true) // accord explicite de la patiente
      try {
        const r = await activerPush(etat.clePublique)
        if (r !== 'ok') throw new Error(t('n8_push_refuse'))
      } catch (e) {
        await changerConsentement('notifications_push', false) // pas d'accord enregistre si l'appareil n'a pas pu etre abonne
        throw e
      }
      setInfo(t('n8_push_ok'))
    },
    onSuccess: () => cache.invalidateQueries({ queryKey: ['push-etat'] }),
    onError: (e) => setErreur(e instanceof Error && !('response' in e) ? e.message : messageErreur(e)),
  })

  const etat = push.data
  return (
    <section className={carte}>
      <h2 className="mb-1 flex items-center gap-2 font-semibold text-slate-900"><BellRing size={18} className="text-brand-600" />{t('n8_reglages')}</h2>
      <p className="mb-5 text-sm text-slate-500">{t('n8_reglages_txt')}</p>
      {erreur && <div className="mb-4"><Erreur message={erreur} /></div>}
      {info && <p role="status" className="mb-4 rounded-xl bg-teal-50 px-4 py-3 text-sm text-teal-700">{info}</p>}

      <div className="mb-6 flex items-start justify-between gap-4 rounded-2xl bg-slate-50 p-4">
        <div className="min-w-0">
          <p className="font-medium text-slate-900">{t('n8_push_titre')}</p>
          <p className="mt-1 text-sm text-slate-500">{t('n8_push_txt')}</p>
          {etat && !etat.serveurConfigure && <p className="mt-2"><Badge ton="amber">{t('n8_push_serveur')}</Badge></p>}
          {etat?.autorise && !etat.appareilAbonne && etat.serveurConfigure && <p className="mt-2"><Badge ton="amber">{t('n8_push_pas_appareil')}</Badge></p>}
        </div>
        <Interrupteur actif={!!etat?.autorise} libelle={t('n8_push_titre')} desactive={!etat || basculerPush.isPending}
          onChange={(v) => basculerPush.mutate(v)} />
      </div>

      {prefs.error && <Erreur message={messageErreur(prefs.error)} />}
      <ul className="divide-y divide-slate-100">
        {(prefs.data ?? []).map((p) => (
          <li key={p.categorie} className="py-4">
            <div className="flex items-center justify-between gap-4">
              <div className="min-w-0">
                <p className="font-medium text-slate-900">{t(`n8_cat_${p.categorie}`)}</p>
                <p className="text-sm text-slate-500">{t(`n8_cat_txt_${p.categorie}`)}</p>
              </div>
              <Interrupteur actif={p.active} libelle={t(`n8_cat_${p.categorie}`)} desactive={changerPref.isPending}
                onChange={(v) => changerPref.mutate({ categorie: p.categorie, p: { active: v } })} />
            </div>
            {p.active && p.categorie === 'motivation' && (
              <label className="mt-3 block max-w-xs">
                <span className={etiquette}>{t('n8_frequence')}</span>
                <select className={champ} value={p.frequence}
                  onChange={(e) => changerPref.mutate({ categorie: p.categorie, p: { frequence: e.target.value as Frequence } })}>
                  {FREQUENCES.map((f) => <option key={f} value={f}>{t(`n8_freq_${f}`)}</option>)}
                </select>
              </label>
            )}
            {p.active && p.categorie === 'rappel_rdv' && (
              <label className="mt-3 block max-w-xs">
                <span className={etiquette}>{t('n8_delai')}</span>
                <select className={champ} value={p.delaiRappelHeures}
                  onChange={(e) => changerPref.mutate({ categorie: p.categorie, p: { delaiRappelHeures: Number(e.target.value) } })}>
                  {[1, 2, 6, 12, 24, 48, 72].map((h) => <option key={h} value={h}>{t('n8_delai_heures', { h })}</option>)}
                </select>
              </label>
            )}
          </li>
        ))}
      </ul>
    </section>
  )
}
