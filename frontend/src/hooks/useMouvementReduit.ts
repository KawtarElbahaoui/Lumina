import { useEffect, useState } from 'react'

/** Vrai si le systeme demande de reduire les animations. */
export function useMouvementReduit() {
  const [reduit, setReduit] = useState(() => typeof window !== 'undefined' && window.matchMedia('(prefers-reduced-motion: reduce)').matches)
  useEffect(() => {
    const m = window.matchMedia('(prefers-reduced-motion: reduce)')
    const f = () => setReduit(m.matches)
    m.addEventListener('change', f)
    return () => m.removeEventListener('change', f)
  }, [])
  return reduit
}
