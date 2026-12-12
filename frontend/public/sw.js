// Service worker de Lumina : affiche les notifications push et ouvre l'application au clic.
// Le contenu recu est deja neutre cote serveur (aucun nom de medicament ni objet de rendez-vous).
self.addEventListener('install', () => self.skipWaiting())
self.addEventListener('activate', (event) => event.waitUntil(self.clients.claim()))

self.addEventListener('push', (event) => {
  let d = {}
  try { d = event.data ? event.data.json() : {} } catch { d = {} }
  event.waitUntil(
    self.registration.showNotification(d.titre || 'Lumina', {
      body: d.corps || '',
      tag: d.id ? 'lumina-' + d.id : undefined,
      data: { url: d.url || '/notifications' },
    }),
  )
})

self.addEventListener('notificationclick', (event) => {
  event.notification.close()
  const url = (event.notification.data && event.notification.data.url) || '/notifications'
  event.waitUntil(
    self.clients.matchAll({ type: 'window', includeUncontrolled: true }).then((fenetres) => {
      for (const f of fenetres) {
        if ('focus' in f) { f.navigate(url); return f.focus() }
      }
      return self.clients.openWindow(url)
    }),
  )
})
