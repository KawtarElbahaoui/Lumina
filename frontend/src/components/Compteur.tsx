import { useEffect, useState } from 'react'

/** Affiche un nombre qui monte doucement de 0 a sa valeur (sans animation si le systeme demande de les reduire). */
export default function Compteur({ valeur, formater = (n: number) => String(Math.round(n)), duree = 900 }: {
  valeur: number; formater?: (n: number) => string; duree?: number
}) {
  const [courant, setCourant] = useState(0)

  useEffect(() => {
    if (typeof window === 'undefined' || window.matchMedia('(prefers-reduced-motion: reduce)').matches || valeur === 0) {
      setCourant(valeur)
      return
    }
    let image = 0
    const debut = performance.now()
    const pas = (maintenant: number) => {
      const p = Math.min(1, (maintenant - debut) / duree)
      setCourant(valeur * (1 - Math.pow(1 - p, 3))) // ralentit en fin de course
      if (p < 1) image = requestAnimationFrame(pas)
    }
    image = requestAnimationFrame(pas)
    return () => cancelAnimationFrame(image)
  }, [valeur, duree])

  return <>{formater(courant)}</>
}
