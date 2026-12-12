import type { LucideIcon } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import PageHeader from '../../components/PageHeader'
import { Vide } from '../../components/Etats'
import { Sparkles } from 'lucide-react'

export default function PageVide({ titre, Icone }: { titre: string; Icone?: LucideIcon }) {
  const { t } = useTranslation()
  return (
    <>
      <PageHeader titre={t(titre)} />
      <Vide Icone={Icone ?? Sparkles} titre={t('bientot')} />
    </>
  )
}
