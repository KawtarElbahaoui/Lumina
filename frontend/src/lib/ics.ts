import type { Rdv } from '../api/types'

const utc = (d: Date) => d.toISOString().replace(/[-:]/g, '').replace(/\.\d{3}/, '')
const echapper = (s: string) => s.replace(/\\/g, '\\\\').replace(/;/g, '\;').replace(/,/g, '\\,').replace(/\r?\n/g, '\\n')

/** Fichier .ics (agenda) d'un rendez-vous, avec une alarme 12 h avant. S'ouvre dans Google Agenda, Outlook, Apple Calendrier. */
export function telechargerIcs(r: Rdv, rappel: string) {
  const debut = new Date(r.dateHeure)
  const fin = new Date(debut.getTime() + 60 * 60_000)
  const lignes = [
    'BEGIN:VCALENDAR', 'VERSION:2.0', 'PRODID:-//Lumina//FR', 'CALSCALE:GREGORIAN', 'BEGIN:VEVENT',
    `UID:rdv-${r.id}@lumina`, `DTSTAMP:${utc(new Date())}`, `DTSTART:${utc(debut)}`, `DTEND:${utc(fin)}`,
    `SUMMARY:${echapper(r.titre)}`,
    ...(r.lieu ? [`LOCATION:${echapper(r.lieu)}`] : []),
    ...([r.professionnel, r.specialite].some(Boolean) ? [`DESCRIPTION:${echapper([r.professionnel, r.specialite].filter(Boolean).join(' - '))}`] : []),
    'BEGIN:VALARM', 'TRIGGER:-PT12H', 'ACTION:DISPLAY', `DESCRIPTION:${echapper(rappel)}`, 'END:VALARM',
    'END:VEVENT', 'END:VCALENDAR',
  ]
  const blob = new Blob([lignes.join('\r\n')], { type: 'text/calendar;charset=utf-8' })
  const a = document.createElement('a')
  a.href = URL.createObjectURL(blob)
  a.download = `rendez-vous-${r.id}.ics`
  a.click()
  URL.revokeObjectURL(a.href)
}
