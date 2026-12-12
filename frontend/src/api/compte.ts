import { api } from './client'

export const changerMotDePasse = async (ancien: string, nouveau: string) => api.post('/compte/mot-de-passe', { ancien, nouveau })

/** Telecharge toutes les donnees de la patiente dans un fichier JSON. */
export async function exporterDonnees() {
  const r = await api.get<Blob>('/compte/export', { responseType: 'blob' })
  const a = document.createElement('a')
  a.href = URL.createObjectURL(r.data)
  a.download = `mes-donnees-lumina-${new Date().toISOString().slice(0, 10)}.json`
  a.click()
  URL.revokeObjectURL(a.href)
}
