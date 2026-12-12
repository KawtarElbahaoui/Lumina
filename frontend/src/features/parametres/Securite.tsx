import { useMutation } from '@tanstack/react-query'
import { Download, KeyRound, ShieldCheck } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { messageErreur } from '../../api/client'
import { changerMotDePasse, exporterDonnees } from '../../api/compte'
import { Erreur } from '../../components/Etats'
import { bouton, boutonLeger, carte, champ, etiquette } from '../../components/ui'
import { useAuth } from '../../hooks/useAuth'

/** Force indicative d'un mot de passe : longueur et variete des caracteres (0 a 4). */
const force = (m: string) => [m.length >= 8, m.length >= 12, /[A-Z]/.test(m) && /[a-z]/.test(m), /\d/.test(m) && /[^A-Za-z0-9]/.test(m)].filter(Boolean).length

export default function Securite() {
  const { t } = useTranslation()
  const { deconnecter } = useAuth()
  const [ancien, setAncien] = useState('')
  const [nouveau, setNouveau] = useState('')
  const [confirmation, setConfirmation] = useState('')
  const [erreur, setErreur] = useState('')
  const [info, setInfo] = useState('')

  const changement = useMutation({
    mutationFn: () => changerMotDePasse(ancien, nouveau),
    // le serveur ferme toutes les sessions : on renvoie vers la connexion
    onSuccess: () => { setInfo(t('p10_mdp_ok')); window.setTimeout(() => { void deconnecter() }, 2200) },
    onError: (e) => { setInfo(''); setErreur(messageErreur(e)) },
  })
  const export_ = useMutation({ mutationFn: exporterDonnees, onError: (e) => setErreur(messageErreur(e)) })

  const f = force(nouveau)
  const valide = ancien !== '' && nouveau.length >= 8 && nouveau === confirmation && nouveau !== ancien
  const couleurs = ['bg-slate-200', 'bg-rose-500', 'bg-amber-500', 'bg-lime-500', 'bg-teal-600']

  return (
    <div className="space-y-4">
      <section className={carte} aria-labelledby="t-mdp">
        <h2 id="t-mdp" className="flex items-center gap-2 font-semibold text-slate-900"><KeyRound size={18} className="text-brand-600" />{t('p10_mdp_titre')}</h2>
        <p className="mt-1 text-sm text-slate-500">{t('p10_mdp_aide')}</p>
        {erreur && <div className="mt-3"><Erreur message={erreur} /></div>}
        {info && <p role="status" className="mt-3 rounded-xl bg-teal-50 px-4 py-3 text-sm text-teal-800">{info}</p>}
        <form className="mt-4 grid max-w-md gap-4" onSubmit={(e) => { e.preventDefault(); setErreur(''); changement.mutate() }}>
          <label><span className={etiquette}>{t('p10_mdp_ancien')}</span>
            <input type="password" autoComplete="current-password" className={champ} value={ancien} onChange={(e) => setAncien(e.target.value)} /></label>
          <label><span className={etiquette}>{t('p10_mdp_nouveau')}</span>
            <input type="password" autoComplete="new-password" minLength={8} maxLength={72} className={champ} value={nouveau} onChange={(e) => setNouveau(e.target.value)} /></label>
          {nouveau && (
            <div aria-live="polite">
              <div className="flex gap-1">{[1, 2, 3, 4].map((i) => <span key={i} className={`h-1.5 flex-1 rounded-full ${i <= f ? couleurs[f] : 'bg-slate-200'}`} />)}</div>
              <p className="mt-1 text-xs text-slate-500">{t(`p10_force_${f}`)}</p>
            </div>
          )}
          <label><span className={etiquette}>{t('p10_mdp_confirmer')}</span>
            <input type="password" autoComplete="new-password" className={champ} value={confirmation} onChange={(e) => setConfirmation(e.target.value)} /></label>
          {confirmation && nouveau !== confirmation && <p className="-mt-2 text-xs text-rose-600">{t('p10_mdp_different')}</p>}
          <button type="submit" className={`${bouton} justify-self-start`} disabled={!valide || changement.isPending}>{t('p10_mdp_bouton')}</button>
        </form>
      </section>

      <section className={carte} aria-labelledby="t-don">
        <h2 id="t-don" className="flex items-center gap-2 font-semibold text-slate-900"><ShieldCheck size={18} className="text-brand-600" />{t('p10_don_titre')}</h2>
        <p className="mt-1 text-sm text-slate-500">{t('p10_don_aide')}</p>
        <button type="button" className={`${boutonLeger} mt-4`} disabled={export_.isPending} onClick={() => export_.mutate()}>
          <Download size={16} />{t(export_.isPending ? 'p10_don_cours' : 'p10_don_bouton')}
        </button>
      </section>
    </div>
  )
}
