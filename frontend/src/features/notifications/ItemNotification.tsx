import { useMutation, useQueryClient } from '@tanstack/react-query'
import { BellRing, CalendarClock, FileText, HeartHandshake, Pill, Repeat, Sparkles, Tag, ClipboardList, Route, Bell, type LucideIcon } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { useNavigate } from 'react-router-dom'
import { destinationNotif, groupeNotif, lireNotification, toutLire, type CategorieNotif, type Notif } from '../../api/phase8'
import { Badge } from '../../components/Pastille'
import { boutonLeger } from '../../components/ui'
import { formatDate } from '../../i18n'

export const ICONES_NOTIF: Record<CategorieNotif, LucideIcon> = {
  motivation: Sparkles, rappel_rdv: CalendarClock, rappel_medicament: Pill, evenement_association: HeartHandshake,
  offre: Tag, document: FileText, parcours: Route, suivi: ClipboardList,
}

/** Actions communes au centre de notifications (cloche) et a la page Notifications. */
export function useActionsNotif(surErreur?: (e: unknown) => void) {
  const cache = useQueryClient()
  const navigate = useNavigate()
  const maj = () => Promise.all([
    cache.invalidateQueries({ queryKey: ['notifications'] }),
    cache.invalidateQueries({ queryKey: ['dashboard'] }),
  ])
  const lire = useMutation({ mutationFn: (id: number) => lireNotification(id), onSuccess: maj, onError: surErreur })
  const tout = useMutation({ mutationFn: toutLire, onSuccess: maj, onError: surErreur })
  /** "Consulter" : ouvre la page liee ET marque comme lue (afficher ne suffit jamais a marquer lue). */
  const consulter = (n: Notif, apres?: () => void) => {
    if (!n.lue) lire.mutate(n.id)
    navigate(destinationNotif(n))
    apres?.()
  }
  return { lire, tout, consulter }
}

export default function ItemNotification({ n, onConsulter, onLire }: { n: Notif; onConsulter: (n: Notif) => void; onLire: (id: number) => void }) {
  const { t } = useTranslation()
  const Icone = ICONES_NOTIF[n.categorie] ?? Bell
  return (
    <li className={`anim-entree rounded-3xl p-5 transition ${n.lue ? 'bg-white/70 ring-1 ring-slate-200' : 'carte-vivante border-s-4 border-brand-400 bg-white shadow-doux'}`}>
      <div className="flex items-start gap-3">
        <span className={`flex size-11 shrink-0 items-center justify-center rounded-2xl text-white ${n.lue ? 'bg-slate-300' : 'bg-gradient-to-br from-brand-400 to-brand-700 shadow-lg shadow-brand-500/30'}`}><Icone size={20} /></span>
        <div className="min-w-0 flex-1">
          <p className="flex flex-wrap items-center gap-2">
            <span className={`font-semibold ${n.lue ? 'text-slate-700' : 'text-slate-900'}`}>{n.titre}</span>
            {!n.lue && <span className="size-2 rounded-full bg-brand-600" aria-label={t('n8_non_lue')} />}
          </p>
          <p className="mt-1 whitespace-pre-line text-sm text-slate-600">{n.corps}</p>
          <p className="mt-2 flex flex-wrap items-center gap-2 text-xs text-slate-400">
            <Badge ton="slate">{t(`s9_g_${groupeNotif(n.categorie)}`)}</Badge>
            <span>{formatDate(n.dateEnvoi ?? n.datePlanifiee, true)}</span>
            {n.nombreRappels > 0 && <Badge ton="amber"><Repeat size={11} className="me-1" />{t('s9_n_rappel_envoye')}</Badge>}
            {n.statut === 'echec' && <Badge ton="amber"><BellRing size={12} className="me-1" />{t('n8_push_echec')}</Badge>}
          </p>
          <div className="mt-3 flex flex-wrap gap-2">
            <button type="button" className={`${boutonLeger} !px-3 !py-1.5 text-xs`} onClick={() => onConsulter(n)}>{t('s9_n_consulter')}</button>
            {!n.lue && <button type="button" className={`${boutonLeger} !px-3 !py-1.5 text-xs`} onClick={() => onLire(n.id)}>{t('s9_n_marquer')}</button>}
          </div>
        </div>
      </div>
    </li>
  )
}
