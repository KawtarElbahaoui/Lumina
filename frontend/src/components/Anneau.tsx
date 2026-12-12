import { useId, type ReactNode } from 'react'

/** Anneau de progression anime (0 a 100) avec un degrade rose clair vers blanc (sur fond rose fonce). */
export default function Anneau({ valeur, taille = 132, epaisseur = 11, centre }: { valeur: number; taille?: number; epaisseur?: number; centre?: ReactNode }) {
  const id = useId()
  const r = (taille - epaisseur) / 2
  const c = 2 * Math.PI * r
  const v = Math.min(100, Math.max(0, valeur))
  return (
    <div className="relative inline-flex items-center justify-center" style={{ width: taille, height: taille }} role="img" aria-label={`${v} %`}>
      <svg width={taille} height={taille} className="-rotate-90">
        <defs>
          <linearGradient id={id} x1="0" y1="0" x2="1" y2="1">
            <stop offset="0" stopColor="#ffb3d4" />
            <stop offset="1" stopColor="#ffffff" />
          </linearGradient>
        </defs>
        <circle cx={taille / 2} cy={taille / 2} r={r} fill="none" stroke="currentColor" strokeOpacity=".14" strokeWidth={epaisseur} />
        <circle cx={taille / 2} cy={taille / 2} r={r} fill="none" stroke={`url(#${id})`} strokeWidth={epaisseur} strokeLinecap="round"
          strokeDasharray={c} strokeDashoffset={c * (1 - v / 100)} style={{ transition: 'stroke-dashoffset 1.1s cubic-bezier(.22,1,.36,1)' }} />
      </svg>
      <div className="absolute inset-0 flex flex-col items-center justify-center text-center">{centre ?? <span className="chiffre text-3xl font-semibold">{v}%</span>}</div>
    </div>
  )
}
