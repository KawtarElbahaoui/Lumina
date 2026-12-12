import { useQuery } from '@tanstack/react-query'
import { Bell, CheckCheck } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, useLocation } from 'react-router-dom'
import { compteurNotifications, groupeNotif, GROUPES_NOTIF, listerNotifications, type GroupeNotif } from '../../api/phase8'
import { boutonIcone } from '../../components/ui'
import ItemNotification, { useActionsNotif } from './ItemNotification'

/** Cloche du haut de page : pastille de non lues, et panneau "centre de notifications". Ouvrir le panneau ne marque rien comme lu. */
export default function CentreNotifications() {
  const { t } = useTranslation()
  const [ouvert, setOuvert] = useState(false)
  const [groupe, setGroupe] = useState<GroupeNotif | ''>('')
  const zone = useRef<HTMLDivElement>(null)
  const { pathname } = useLocation()
  const actions = useActionsNotif()

  const compteur = useQuery({ queryKey: ['notifications', 'compteur'], queryFn: compteurNotifications, refetchInterval: 60_000 })
  const liste = useQuery({ queryKey: ['notifications', 'panneau'], queryFn: () => listerNotifications(false), enabled: ouvert, refetchInterval: ouvert ? 60_000 : false })
  const nb = compteur.data ?? 0

  useEffect(() => setOuvert(false), [pathname])
  useEffect(() => {
    if (!ouvert) return
    const dehors = (e: MouseEvent) => { if (zone.current && !zone.current.contains(e.target as Node)) setOuvert(false) }
    const echap = (e: KeyboardEvent) => e.key === 'Escape' && setOuvert(false)
    document.addEventListener('mousedown', dehors)
    document.addEventListener('keydown', echap)
    return () => { document.removeEventListener('mousedown', dehors); document.removeEventListener('keydown', echap) }
  }, [ouvert])

  const affichees = (liste.data ?? []).filter((n) => groupe === '' || groupeNotif(n.categorie) === groupe).slice(0, 30)

  return (
    <div className="relative" ref={zone}>
      <button type="button" className={`${boutonIcone} relative !size-10`} aria-haspopup="dialog" aria-expanded={ouvert}
        aria-label={nb > 0 ? t('s9_n_cloche_non_lues', { n: nb }) : t('notifications')} onClick={() => setOuvert(!ouvert)}>
        <Bell size={21} className={nb > 0 ? 'anim-sonne' : ''} />
        {nb > 0 && (
          <span className="absolute -end-0.5 -top-0.5 flex min-w-5 items-center justify-center rounded-full bg-brand-600 px-1 text-[11px] font-bold leading-5 text-white ring-2 ring-white">
            {nb > 99 ? '99+' : nb}
          </span>
        )}
      </button>
      {ouvert && (
        <div role="dialog" aria-label={t('notifications')}
          className="z-40 flex max-h-[75vh] flex-col rounded-2xl border border-slate-200 bg-white shadow-2xl max-sm:fixed max-sm:inset-x-3 max-sm:top-16 sm:absolute sm:end-0 sm:mt-2 sm:w-[26rem]">
          <div className="flex items-center justify-between gap-2 border-b border-slate-100 px-4 py-3">
            <h2 className="font-semibold text-slate-900">{t('notifications')}</h2>
            <button type="button" disabled={nb === 0 || actions.tout.isPending} onClick={() => actions.tout.mutate()}
              className="inline-flex items-center gap-1.5 rounded-lg px-2.5 py-1.5 text-xs font-medium text-brand-700 transition hover:bg-brand-50 disabled:opacity-40">
              <CheckCheck size={15} />{t('n8_tout_lu')}
            </button>
          </div>
          <div className="flex gap-1.5 overflow-x-auto border-b border-slate-100 px-3 py-2" role="group">
            {(['', ...GROUPES_NOTIF] as const).map((g) => (
              <button key={g || 'tout'} type="button" aria-pressed={groupe === g} onClick={() => setGroupe(g)}
                className={`whitespace-nowrap rounded-full px-3 py-1 text-xs font-medium ring-1 ring-inset transition ${groupe === g ? 'bg-brand-600 text-white ring-brand-600' : 'bg-white text-slate-600 ring-slate-300 hover:bg-brand-50'}`}>
                {g === '' ? t('n8_toutes') : t(`s9_g_${g}`)}
              </button>
            ))}
          </div>
          <div className="min-h-0 flex-1 overflow-y-auto p-3">
            {liste.isPending && <p className="py-8 text-center text-sm text-slate-400">{t('chargement')}</p>}
            {liste.isError && <p className="py-8 text-center text-sm text-rose-600">{t('s9_n_erreur')}</p>}
            {liste.data && affichees.length === 0 && <p className="py-8 text-center text-sm text-slate-400">{t('n8_vide')}</p>}
            <ul className="space-y-2.5">
              {affichees.map((n) => <ItemNotification key={n.id} n={n} onLire={(id) => actions.lire.mutate(id)} onConsulter={(x) => actions.consulter(x, () => setOuvert(false))} />)}
            </ul>
          </div>
          <div className="border-t border-slate-100 px-4 py-2.5 text-center">
            <Link to="/notifications" className="text-sm font-medium text-brand-600 hover:text-brand-700">{t('s9_n_voir_toutes')}</Link>
          </div>
        </div>
      )}
    </div>
  )
}
