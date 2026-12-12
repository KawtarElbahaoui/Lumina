import { useId } from 'react'

/** Marque Lumina : le ruban rose de la sensibilisation au cancer du sein, dans un carre arrondi. */
export default function Logo({ taille = 36 }: { taille?: number }) {
  const id = useId()
  return (
    <svg width={taille} height={taille} viewBox="0 0 32 32" role="img" aria-label="Lumina">
      <defs>
        <linearGradient id={id} x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" stopColor="#ff5599" />
          <stop offset="1" stopColor="#e8157a" />
        </linearGradient>
      </defs>
      <rect width="32" height="32" rx="9" fill={`url(#${id})`} />
      <g fill="none" stroke="#fff" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round">
        <path d="M16 6C11.6 6 9.6 10 11.6 13.4c1.6 2.8 6 6.4 9.6 12.6" />
        <path d="M16 6c4.4 0 6.4 4 4.4 7.4-1.6 2.8-6 6.4-9.6 12.6" />
      </g>
    </svg>
  )
}
