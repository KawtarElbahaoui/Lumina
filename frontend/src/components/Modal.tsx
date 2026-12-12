import { X } from 'lucide-react'
import { useEffect, type ReactNode } from 'react'
import { createPortal } from 'react-dom'
import { useTranslation } from 'react-i18next'
import { boutonIcone } from './ui'

export default function Modal({ ouvert, titre, onClose, children }: {
  ouvert: boolean; titre: string; onClose: () => void; children: ReactNode
}) {
  const { t } = useTranslation()
  useEffect(() => {
    if (!ouvert) return
    const touche = (e: KeyboardEvent) => e.key === 'Escape' && onClose()
    document.addEventListener('keydown', touche)
    document.body.style.overflow = 'hidden'
    return () => {
      document.removeEventListener('keydown', touche)
      document.body.style.overflow = ''
    }
  }, [ouvert, onClose])
  if (!ouvert) return null
  // Rendu dans <body> : une page animee (transform) ne doit pas servir de repere a la fenetre, sinon elle s'ouvre hors de l'ecran
  return createPortal(
    <div
      className="fixed inset-0 z-50 flex items-end justify-center bg-ink/60 backdrop-blur-sm sm:items-center sm:p-4"
      onMouseDown={(e) => e.target === e.currentTarget && onClose()}
    >
      <div role="dialog" aria-modal="true" aria-label={titre}
        className="max-h-[92vh] w-full overflow-y-auto rounded-t-[2rem] bg-white shadow-eleve ring-1 ring-slate-900/5 sm:max-w-xl sm:rounded-[2rem]">
        <div className="sticky top-0 z-10 flex items-center justify-between border-b border-slate-100 bg-white/90 px-7 py-5 backdrop-blur">
          <h2 className="font-display text-xl font-semibold text-slate-900">{titre}</h2>
          <button type="button" className={boutonIcone} onClick={onClose} aria-label={t('fermer')}><X size={20} /></button>
        </div>
        <div className="p-7">{children}</div>
      </div>
    </div>,
    document.body,
  )
}
