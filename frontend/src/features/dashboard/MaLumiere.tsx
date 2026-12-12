import { Sun } from 'lucide-react'
import { useTranslation } from 'react-i18next'

const RAYONS = 12

/**
 * "Ma lumiere" : brille davantage a chaque entree notee ces 7 derniers jours, sans jamais s'eteindre
 * (le coeur est toujours allume, au minimum 4 rayons). Les rayons tournent doucement, le coeur pulse.
 */
export default function MaLumiere({ entrees }: { entrees: number }) {
  const { t } = useTranslation()
  const allumes = Math.min(RAYONS, 4 + entrees)
  return (
    <div className="flex h-full flex-col">
      <h2 className="flex items-center gap-2 font-semibold text-slate-900"><Sun size={18} className="text-brand-600" />{t('s9_l_titre')}</h2>
      <div className="flex flex-1 items-center justify-center py-4">
        <svg viewBox="-60 -60 120 120" className="size-32" role="img" aria-label={t('s9_l_alt', { n: entrees })}>
          <defs>
            <radialGradient id="lumina-coeur"><stop offset="0%" stopColor="#ffdcec" /><stop offset="100%" stopColor="#ff2d87" /></radialGradient>
          </defs>
          <g className="anim-tourne">
            {Array.from({ length: RAYONS }, (_, i) => (
              <line key={i} x1="0" y1="-34" x2="0" y2="-50" stroke="#ff5599" strokeWidth="5" strokeLinecap="round"
                opacity={i < allumes ? 1 : 0.18} transform={`rotate(${(360 / RAYONS) * i})`} />
            ))}
          </g>
          <g className="anim-bat"><circle r="26" fill="url(#lumina-coeur)" /></g>
        </svg>
      </div>
      <p className="text-center text-xs text-slate-500">{t('s9_l_aide')}</p>
    </div>
  )
}
