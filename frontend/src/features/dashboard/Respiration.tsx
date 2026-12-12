import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { useMouvementReduit } from '../../hooks/useMouvementReduit'

/** Une minute de respiration : un cercle qui se gonfle et se vide (cycle de 10 s). Sans animation si le systeme le demande. */
export default function Respiration() {
  const { t } = useTranslation()
  const reduit = useMouvementReduit()
  const [inspire, setInspire] = useState(true)
  useEffect(() => {
    if (reduit) return
    const id = window.setInterval(() => setInspire((v) => !v), 5000)
    return () => window.clearInterval(id)
  }, [reduit])
  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <div className="flex flex-1 flex-col items-center justify-center py-4">
        <div className="relative flex size-32 items-center justify-center">
          <span className={`absolute inset-0 rounded-full bg-brand-200/60 ${reduit ? '' : 'anim-respire'}`} />
          <span className={`absolute inset-4 rounded-full bg-gradient-to-br from-brand-300 to-brand-500 ${reduit ? '' : 'anim-respire'}`} style={{ animationDelay: '0s' }} />
          <span className="relative text-sm font-semibold text-white" aria-live="polite">{reduit ? t('s9_r_calme') : t(inspire ? 's9_r_inspirez' : 's9_r_expirez')}</span>
        </div>
      </div>
      <p className="text-center text-xs text-slate-500">{t('s9_r_aide')}</p>
    </div>
  )
}
