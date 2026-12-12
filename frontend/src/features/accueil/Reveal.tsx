import { useEffect, useRef, useState, type ReactNode } from 'react'

/** Fait apparaitre son contenu en douceur quand il entre dans l'ecran (une seule fois). */
export default function Reveal({ children, delai = 0, className = '' }: { children: ReactNode; delai?: number; className?: string }) {
  const ref = useRef<HTMLDivElement>(null)
  const [vu, setVu] = useState(false)
  useEffect(() => {
    const el = ref.current
    if (!el) return
    if (typeof IntersectionObserver === 'undefined') { setVu(true); return }
    const obs = new IntersectionObserver((entrees) => {
      if (entrees.some((e) => e.isIntersecting)) { setVu(true); obs.disconnect() }
    }, { threshold: 0.15 })
    obs.observe(el)
    return () => obs.disconnect()
  }, [])
  return <div ref={ref} className={`reveal ${vu ? 'vu' : ''} ${className}`} style={{ ['--delai' as string]: `${delai}ms` }}>{children}</div>
}
