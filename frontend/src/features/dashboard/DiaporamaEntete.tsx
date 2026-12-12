import { useEffect, useState } from 'react'

/** Images placees dans src/assets/entete : elles defilent en fondu derriere l'accueil. */
const images = Object.values(import.meta.glob('../../assets/entete/*.{jpg,jpeg,png,webp,avif}', { eager: true, query: '?url', import: 'default' })) as string[]

export default function DiaporamaEntete() {
  const [i, setI] = useState(0)
  useEffect(() => {
    if (images.length < 2 || window.matchMedia('(prefers-reduced-motion: reduce)').matches) return
    const id = window.setInterval(() => setI((n) => (n + 1) % images.length), 6000)
    return () => window.clearInterval(id)
  }, [])
  if (images.length === 0) return null
  return (
    <div aria-hidden="true" className="pointer-events-none absolute inset-0 -z-10 overflow-hidden">
      {images.map((src, k) => (
        <img key={src} src={src} alt="" loading={k === 0 ? 'eager' : 'lazy'}
          className={`absolute inset-0 size-full object-cover object-[75%_50%] sm:object-center transition-opacity duration-[1500ms] ${k === i ? 'opacity-100' : 'opacity-0'}`} />
      ))}
      <div className="absolute inset-0 bg-gradient-to-r from-brand-900/80 via-brand-900/25 to-transparent" />
    </div>
  )
}
