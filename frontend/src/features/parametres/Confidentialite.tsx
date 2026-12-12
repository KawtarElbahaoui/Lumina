import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Camera, Check, MapPin, Mic, Bell, Sparkles, type LucideIcon } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { messageErreur } from '../../api/client'
import { changerConsentement, lireConsentements } from '../../api/phase6'
import { Chargement, Erreur } from '../../components/Etats'
import Interrupteur from '../../components/Interrupteur'
import { carte } from '../../components/ui'

const CHOIX: { type: string; Icone: LucideIcon }[] = [
  { type: 'transcription_vocale', Icone: Mic },
  { type: 'ocr', Icone: Camera },
  { type: 'assistant_ia', Icone: Sparkles },
  { type: 'notifications_push', Icone: Bell },
  { type: 'geolocalisation', Icone: MapPin },
]

/** Chaque service facultatif n'est actif que si la patiente l'a autorise ; elle peut retirer son accord a tout moment. */
export default function Confidentialite() {
  const { t } = useTranslation()
  const cache = useQueryClient()
  const [erreur, setErreur] = useState('')
  const etat = useQuery({ queryKey: ['consentements'], queryFn: lireConsentements })
  const maj = useMutation({
    mutationFn: (v: { type: string; accorde: boolean }) => changerConsentement(v.type, v.accorde),
    onSuccess: () => { setErreur(''); return cache.invalidateQueries({ queryKey: ['consentements'] }) },
    onError: (e) => setErreur(messageErreur(e)),
  })
  if (etat.isPending) return <Chargement />
  if (etat.isError) return <Erreur message={messageErreur(etat.error)} />

  return (
    <section className="space-y-4" aria-labelledby="t-conf">
      <div className={carte}>
        <h2 id="t-conf" className="font-semibold text-slate-900">{t('p10_conf_titre')}</h2>
        <p className="mt-1 text-sm text-slate-500">{t('p10_conf_aide')}</p>
        {erreur && <div className="mt-3"><Erreur message={erreur} /></div>}
        <ul className="mt-4 divide-y divide-slate-100">
          {CHOIX.map(({ type, Icone }) => (
            <li key={type} className="flex items-start gap-4 py-4">
              <span className="flex size-10 shrink-0 items-center justify-center rounded-xl bg-brand-50 text-brand-600"><Icone size={20} /></span>
              <div className="min-w-0 flex-1">
                <p className="font-medium text-slate-900">{t(`p10_c_${type}`)}</p>
                <p className="text-sm text-slate-500">{t(`p10_c_${type}_txt`)}</p>
              </div>
              <Interrupteur actif={etat.data[type] === true} libelle={t(`p10_c_${type}`)} desactive={maj.isPending}
                onChange={(v) => maj.mutate({ type, accorde: v })} />
            </li>
          ))}
        </ul>
      </div>
      <div className={`${carte} flex items-start gap-3 bg-slate-50/70`}>
        <Check size={20} className="mt-0.5 shrink-0 text-teal-600" />
        <p className="text-sm text-slate-600">{t('p10_conf_base')}</p>
      </div>
    </section>
  )
}
