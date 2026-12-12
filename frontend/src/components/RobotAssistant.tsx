import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { MessageSquarePlus, Send, ShieldCheck, X } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { messageErreur } from '../api/client'
import { changerConsentement, lireConsentements } from '../api/phase6'
import { creerConversation, envoyerMessage, lireConversation, type Partage } from '../api/phase7'

const CLE = 'lumina.assistant.conversation'
const PARTAGES: Partage[] = ['symptomes', 'rendez_vous', 'parcours']

const lireId = (): number | null => {
  try { const v = localStorage.getItem(CLE); return v ? Number(v) : null } catch { return null }
}
const noterId = (id: number | null) => {
  try { if (id === null) localStorage.removeItem(CLE); else localStorage.setItem(CLE, String(id)) } catch { /* stockage indisponible */ }
}

/** Tete de robot : seule la tete bouge (petit salut, clignement des yeux). */
function Tete({ taille = 56 }: { taille?: number }) {
  return (
    <svg width={taille} height={taille} viewBox="0 0 64 64" aria-hidden="true" className="robot-tete overflow-visible">
      <defs>
        <linearGradient id="rb-tete" x1="0" y1="0" x2="1" y2="1">
          <stop offset="0" stopColor="#ff5599" /><stop offset="1" stopColor="#e8157a" />
        </linearGradient>
      </defs>
      <line x1="32" y1="9" x2="32" y2="16" stroke="#e8157a" strokeWidth="2.5" strokeLinecap="round" />
      <circle cx="32" cy="7" r="4" fill="#ff5599" className="robot-antenne" />
      <rect x="4" y="30" width="5" height="12" rx="2.5" fill="#c40f64" />
      <rect x="55" y="30" width="5" height="12" rx="2.5" fill="#c40f64" />
      <rect x="8" y="16" width="48" height="42" rx="16" fill="url(#rb-tete)" />
      <rect x="13" y="24" width="38" height="26" rx="11" fill="#23253a" />
      <ellipse cx="24" cy="35" rx="3.6" ry="4.4" fill="#fff" className="robot-oeil" />
      <ellipse cx="40" cy="35" rx="3.6" ry="4.4" fill="#fff" className="robot-oeil" />
      <path d="M26 44.5 Q32 49 38 44.5" stroke="#ffb36b" strokeWidth="2.4" fill="none" strokeLinecap="round" />
    </svg>
  )
}

/**
 * Robot flottant : un clic ouvre une conversation avec l'assistant, sur n'importe quelle page.
 * Meme API et memes regles que la page Assistant : consentement, donnees partagees cochees a chaque message,
 * aucun diagnostic ni conseil de traitement (garde-fous cote serveur). La conversation est enregistree des le 1er message.
 */
export default function RobotAssistant() {
  const { t } = useTranslation()
  const cache = useQueryClient()
  const [ouvert, setOuvert] = useState(false)
  const [id, setId] = useState<number | null>(lireId)
  const [texte, setTexte] = useState('')
  const [partage, setPartage] = useState<Partage[]>([])
  const [erreur, setErreur] = useState('')
  const fin = useRef<HTMLDivElement>(null)

  const consentements = useQuery({ queryKey: ['consentements'], queryFn: lireConsentements, enabled: ouvert })
  const autorise = consentements.data?.assistant_ia === true
  const conversation = useQuery({
    queryKey: ['assistant', id], queryFn: () => lireConversation(id!), enabled: ouvert && autorise && id !== null,
    retry: false,
  })
  const messages = conversation.data?.messages ?? []
  useEffect(() => {
    // Conversation supprimee ou introuvable : on repart d'une conversation neuve
    if (conversation.isError && id !== null) { noterId(null); setId(null) }
  }, [conversation.isError, id])
  useEffect(() => { fin.current?.scrollIntoView({ behavior: 'smooth' }) }, [messages.length, ouvert])

  const accord = useMutation({
    mutationFn: () => changerConsentement('assistant_ia', true),
    onSuccess: () => cache.invalidateQueries({ queryKey: ['consentements'] }),
    onError: (e) => setErreur(messageErreur(e)),
  })
  const envoi = useMutation({
    mutationFn: async () => {
      let cible = id
      if (cible === null) {
        cible = (await creerConversation()).id
        noterId(cible); setId(cible) // la conversation existe des maintenant, meme si la reponse tarde
      }
      await envoyerMessage(cible, texte.trim(), partage)
    },
    onSuccess: () => { setTexte(''); cache.invalidateQueries({ queryKey: ['assistant'] }) },
    onError: (e) => { setErreur(messageErreur(e)); cache.invalidateQueries({ queryKey: ['assistant'] }) },
  })

  const basculer = (p: Partage) => setPartage((l) => (l.includes(p) ? l.filter((x) => x !== p) : [...l, p]))

  return (
    <div className="fixed bottom-[calc(4.75rem+env(safe-area-inset-bottom))] end-4 z-40 lg:bottom-6 flex flex-col items-end gap-3 sm:end-6">
      {ouvert && (
        <section role="dialog" aria-label={t('q14_robot_titre')}
          className="anim-entree flex h-[min(34rem,calc(100dvh-8rem))] w-[min(24rem,calc(100vw-2rem))] flex-col overflow-hidden rounded-3xl bg-white shadow-eleve ring-1 ring-slate-200">
          <header className="flex items-center gap-3 bg-gradient-to-br from-brand-600 to-brand-800 px-4 py-3 text-white">
            <span className="flex size-10 items-center justify-center rounded-full bg-white/15"><Tete taille={30} /></span>
            <p className="min-w-0 flex-1 truncate font-semibold">{t('q14_robot_titre')}</p>
            <button type="button" className="rounded-lg p-2 hover:bg-white/15" aria-label={t('ia_nouvelle')} title={t('ia_nouvelle')}
              onClick={() => { noterId(null); setId(null); setErreur('') }}><MessageSquarePlus size={17} /></button>
            <button type="button" className="rounded-lg p-2 hover:bg-white/15" aria-label={t('q14_robot_fermer')} onClick={() => setOuvert(false)}><X size={18} /></button>
          </header>

          {!autorise ? (
            <div className="flex flex-1 flex-col items-center justify-center gap-4 p-6 text-center">
              <ShieldCheck size={30} className="text-brand-600" />
              <p className="text-sm text-slate-600">{consentements.isPending ? '…' : t('q14_robot_consent')}</p>
              <p className="text-xs text-slate-500">{t('ia_consent_txt')}</p>
              {erreur && <p role="alert" className="text-sm text-rose-700">{erreur}</p>}
              <button type="button" className="btn-lumina" disabled={accord.isPending || consentements.isPending} onClick={() => accord.mutate()}>{t('ia_consent_ok')}</button>
            </div>
          ) : (
            <>
              <div className="flex-1 space-y-3 overflow-y-auto bg-canvas/60 p-4">
                {messages.length === 0 && <p className="rounded-2xl bg-white p-3 text-sm text-slate-600 shadow-doux" dir="auto">{t('q14_robot_bonjour')}</p>}
                {messages.map((m) => (
                  <div key={m.id} className={`flex ${m.role === 'patiente' ? 'justify-end' : 'justify-start'}`}>
                    <p dir="auto" className={`max-w-[85%] whitespace-pre-wrap rounded-2xl px-3.5 py-2.5 text-sm ${m.role === 'patiente' ? 'bg-brand-600 text-white' : 'bg-white text-slate-800 shadow-doux'}`}>{m.contenu}</p>
                  </div>
                ))}
                {envoi.isPending && <p role="status" className="text-xs text-slate-500">{t('ia_reflechit')}</p>}
                <div ref={fin} />
              </div>
              {erreur && <p role="alert" className="border-t border-rose-100 bg-rose-50 px-4 py-2 text-xs text-rose-700">{erreur}</p>}
              <form className="space-y-2 border-t border-slate-100 p-3"
                onSubmit={(e) => { e.preventDefault(); if (texte.trim() && !envoi.isPending) { setErreur(''); envoi.mutate() } }}>
                <fieldset className="flex flex-wrap gap-1.5">
                  <legend className="sr-only">{t('ia_partager')}</legend>
                  {PARTAGES.map((p) => (
                    <label key={p} className={`cursor-pointer rounded-full px-2.5 py-1 text-xs font-medium ring-1 transition ${partage.includes(p) ? 'bg-brand-50 text-brand-700 ring-brand-300' : 'bg-white text-slate-500 ring-slate-200'}`}>
                      <input type="checkbox" className="sr-only" checked={partage.includes(p)} onChange={() => basculer(p)} />{t(`ia_partage_${p}`)}
                    </label>
                  ))}
                </fieldset>
                <div className="flex items-end gap-2">
                  <textarea rows={2} maxLength={2000} dir="auto" value={texte} placeholder={t('ia_placeholder')} aria-label={t('ia_placeholder')}
                    className="min-h-11 flex-1 resize-none rounded-xl border border-slate-200 bg-white px-3 py-2 text-sm outline-none focus:border-brand-400 focus:ring-4 focus:ring-brand-100"
                    onChange={(e) => setTexte(e.target.value)}
                    onKeyDown={(e) => { if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); e.currentTarget.form?.requestSubmit() } }} />
                  <button type="submit" className="btn-lumina !px-3" disabled={envoi.isPending || texte.trim() === ''} aria-label={t('ia_envoyer')}>
                    <Send size={16} className="rtl:-scale-x-100" />
                  </button>
                </div>
              </form>
            </>
          )}
        </section>
      )}

      <button type="button" onClick={() => setOuvert((o) => !o)} aria-expanded={ouvert}
        aria-label={ouvert ? t('q14_robot_fermer') : t('q14_robot_ouvrir')} title={t('q14_robot_titre')}
        className="group flex size-16 items-center justify-center rounded-full bg-white shadow-eleve ring-1 ring-brand-100 transition hover:scale-105 hover:ring-brand-300 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-brand-600">
        <Tete />
      </button>
    </div>
  )
}
