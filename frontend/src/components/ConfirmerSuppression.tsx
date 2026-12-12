import { Trash2 } from 'lucide-react'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { messageErreur } from '../api/client'
import Modal from './Modal'
import { boutonLeger } from './ui'

/** Boite de confirmation avant suppression (remplace window.confirm). */
export default function ConfirmerSuppression({ ouvert, onClose, onConfirmer }: {
  ouvert: boolean; onClose: () => void; onConfirmer: () => Promise<unknown>
}) {
  const { t } = useTranslation()
  const [enCours, setEnCours] = useState(false)
  const [erreur, setErreur] = useState('')

  async function confirmer() {
    setEnCours(true); setErreur('')
    try {
      await onConfirmer()
      onClose()
    } catch (e) {
      setErreur(messageErreur(e))
    } finally {
      setEnCours(false)
    }
  }

  return (
    <Modal ouvert={ouvert} titre={t('supprimer_titre')} onClose={onClose}>
      <div className="flex gap-4">
        <div className="flex size-11 shrink-0 items-center justify-center rounded-full bg-rose-50 text-rose-600"><Trash2 size={20} /></div>
        <p className="pt-2 text-sm text-slate-600">{t('confirmer')}</p>
      </div>
      {erreur && <p role="alert" className="mt-4 text-sm text-rose-700">{erreur}</p>}
      <div className="mt-6 flex justify-end gap-2">
        <button type="button" className={boutonLeger} onClick={onClose}>{t('annuler')}</button>
        <button type="button" disabled={enCours} onClick={confirmer}
          className="inline-flex items-center justify-center rounded-xl bg-rose-600 px-4 py-2.5 text-sm font-semibold text-white transition hover:bg-rose-700 disabled:opacity-50">
          {t('supprimer')}
        </button>
      </div>
    </Modal>
  )
}
