import { useQuery, useQueryClient } from '@tanstack/react-query'
import { useState, type ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { api, messageErreur } from '../api/client'
import Formulaire, { type Champ, type Valeurs } from './Formulaire'
import { boutonLeger, carte } from './ui'

/** Page commune : ajouter, lister, modifier et supprimer (symptomes, parcours, rendez-vous). */
export default function Module<T extends { id: number }>({ titre, url, champs, afficher, entete }: {
  titre: string; url: string; champs: Champ[]
  afficher: (element: T) => ReactNode; entete?: (liste: T[]) => ReactNode
}) {
  const { t } = useTranslation()
  const cache = useQueryClient()
  const [edition, setEdition] = useState<T | null>(null)
  const [erreurAction, setErreurAction] = useState('')
  const { data, isPending, error } = useQuery({
    queryKey: [url],
    queryFn: async () => (await api.get<T[]>(url, { params: { limit: 200 } })).data,
  })

  async function rafraichir() {
    await cache.invalidateQueries({ queryKey: [url] })
    await cache.invalidateQueries({ queryKey: ['dashboard'] })
  }

  async function supprimer(id: number) {
    if (!window.confirm(t('confirmer'))) return
    setErreurAction('')
    try {
      await api.delete(`${url}/${id}`)
      if (edition?.id === id) setEdition(null)
      await rafraichir()
    } catch (e) {
      setErreurAction(messageErreur(e))
    }
  }

  return (
    <div className="space-y-4">
      <h2 className="text-2xl font-semibold">{t(titre)}</h2>
      <section className={carte}>
        <Formulaire
          key={edition?.id ?? 'nouveau'}
          champs={champs}
          initial={edition ? (edition as unknown as Valeurs) : undefined}
          annuler={edition ? () => setEdition(null) : undefined}
          envoyer={async (v) => {
            if (edition) await api.put(`${url}/${edition.id}`, v)
            else await api.post(url, v)
            setEdition(null)
            await rafraichir()
          }}
        />
      </section>
      {isPending && <p>{t('chargement')}</p>}
      {error && <p className="text-red-700">{messageErreur(error)}</p>}
      {erreurAction && <p className="text-red-700">{erreurAction}</p>}
      {data && entete?.(data)}
      {data?.length === 0 && <p className="text-slate-500">{t('vide')}</p>}
      <ul className="space-y-3">
        {data?.map((element) => (
          <li key={element.id} className={`${carte} flex flex-wrap items-center justify-between gap-3`}>
            <div>{afficher(element)}</div>
            <div className="flex gap-2">
              <button className={boutonLeger} onClick={() => { setEdition(element); window.scrollTo(0, 0) }}>{t('modifier')}</button>
              <button className={boutonLeger} onClick={() => supprimer(element.id)}>{t('supprimer')}</button>
            </div>
          </li>
        ))}
      </ul>
    </div>
  )
}
