import { useState, type FormEvent } from 'react'
import { useTranslation } from 'react-i18next'
import { messageErreur } from '../api/client'
import { bouton, boutonLeger, champ, etiquette } from './ui'

export type Champ = {
  nom: string; libelle: string
  /** echelle = choix d'une valeur de 0 a 10 */
  type?: 'text' | 'number' | 'date' | 'datetime-local' | 'textarea' | 'select' | 'echelle'
  options?: { valeur: string | number; texte: string }[]
  requis?: boolean; min?: number; max?: number; longueur?: number
}
export type Valeurs = Record<string, unknown>

// L'API attend des dates completes avec fuseau ; le navigateur affiche l'heure locale
const versSaisie = (c: Champ, v: unknown) => {
  if (v == null) return ''
  if (c.type !== 'datetime-local') return String(v)
  const d = new Date(String(v))
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 16)
}
const versApi = (c: Champ, v: string) => {
  if (v.trim() === '') return null
  if (c.type === 'datetime-local') return new Date(v).toISOString()
  if (c.type === 'number' || c.type === 'echelle') return Number(v)
  if (c.type === 'select' && c.options?.some((o) => typeof o.valeur === 'number')) return Number(v)
  return v
}

/**
 * initial : l'element modifie (mode modification).
 * defauts : valeurs proposees pour un nouvel element.
 * apres   : appele apres un enregistrement reussi (par exemple pour fermer la fenetre).
 */
export default function Formulaire({ champs, initial, defauts, envoyer, annuler, apres }: {
  champs: Champ[]; initial?: Valeurs; defauts?: Valeurs
  envoyer: (v: Valeurs) => Promise<unknown>; annuler?: () => void; apres?: () => void
}) {
  const { t } = useTranslation()
  const depart = () => Object.fromEntries(champs.map((c) => [c.nom, versSaisie(c, initial?.[c.nom] ?? defauts?.[c.nom])]))
  const [valeurs, setValeurs] = useState<Record<string, string>>(depart)
  const [erreur, setErreur] = useState('')
  const [message, setMessage] = useState('')
  const [envoi, setEnvoi] = useState(false)

  async function soumettre(e: FormEvent) {
    e.preventDefault()
    setErreur(''); setMessage(''); setEnvoi(true)
    try {
      // les champs non affiches (notes liees, zone...) sont conserves
      await envoyer({ ...initial, ...Object.fromEntries(champs.map((c) => [c.nom, versApi(c, valeurs[c.nom])])) })
      if (apres) apres()
      else setMessage(t('fait'))
      if (!initial) setValeurs(depart())
    } catch (x) {
      setErreur(messageErreur(x))
    } finally {
      setEnvoi(false)
    }
  }

  return (
    <form onSubmit={soumettre} className="grid gap-4 sm:grid-cols-2">
      {champs.map((c) => {
        const libelle = (
          <span className={etiquette}>{t(c.libelle)}{c.requis && <span className="text-brand-600"> *</span>}</span>
        )
        if (c.type === 'echelle') {
          return (
            <div key={c.nom} className="sm:col-span-2">
              {libelle}
              <div className="mt-2 flex flex-wrap gap-1.5" role="group" aria-label={t(c.libelle)}>
                {Array.from({ length: 11 }, (_, i) => i).map((i) => {
                  const actif = valeurs[c.nom] === String(i)
                  return (
                    <button key={i} type="button" aria-pressed={actif}
                      onClick={() => setValeurs({ ...valeurs, [c.nom]: actif ? '' : String(i) })}
                      className={`size-10 rounded-xl text-sm font-semibold ring-1 ring-inset transition ${
                        actif ? 'bg-brand-600 text-white ring-brand-600' : 'bg-white text-slate-600 ring-slate-300 hover:bg-slate-50'}`}>
                      {i}
                    </button>
                  )
                })}
              </div>
            </div>
          )
        }
        const commun = {
          name: c.nom, value: valeurs[c.nom], required: c.requis, className: champ,
          onChange: (e: { target: { value: string } }) => setValeurs({ ...valeurs, [c.nom]: e.target.value }),
        }
        return (
          <label key={c.nom} className={c.type === 'textarea' ? 'sm:col-span-2' : ''}>
            {libelle}
            {c.type === 'select' ? (
              <select {...commun}>
                <option value="">{t('choisir')}</option>
                {c.options?.map((o) => <option key={o.valeur} value={o.valeur}>{o.texte}</option>)}
              </select>
            ) : c.type === 'textarea' ? (
              <textarea {...commun} rows={3} maxLength={5000} />
            ) : (
              <input {...commun} type={c.type ?? 'text'} min={c.min} max={c.max} maxLength={c.longueur} />
            )}
          </label>
        )
      })}
      {erreur && <p role="alert" className="rounded-xl bg-rose-50 px-4 py-3 text-sm text-rose-700 sm:col-span-2">{erreur}</p>}
      {message && <p className="rounded-xl bg-teal-50 px-4 py-3 text-sm text-teal-700 sm:col-span-2">{message}</p>}
      <div className="flex justify-end gap-2 pt-2 sm:col-span-2">
        {annuler && <button type="button" className={boutonLeger} onClick={annuler}>{t('annuler')}</button>}
        <button className={bouton} disabled={envoi}>{t(initial ? 'enregistrer' : 'ajouter')}</button>
      </div>
    </form>
  )
}
