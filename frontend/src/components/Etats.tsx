import type { LucideIcon } from 'lucide-react'
import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'
import { carte } from './ui'

export function Chargement() {
  const { t } = useTranslation()
  return (
    <div role="status" aria-label={t('chargement')} className="grid animate-pulse gap-4 sm:grid-cols-2 lg:grid-cols-4">
      {[0, 1, 2, 3].map((i) => <div key={i} className="h-32 rounded-3xl bg-slate-200/60" />)}
      <div className="h-72 rounded-3xl bg-slate-200/60 sm:col-span-2 lg:col-span-4" />
    </div>
  )
}

export function Erreur({ message }: { message: string }) {
  return <p role="alert" className="rounded-2xl border border-rose-200 bg-rose-50 px-5 py-4 text-sm text-rose-700">{message}</p>
}

export function Vide({ Icone, titre, texte, action }: { Icone: LucideIcon; titre: string; texte?: string; action?: ReactNode }) {
  return (
    <div className={`${carte} flex flex-col items-center px-6 py-12 text-center`}>
      <span className="relative flex size-16 items-center justify-center rounded-3xl bg-gradient-to-br from-brand-50 to-lueur-100 text-brand-600 shadow-doux"><Icone size={28} /></span>
      <h3 className="mt-5 font-display text-xl font-semibold text-slate-900">{titre}</h3>
      {texte && <p className="mt-1 max-w-md text-sm text-slate-500">{texte}</p>}
      {action && <div className="mt-5">{action}</div>}
    </div>
  )
}
