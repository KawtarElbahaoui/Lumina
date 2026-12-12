import { useCallback, useEffect, useRef, useState } from 'react'

const DUREE_MAX = 300 // 5 minutes
const FORMATS = ['audio/webm;codecs=opus', 'audio/webm', 'audio/mp4', 'audio/ogg;codecs=opus']

/** Enregistrement avec MediaRecorder. Le micro est coupe des que l'enregistrement s'arrete. */
export function useEnregistreurAudio() {
  const [etat, setEtat] = useState<'repos' | 'enregistrement' | 'termine'>('repos')
  const [audio, setAudio] = useState<Blob | null>(null)
  const [secondes, setSecondes] = useState(0)
  /** '' | 'indisponible' | 'refuse' (le composant affiche le texte traduit) */
  const [erreur, setErreur] = useState('')
  const enregistreur = useRef<MediaRecorder | null>(null)
  const flux = useRef<MediaStream | null>(null)
  const minuteur = useRef<number | undefined>(undefined)
  const morceaux = useRef<Blob[]>([])

  const couper = useCallback(() => {
    window.clearInterval(minuteur.current)
    flux.current?.getTracks().forEach((t) => t.stop())
    flux.current = null
  }, [])

  const arreter = useCallback(() => {
    if (enregistreur.current?.state === 'recording') enregistreur.current.stop()
  }, [])

  const demarrer = useCallback(async () => {
    setErreur('')
    if (!navigator.mediaDevices?.getUserMedia || typeof MediaRecorder === 'undefined') {
      setErreur('indisponible')
      return
    }
    try {
      flux.current = await navigator.mediaDevices.getUserMedia({ audio: true })
    } catch {
      setErreur('refuse')
      return
    }
    const type = FORMATS.find((f) => MediaRecorder.isTypeSupported(f))
    const rec = new MediaRecorder(flux.current, type ? { mimeType: type } : undefined)
    morceaux.current = []
    rec.ondataavailable = (e) => { if (e.data.size > 0) morceaux.current.push(e.data) }
    rec.onstop = () => {
      couper()
      setAudio(new Blob(morceaux.current, { type: rec.mimeType || 'audio/webm' }))
      setEtat('termine')
    }
    enregistreur.current = rec
    rec.start()
    setAudio(null)
    setSecondes(0)
    setEtat('enregistrement')
    minuteur.current = window.setInterval(() => {
      setSecondes((s) => {
        if (s + 1 >= DUREE_MAX) arreter()
        return s + 1
      })
    }, 1000)
  }, [arreter, couper])

  const recommencer = useCallback(() => { setAudio(null); setSecondes(0); setEtat('repos') }, [])

  useEffect(() => () => { arreter(); couper() }, [arreter, couper])

  return { etat, audio, secondes, erreur, demarrer, arreter, recommencer, dureeMax: DUREE_MAX }
}
