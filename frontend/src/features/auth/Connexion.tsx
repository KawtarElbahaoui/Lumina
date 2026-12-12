import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link, useLocation, useNavigate } from 'react-router-dom'
import { z } from 'zod'
import { AxiosError } from 'axios'
import { messageErreur } from '../../api/client'
import RenvoiVerification from './RenvoiVerification'
import { useAuth } from '../../hooks/useAuth'
import { bouton, champ, erreurChamp, etiquette } from './styles'

const schema = z.object({
  email: z.string().email('Email invalide'),
  motDePasse: z.string().min(1, 'Mot de passe obligatoire'),
})

export default function Connexion() {
  const { connecter } = useAuth()
  const aller = useNavigate()
  const { state } = useLocation()
  const [erreur, setErreur] = useState('')
  const [nonVerifie, setNonVerifie] = useState('')
  const { register, handleSubmit, formState: { errors, isSubmitting } } =
    useForm<z.infer<typeof schema>>({ resolver: zodResolver(schema) })

  const envoyer = handleSubmit(async (v) => {
    setErreur('')
    setNonVerifie('')
    try {
      await connecter(v.email, v.motDePasse)
      aller('/')
    } catch (e) {
      setErreur(messageErreur(e))
      if ((e as AxiosError).response?.status === 403) setNonVerifie(v.email)
    }
  })

  return (
    <form onSubmit={envoyer} noValidate className="space-y-5">
      <div>
        <h1 className="font-display text-4xl font-semibold text-slate-900">Connexion</h1>
        <p className="mt-2 text-sm text-slate-500">Heureux de vous revoir. Connectez-vous pour accéder à votre espace.</p>
      </div>
      {state?.inscrite && <p className="rounded-xl bg-teal-50 px-4 py-3 text-sm text-teal-700">Compte créé. Vous pouvez vous connecter.</p>}
      <label className="block"><span className={etiquette}>Email</span>
        <input type="email" autoComplete="email" className={champ} {...register('email')} />
        <span className={erreurChamp}>{errors.email?.message}</span>
      </label>
      <label className="block"><span className={etiquette}>Mot de passe</span>
        <input type="password" autoComplete="current-password" className={champ} {...register('motDePasse')} />
        <span className={erreurChamp}>{errors.motDePasse?.message}</span>
      </label>
      {erreur && <p role="alert" className="rounded-xl bg-rose-50 px-4 py-3 text-sm text-rose-700">{erreur}</p>}
      {nonVerifie && <RenvoiVerification email={nonVerifie} />}
      <button className={bouton} disabled={isSubmitting}>Se connecter</button>
      <p className="text-center text-sm text-slate-500">Pas de compte ? <Link className="font-semibold text-brand-600 hover:underline" to="/inscription">S'inscrire</Link></p>
    </form>
  )
}
