import { Pencil, Trash2 } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { supprimerSymptome } from '../../api/suivi'
import type { Symptome } from '../../api/types'
import ConfirmerSuppression from '../../components/ConfirmerSuppression'
import Modal from '../../components/Modal'
import Pastille, { Badge } from '../../components/Pastille'
import { boutonLeger } from '../../components/ui'
import { formatHeure, formatJourMois } from '../../lib/format'
import { couleurSymptome } from '../../lib/symptomes'
import FormulaireSymptome, { useRafraichirSuivi, useZones } from './FormulaireSymptome'

export function useNomSymptome() {
  const { t } = useTranslation()
  return (s: Symptome) => (s.typeSymptome === 'autre' ? (s.typeAutre ?? t('autre')) : t(s.typeSymptome))
}

export function useNomZone() {
  const { i18n } = useTranslation()
  const zones = useZones()
  return (id: number | null) => {
    const z = zones.data?.find((x) => x.id === id)
    return z ? (i18n.language.startsWith('ar') ? z.libelleAr : z.libelleFr) : null
  }
}

export const dureeTexte = (min: number) => (min >= 1440 && min % 1440 === 0 ? `${min / 1440} j` : min >= 60 ? `${Math.floor(min / 60)} h${min % 60 ? ` ${min % 60}` : ''}` : `${min} min`)

/** Une ligne d'historique : date/heure, type, intensite, zone, etat. */
export function LigneSymptome({ s, onOuvrir }: { s: Symptome; onOuvrir: (s: Symptome) => void }) {
  const { t } = useTranslation()
  const nom = useNomSymptome()
  const zone = useNomZone()
  return (
    <li>
      <button type="button" onClick={() => onOuvrir(s)} className="flex w-full items-center gap-3 rounded-xl px-2 py-3 text-start transition hover:bg-brand-50/60">
        <span className="size-3 shrink-0 rounded-full" style={{ background: couleurSymptome(s.typeSymptome) }} />
        <span className="min-w-0 flex-1">
          <span className="block truncate font-medium text-slate-900">{nom(s)}</span>
          <span className="block text-xs text-slate-500">
            {formatJourMois(s.dateObservation)} · {formatHeure(s.dateObservation)}{zone(s.zoneCorporelleId) && ` · ${zone(s.zoneCorporelleId)}`}
          </span>
        </span>
        <span className="flex flex-col items-end gap-1">
          <Pastille valeur={s.intensite} />
          <Badge ton={s.enCours ? 'amber' : 'slate'}>{t(s.enCours ? 's9_f_en_cours' : 's9_f_termine')}</Badge>
        </span>
      </button>
    </li>
  )
}

/** Fiche d'une declaration, avec modification et suppression (apres confirmation). */
export default function DetailSymptome({ symptome, onClose }: { symptome: Symptome | null; onClose: () => void }) {
  const { t } = useTranslation()
  const nom = useNomSymptome()
  const zone = useNomZone()
  const rafraichir = useRafraichirSuivi()
  const [edition, setEdition] = useState(false)
  const [suppression, setSuppression] = useState(false)
  if (!symptome) return null
  if (edition) return <FormulaireSymptome ouvert symptome={symptome} onClose={() => { setEdition(false); onClose() }} />
  const lignes: [string, string | null][] = [
    [t('date'), `${formatJourMois(symptome.dateObservation)} · ${formatHeure(symptome.dateObservation)}`],
    [t('s9_f_etat'), t(symptome.enCours ? 's9_f_en_cours' : 's9_f_termine')],
    [t('s9_f_duree'), symptome.dureeMinutes != null ? dureeTexte(symptome.dureeMinutes) : null],
    [t('zone'), zone(symptome.zoneCorporelleId)],
    [t('s9_d_source'), symptome.sourceSaisie ? t(`s9_src_${symptome.sourceSaisie}`) : null],
    [t('commentaire'), symptome.commentaire],
  ]
  return (
    <>
      <Modal ouvert={!suppression} titre={nom(symptome)} onClose={onClose}>
        <div className="space-y-4">
          <div className="flex items-center gap-3"><span className="text-sm text-slate-500">{t('s9_f_intensite')}</span><Pastille valeur={symptome.intensite} /></div>
          <dl className="divide-y divide-slate-100 text-sm">
            {lignes.filter(([, v]) => v).map(([k, v]) => (
              <div key={k} className="flex gap-4 py-2.5"><dt className="w-28 shrink-0 text-slate-500">{k}</dt><dd dir="auto" className="whitespace-pre-line text-slate-900">{v}</dd></div>
            ))}
          </dl>
          <div className="flex justify-end gap-2">
            <button type="button" className={boutonLeger} onClick={() => setSuppression(true)}><Trash2 size={16} />{t('supprimer')}</button>
            <button type="button" className={boutonLeger} onClick={() => setEdition(true)}><Pencil size={16} />{t('modifier')}</button>
          </div>
        </div>
      </Modal>
      <ConfirmerSuppression ouvert={suppression} onClose={() => setSuppression(false)}
        onConfirmer={async () => { await supprimerSymptome(symptome.id); await rafraichir(); setSuppression(false); onClose() }} />
    </>
  )
}
