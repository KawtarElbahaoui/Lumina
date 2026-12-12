import { useQuery, useQueryClient } from '@tanstack/react-query'
import { api, effacerJetons, garderJetons, lireRefresh } from '../api/client'

export type Patiente = { id: number; email: string; prenom: string | null; nom: string | null; langue: string }

export function useAuth() {
  const cache = useQueryClient()
  const moi = useQuery({
    queryKey: ['moi'],
    queryFn: async () => (lireRefresh() ? (await api.get<Patiente>('/me')).data : null),
    retry: false,
    staleTime: 60_000,
  })

  async function connecter(email: string, motDePasse: string) {
    garderJetons((await api.post('/auth/login', { email, motDePasse })).data)
    await cache.resetQueries({ queryKey: ['moi'] })
  }

  async function deconnecter() {
    try {
      await api.post('/auth/logout', { refreshToken: lireRefresh() })
    } finally {
      effacerJetons()
      cache.clear()
      window.location.assign('/bienvenue')
    }
  }

  return { patiente: moi.data, chargement: moi.isPending, erreur: moi.error, connecter, deconnecter }
}
