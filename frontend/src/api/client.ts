import axios, { AxiosError, type InternalAxiosRequestConfig } from 'axios'

export const baseURL = import.meta.env.VITE_API_URL ?? 'http://localhost:8080/api'
const CLE = 'lumina.refresh'

export const api = axios.create({ baseURL })

// Le jeton d'acces reste en memoire ; seul le jeton de rafraichissement est garde dans le navigateur
let accessToken: string | null = null
export const lireRefresh = () => localStorage.getItem(CLE)

export function garderJetons(j: { accessToken: string; refreshToken: string }) {
  accessToken = j.accessToken
  localStorage.setItem(CLE, j.refreshToken)
}

export function effacerJetons() {
  accessToken = null
  localStorage.removeItem(CLE)
}

// 1) Ajoute le jeton a chaque requete
api.interceptors.request.use((config) => {
  if (accessToken) config.headers.Authorization = `Bearer ${accessToken}`
  return config
})

// Un jeton de rafraichissement ne sert qu'une fois : un seul appel a la fois
let enCours: Promise<void> | null = null
function rafraichir() {
  enCours ??= axios
    .post(`${baseURL}/auth/refresh`, { refreshToken: lireRefresh() })
    .then((r) => garderJetons(r.data))
    .finally(() => { enCours = null })
  return enCours
}

// 2) Si le jeton a expire (401), on le renouvelle puis on rejoue la requete
api.interceptors.response.use(undefined, async (erreur: AxiosError) => {
  const requete = erreur.config as (InternalAxiosRequestConfig & { rejouee?: boolean }) | undefined
  if (erreur.response?.status !== 401 || !requete || requete.rejouee
      || requete.url?.startsWith('/auth/') || !lireRefresh()) {
    throw erreur
  }
  requete.rejouee = true
  try {
    await rafraichir()
  } catch (e) {
    if ((e as AxiosError).response?.status === 401) {
      effacerJetons()
      window.location.assign('/connexion')
    }
    throw e
  }
  return api(requete)
})

export function messageErreur(e: unknown) {
  const data = (e as AxiosError<{ erreur?: string }>).response?.data
  return data?.erreur ?? 'Le serveur ne repond pas. Verifiez que WildFly est demarre.'
}
