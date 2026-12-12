import { useQuery, useQueryClient } from '@tanstack/react-query'
import { api } from '../api/client'
import type { Valeurs } from '../components/Formulaire'

/** Liste + ajout / modification / suppression d'un module de l'API (symptomes, evenements, rendez-vous). */
export function useCrud<T extends { id: number }>(url: string) {
  const cache = useQueryClient()
  const requete = useQuery({
    queryKey: [url],
    queryFn: async () => (await api.get<T[]>(url, { params: { limit: 200 } })).data,
  })

  async function rafraichir() {
    await cache.invalidateQueries({ queryKey: [url] })
    await cache.invalidateQueries({ queryKey: ['dashboard'] })
  }

  async function enregistrer(id: number | undefined, valeurs: Valeurs) {
    if (id) await api.put(`${url}/${id}`, valeurs)
    else await api.post(url, valeurs)
    await rafraichir()
  }

  async function supprimer(id: number) {
    await api.delete(`${url}/${id}`)
    await rafraichir()
  }

  return { liste: requete.data, chargement: requete.isPending, erreur: requete.error, enregistrer, supprimer }
}
