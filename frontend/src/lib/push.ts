import { abonnerPush, retirerPush, type Abonnement } from '../api/phase8'

export const pushPrisEnCharge = () =>
  typeof window !== 'undefined' && 'serviceWorker' in navigator && 'PushManager' in window && 'Notification' in window

/** La cle VAPID publique est en base64 URL ; le navigateur attend des octets. */
function enOctets(cle: string): BufferSource {
  const b64 = (cle + '='.repeat((4 - (cle.length % 4)) % 4)).replace(/-/g, '+').replace(/_/g, '/')
  const brut = atob(b64)
  const sortie = new Uint8Array(brut.length)
  for (let i = 0; i < brut.length; i++) sortie[i] = brut.charCodeAt(i)
  return sortie
}

function versAbonnement(s: PushSubscription): Abonnement {
  const j = s.toJSON()
  return { endpoint: s.endpoint, p256dh: j.keys?.p256dh ?? '', auth: j.keys?.auth ?? '' }
}

export type ResultatPush = 'ok' | 'refuse' | 'indisponible'

/** Demande la permission du navigateur, abonne cet appareil et l'enregistre cote serveur. */
export async function activerPush(clePublique: string): Promise<ResultatPush> {
  if (!pushPrisEnCharge()) return 'indisponible'
  if ((await Notification.requestPermission()) !== 'granted') return 'refuse'
  const reg = await navigator.serviceWorker.register('/sw.js')
  await navigator.serviceWorker.ready
  const existant = await reg.pushManager.getSubscription()
  const abo = existant ?? (await reg.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: enOctets(clePublique) }))
  await abonnerPush(versAbonnement(abo))
  return 'ok'
}

/** Retire l'abonnement de cet appareil (serveur puis navigateur). */
export async function desactiverPush(): Promise<void> {
  if (!pushPrisEnCharge()) return
  const reg = await navigator.serviceWorker.getRegistration('/sw.js')
  const abo = await reg?.pushManager.getSubscription()
  if (!abo) return
  try {
    await retirerPush(versAbonnement(abo))
  } finally {
    await abo.unsubscribe()
  }
}
