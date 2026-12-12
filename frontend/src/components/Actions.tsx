import { Pencil, Trash2 } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { boutonIcone } from './ui'

export default function Actions({ onModifier, onSupprimer }: { onModifier: () => void; onSupprimer: () => void }) {
  const { t } = useTranslation()
  return (
    <div className="flex shrink-0 items-center gap-0.5">
      <button type="button" className={boutonIcone} onClick={onModifier} aria-label={t('modifier')} title={t('modifier')}><Pencil size={16} /></button>
      <button type="button" className={`${boutonIcone} hover:bg-rose-50 hover:text-rose-600`} onClick={onSupprimer} aria-label={t('supprimer')} title={t('supprimer')}><Trash2 size={16} /></button>
    </div>
  )
}
