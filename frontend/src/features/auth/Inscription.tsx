import { zodResolver } from '@hookform/resolvers/zod'
import { useState } from 'react'
import { useForm } from 'react-hook-form'
import { Link, useNavigate } from 'react-router-dom'
import { z } from 'zod'
import { api, messageErreur } from '../../api/client'
import { bouton, champ, erreurChamp, etiquette } from './styles'

const schema = z.object({
  prenom: z.string().max(100),
  nom: z.string().max(100),
  email: z.string().email('Email invalide'),
  motDePasse: z.string().min(8, '8 caractères minimum').max(72, '72 caractères maximum'),
  accepteCgu: z.boolean().refine((v) => v, 'Obligatoire'),
  accepteDonneesSante: z.boolean().refine((v) => v, 'Obligatoire'),
})

export default function Inscription() {
  const aller = useNavigate()
  const [erreur, setErreur] = useState('')
  const { register, handleSubmit, formState: { errors, isSubmitting } } =
    useForm<z.infer<typeof schema>>({
      resolver: zodResolver(schema),
      defaultValues: { prenom: '', nom: '', email: '', motDePasse: '', accepteCgu: false, accepteDonneesSante: false },
    })

  const envoyer = handleSubmit(async (v) => {
    setErreur('')
    try {
      const { data } = await api.post<{ verificationRequise?: boolean; verificationEnvoyee?: boolean }>('/auth/register', v)
      if (data.verificationRequise) aller('/email-envoye', { state: { email: v.email, envoye: !!data.verificationEnvoyee } })
      else aller('/connexion', { state: { inscrite: true } })
    } catch (e) {
      setErreur(messageErreur(e))
    }
  })

  const champs = [
    ['prenom', 'Prénom', 'text', 'given-name'], ['nom', 'Nom', 'text', 'family-name'],
    ['email', 'Email', 'email', 'email'], ['motDePasse', 'Mot de passe', 'password', 'new-password'],
  ] as const

  return (
    <form onSubmit={envoyer} noValidate className="space-y-4">
      <div>
        <h1 className="font-display text-4xl font-semibold text-slate-900">Créer un compte</h1>
        <p className="mt-2 text-sm text-slate-500">Quelques informations suffisent pour commencer votre suivi.</p>
      </div>
      <div className="grid gap-4 sm:grid-cols-2">
        {champs.slice(0, 2).map(([nom, titre, type, auto]) => (
          <label key={nom} className="block"><span className={etiquette}>{titre}</span>
            <input type={type} autoComplete={auto} className={champ} {...register(nom)} />
            <span className={erreurChamp}>{errors[nom]?.message}</span>
          </label>
        ))}
      </div>
      {champs.slice(2).map(([nom, titre, type, auto]) => (
        <label key={nom} className="block"><span className={etiquette}>{titre}</span>
          <input type={type} autoComplete={auto} className={champ} {...register(nom)} />
          <span className={erreurChamp}>{errors[nom]?.message}</span>
        </label>
      ))}
      <div className="space-y-2.5 rounded-2xl bg-slate-50 p-4 text-sm text-slate-600">
        <label className="flex items-start gap-3"><input type="checkbox" className="mt-0.5 size-4 accent-brand-600" {...register('accepteCgu')} /> J'accepte les conditions d'utilisation</label>
        <span className={erreurChamp}>{errors.accepteCgu?.message}</span>
        <label className="flex items-start gap-3"><input type="checkbox" className="mt-0.5 size-4 accent-brand-600" {...register('accepteDonneesSante')} /> J'accepte le traitement de mes données de santé</label>
        <span className={erreurChamp}>{errors.accepteDonneesSante?.message}</span>
      </div>
      {erreur && <p role="alert" className="rounded-xl bg-rose-50 px-4 py-3 text-sm text-rose-700">{erreur}</p>}
      <button className={bouton} disabled={isSubmitting}>Créer mon compte</button>
      <p className="text-center text-sm text-slate-500">Déjà inscrite ? <Link className="font-semibold text-brand-600 hover:underline" to="/connexion">Se connecter</Link></p>
    </form>
  )
}
