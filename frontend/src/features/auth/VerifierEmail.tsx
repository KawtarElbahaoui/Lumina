import { useEffect, useRef, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { CheckCircle2, Loader2, XCircle } from 'lucide-react'
import { api, messageErreur } from '../../api/client'

/** Page ouverte depuis le lien du courriel : confirme l'adresse e-mail. */
export default function VerifierEmail() {
  const [params] = useSearchParams()
  const token = params.get('token') ?? ''
  const [etat, setEtat] = useState<'attente' | 'ok' | 'erreur'>('attente')
  const [message, setMessage] = useState('')
  const lance = useRef(false)

  useEffect(() => {
    if (lance.current) return // le mode strict de React appelle deux fois : un lien ne sert qu'une fois
    lance.current = true
    if (!token) { setEtat('erreur'); setMessage('Lien incomplet.'); return }
    api.post('/auth/verify-email', { token })
      .then(() => setEtat('ok'))
      .catch((e) => { setEtat('erreur'); setMessage(messageErreur(e)) })
  }, [token])

  return (
    <div className="space-y-5 text-center">
      {etat === 'attente' && <><Loader2 className="mx-auto size-12 animate-spin text-brand-500" /><p className="text-slate-600">Confirmation en cours…</p></>}
      {etat === 'ok' && (
        <>
          <CheckCircle2 className="mx-auto size-14 text-emerald-500" />
          <h1 className="font-display text-3xl font-semibold text-slate-900">Adresse confirmée</h1>
          <p className="text-sm text-slate-500">Merci ! Votre compte est actif. Vous pouvez vous connecter.</p>
          <Link to="/connexion" className="btn-lumina inline-block rounded-2xl px-6 py-3 text-sm font-semibold text-white">Se connecter</Link>
        </>
      )}
      {etat === 'erreur' && (
        <>
          <XCircle className="mx-auto size-14 text-rose-500" />
          <h1 className="font-display text-3xl font-semibold text-slate-900">Lien non valide</h1>
          <p role="alert" className="text-sm text-slate-500">{message}</p>
          <p className="text-sm text-slate-500">Connectez-vous pour demander un nouvel e-mail de confirmation.</p>
          <Link to="/connexion" className="font-semibold text-brand-600 hover:underline">Aller à la connexion</Link>
        </>
      )}
    </div>
  )
}
