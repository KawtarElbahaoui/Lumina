import { MailCheck } from 'lucide-react'
import { Link, Navigate, useLocation } from 'react-router-dom'
import RenvoiVerification from './RenvoiVerification'

/** Affichee juste apres l'inscription quand une confirmation par e-mail est demandee. */
export default function EmailEnvoye() {
  const { state } = useLocation() as { state: { email?: string; envoye?: boolean } | null }
  if (!state?.email) return <Navigate to="/connexion" replace />
  return (
    <div className="space-y-5 text-center">
      <MailCheck className="mx-auto size-14 text-brand-500" />
      <h1 className="font-display text-3xl font-semibold text-slate-900">Vérifiez votre boîte mail</h1>
      {state.envoye
        ? <p className="text-sm text-slate-600">Nous avons envoyé un lien de confirmation à <strong>{state.email}</strong>. Ouvrez-le pour activer votre compte (valable 24 heures).</p>
        : <p role="alert" className="rounded-xl bg-amber-50 px-4 py-3 text-sm text-amber-800">Votre compte est créé, mais l'e-mail n'a pas pu être envoyé. Utilisez le bouton ci-dessous pour réessayer.</p>}
      <p className="text-xs text-slate-500">Rien reçu ? Regardez dans les courriers indésirables.</p>
      <RenvoiVerification email={state.email} />
      <Link to="/connexion" className="block text-sm font-semibold text-brand-600 hover:underline">Retour à la connexion</Link>
    </div>
  )
}
