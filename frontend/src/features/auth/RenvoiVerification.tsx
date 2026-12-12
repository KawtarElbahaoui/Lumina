import { useEffect, useState } from 'react'
import { api } from '../../api/client'

/** Bouton « Renvoyer l'e-mail » avec une pause de 2 minutes (le serveur applique la meme limite). */
export default function RenvoiVerification({ email }: { email: string }) {
  const [reste, setReste] = useState(0)
  const [envoye, setEnvoye] = useState(false)
  const [erreur, setErreur] = useState(false)

  useEffect(() => {
    if (reste <= 0) return
    const id = window.setTimeout(() => setReste((r) => r - 1), 1000)
    return () => window.clearTimeout(id)
  }, [reste])

  async function renvoyer() {
    setErreur(false)
    try {
      await api.post('/auth/resend-verification', { email })
      setEnvoye(true)
      setReste(120)
    } catch {
      setErreur(true)
    }
  }

  return (
    <div className="space-y-2">
      <button type="button" onClick={renvoyer} disabled={reste > 0}
        className="w-full rounded-2xl border border-brand-300 bg-white px-4 py-3 text-sm font-semibold text-brand-700 transition hover:bg-brand-50 disabled:opacity-50">
        {reste > 0 ? `Renvoyer l'e-mail (${reste} s)` : 'Renvoyer l\'e-mail de confirmation'}
      </button>
      {envoye && <p className="text-xs text-teal-700">Si un compte en attente existe pour cette adresse, un nouvel e-mail vient d'être envoyé. Pensez à vérifier les courriers indésirables.</p>}
      {erreur && <p role="alert" className="text-xs text-rose-700">Envoi impossible pour le moment. Réessayez dans quelques instants.</p>}
    </div>
  )
}
