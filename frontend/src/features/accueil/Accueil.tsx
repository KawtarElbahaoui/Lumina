import {
  Activity, ArrowRight, Bell, CalendarDays, CheckCircle2, ClipboardCheck, FileText, Globe, HeartHandshake, HeartPulse,
  Lock, MapPin, Menu, Pill, Route as IconeParcours, ShieldCheck, Stethoscope, X, type LucideIcon,
} from 'lucide-react'
import { useEffect, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, Navigate } from 'react-router-dom'
import Logo from '../../components/Logo'
import { useAuth } from '../../hooks/useAuth'
import Reveal from './Reveal'

/** Photos d'origine (assets/accueil), au format naturel : elles defilent en fondu dans le cadre du hero. */
const images = Object.values(import.meta.glob('../../assets/accueil/*.{jpg,jpeg,png,webp,avif}', { eager: true, query: '?url', import: 'default' })) as string[]

function Diaporama() {
  const [i, setI] = useState(0)
  useEffect(() => {
    if (images.length < 2 || window.matchMedia('(prefers-reduced-motion: reduce)').matches) return
    const id = window.setInterval(() => setI((n) => (n + 1) % images.length), 5000)
    return () => window.clearInterval(id)
  }, [])
  return (
    <>
      {images.map((src, k) => (
        <img key={src} src={src} alt="" loading={k === 0 ? 'eager' : 'lazy'}
          className={`absolute inset-0 size-full object-cover object-[50%_30%] transition-opacity duration-[1400ms] ${k === i ? 'opacity-100' : 'opacity-0'}`} />
      ))}
    </>
  )
}

function Ruban({ className = '' }: { className?: string }) {
  return (
    <svg viewBox="0 0 64 80" aria-hidden="true" className={className} fill="none" stroke="currentColor" strokeWidth="7" strokeLinecap="round" strokeLinejoin="round">
      <path d="M32 8C20 8 14 18 18 30c4 12 20 22 28 42" />
      <path d="M32 8c12 0 18 10 14 22-4 12-20 22-28 42" />
    </svg>
  )
}

function Bouton({ vers, plein = false, children, className = '' }: { vers: string; plein?: boolean; children: React.ReactNode; className?: string }) {
  return (
    <Link to={vers}
      className={`inline-flex items-center justify-center gap-2 rounded-2xl px-6 py-3.5 text-sm font-semibold transition ${plein
        ? 'btn-lumina text-white' : 'border border-white/40 bg-white/10 text-white backdrop-blur hover:bg-white/20'} ${className}`}>
      {children}
    </Link>
  )
}

export default function Accueil() {
  const { t, i18n } = useTranslation()
  const { patiente, chargement } = useAuth()
  const [menu, setMenu] = useState(false)
  const [defile, setDefile] = useState(false)
  const arabe = i18n.language.startsWith('ar')

  useEffect(() => {
    const f = () => setDefile(window.scrollY > 12)
    f(); window.addEventListener('scroll', f, { passive: true })
    return () => window.removeEventListener('scroll', f)
  }, [])

  if (!chargement && patiente) return <Navigate to="/" replace />

  const liens = [['pourquoi', 'acc_nav_pourquoi'], ['comment', 'acc_nav_comment'], ['fonctions', 'acc_nav_fonctions'], ['confiance', 'acc_nav_confiance']] as const
  const phrases = ['acc_p1', 'acc_p2', 'acc_p3', 'acc_p4', 'acc_p5']
  const pourquoi: [LucideIcon, string][] = [[HeartHandshake, 'pq1'], [ShieldCheck, 'pq2'], [Lock, 'pq3']]
  const etapes: [LucideIcon, string][] = [[CheckCircle2, 'cm1'], [IconeParcours, 'cm2'], [Activity, 'cm3'], [ClipboardCheck, 'cm4']]
  const fonctions: [LucideIcon, string][] = [[HeartPulse, 'fn1'], [IconeParcours, 'fn2'], [Stethoscope, 'fn3'], [FileText, 'fn4'], [MapPin, 'fn5'], [Pill, 'fn6']]
  const langue = () => i18n.changeLanguage(arabe ? 'fr' : 'ar')

  return (
    <div className="min-h-screen bg-canvas text-ink">
      {/* ---------- Barre du haut ---------- */}
      <header className={`fixed inset-x-0 top-0 z-40 transition ${defile || menu ? 'bg-brand-900/95 shadow-eleve backdrop-blur' : 'bg-transparent'}`}>
        <div className="mx-auto flex max-w-7xl items-center justify-between gap-3 px-4 py-3 pt-[max(0.75rem,env(safe-area-inset-top))] sm:px-6">
          <a href="#haut" className="flex items-center gap-2.5 text-white"><Logo taille={34} /><span className="font-display text-xl font-semibold">Lumina</span></a>
          <nav aria-label="Sections" className="hidden items-center gap-7 text-sm font-medium text-white/80 lg:flex">
            {liens.map(([id, cle]) => <a key={id} href={`#${id}`} className="transition hover:text-white">{t(cle)}</a>)}
          </nav>
          <div className="flex items-center gap-2">
            <button type="button" onClick={langue} className="hidden items-center gap-1.5 rounded-xl px-3 py-2 text-sm font-medium text-white/80 transition hover:bg-white/10 hover:text-white sm:flex">
              <Globe size={16} />{t('acc_langue')}
            </button>
            <Link to="/connexion" className="hidden rounded-xl border border-white/30 px-4 py-2 text-sm font-semibold text-white transition hover:bg-white/10 sm:inline-block">{t('acc_connexion')}</Link>
            <Link to="/inscription" className="btn-lumina rounded-xl px-4 py-2 text-sm font-semibold text-white">{t('acc_inscription')}</Link>
            <button type="button" onClick={() => setMenu((m) => !m)} aria-label={t('acc_menu')} aria-expanded={menu} className="flex size-10 items-center justify-center rounded-xl text-white hover:bg-white/10 lg:hidden">
              {menu ? <X size={22} /> : <Menu size={22} />}
            </button>
          </div>
        </div>
        {menu && (
          <nav aria-label="Sections" className="border-t border-white/10 px-4 pb-4 pt-2 lg:hidden">
            {liens.map(([id, cle]) => <a key={id} href={`#${id}`} onClick={() => setMenu(false)} className="block rounded-xl px-3 py-3 text-sm font-medium text-white/90 hover:bg-white/10">{t(cle)}</a>)}
            <div className="mt-2 flex flex-wrap gap-2 sm:hidden">
              <Link to="/connexion" className="flex-1 rounded-xl border border-white/30 px-4 py-2.5 text-center text-sm font-semibold text-white">{t('acc_connexion')}</Link>
              <button type="button" onClick={langue} className="flex items-center gap-1.5 rounded-xl px-4 py-2.5 text-sm font-medium text-white/90"><Globe size={16} />{t('acc_langue')}</button>
            </div>
            <button type="button" onClick={langue} className="mt-1 hidden items-center gap-1.5 rounded-xl px-3 py-3 text-sm font-medium text-white/90 sm:flex lg:hidden"><Globe size={16} />{t('acc_langue')}</button>
          </nav>
        )}
      </header>

      {/* ---------- Hero ---------- */}
      <section id="haut" className="bandeau relative overflow-hidden pb-16 pt-28 sm:pb-24 sm:pt-32">
        <Ruban className="ruban-pulse pointer-events-none absolute -end-10 top-24 hidden h-[34rem] text-white/[0.07] md:block" />
        <div className="relative mx-auto grid max-w-7xl items-center gap-12 px-4 sm:px-6 lg:grid-cols-[1.05fr_1fr]">
          <div>
            <h1 className="font-display text-4xl font-semibold leading-[1.08] text-white sm:text-5xl lg:text-6xl">{t('acc_h1')}</h1>
            <p className="mt-5 max-w-xl text-base leading-relaxed text-white/80 sm:text-lg">{t('acc_sous')}</p>
            <div className="mt-8 flex flex-wrap gap-3">
              <Bouton vers="/inscription" plein>{t('acc_cta_inscription')}<ArrowRight size={18} className="rtl:rotate-180" /></Bouton>
              <Bouton vers="/connexion">{t('acc_cta_connexion')}</Bouton>
            </div>
            <ul className="mt-7 flex flex-wrap gap-x-6 gap-y-2 text-sm text-white/75">
              {['acc_rassure1', 'acc_rassure2'].map((c) => <li key={c} className="flex items-center gap-2"><ShieldCheck size={16} className="text-brand-300" />{t(c)}</li>)}
            </ul>
          </div>

          {/* images animees + cartes flottantes */}
          <div className="relative mx-auto w-full max-w-xl">
            <div className="relative aspect-[5/4] overflow-hidden rounded-[2rem] bg-brand-800 shadow-eleve ring-1 ring-white/20">
              <Diaporama />
              <div className="absolute inset-0 bg-gradient-to-t from-brand-900/50 via-transparent to-transparent" />
            </div>
            <div className="anim-flotte absolute -start-4 top-8 flex items-center gap-3 rounded-2xl bg-white p-3 pe-5 shadow-eleve sm:-start-8">
              <span className="flex size-10 items-center justify-center rounded-xl bg-brand-50 text-brand-600"><HeartPulse size={20} /></span>
              <span className="text-sm"><b className="block font-semibold text-ink">{t('acc_carte_symptome')}</b><span className="text-xs text-slate-500">{t('acc_carte_symptome_d')}</span></span>
            </div>
            <div className="anim-flotte-lent absolute -end-3 top-1/2 flex items-center gap-3 rounded-2xl bg-white p-3 pe-5 shadow-eleve sm:-end-8">
              <span className="flex size-10 items-center justify-center rounded-xl bg-brand-50 text-brand-600"><CalendarDays size={20} /></span>
              <span className="text-sm"><b className="block font-semibold text-ink">{t('acc_carte_rdv')}</b><span className="text-xs text-slate-500">{t('acc_carte_rdv_d')}</span></span>
            </div>
            <div className="anim-flotte absolute -bottom-5 start-8 flex items-center gap-3 rounded-2xl bg-white p-3 pe-5 shadow-eleve">
              <span className="flex size-10 items-center justify-center rounded-xl bg-brand-50 text-brand-600"><Bell size={20} /></span>
              <span className="text-sm"><b className="block font-semibold text-ink">{t('acc_carte_rappel')}</b><span className="text-xs text-slate-500">{t('acc_carte_rappel_d')}</span></span>
            </div>
          </div>
        </div>
      </section>

      {/* ---------- Bandeau de phrases qui defile ---------- */}
      <div aria-hidden="true" className="overflow-hidden bg-brand-500 py-4 text-white">
        <div className="defile">
          {[0, 1].map((copie) => (
            <ul key={copie} className="flex shrink-0 items-center">
              {phrases.map((p) => (
                <li key={p} className="flex items-center gap-6 pe-6 font-display text-lg font-medium sm:text-xl">
                  <span className="whitespace-nowrap">{t(p)}</span><Ruban className="h-6 shrink-0 text-white/70" />
                </li>
              ))}
            </ul>
          ))}
        </div>
      </div>

      {/* ---------- Pourquoi ---------- */}
      <section id="pourquoi" className="mx-auto max-w-7xl scroll-mt-20 px-4 py-16 sm:px-6 sm:py-24">
        <Reveal className="mx-auto max-w-2xl text-center">
          <h2 className="font-display text-3xl font-semibold text-ink sm:text-4xl">{t('acc_pq_titre')}</h2>
          <p className="mt-4 text-base leading-relaxed text-slate-600">{t('acc_pq_sous')}</p>
        </Reveal>
        <div className="mt-12 grid gap-4 md:grid-cols-3">
          {pourquoi.map(([Icone, k], n) => (
            <Reveal key={k} delai={n * 120} className="h-full">
              <article className="h-full rounded-3xl border border-slate-200 bg-white p-7 shadow-doux transition hover:-translate-y-1 hover:shadow-eleve">
                <span className="flex size-12 items-center justify-center rounded-2xl bg-brand-50 text-brand-600"><Icone size={24} /></span>
                <h3 className="mt-5 text-lg font-semibold text-ink">{t(`acc_${k}_t`)}</h3>
                <p className="mt-2 text-sm leading-relaxed text-slate-600">{t(`acc_${k}_d`)}</p>
              </article>
            </Reveal>
          ))}
        </div>
      </section>

      {/* ---------- Comment ca marche : bande sombre, 4 grandes etapes reliees par un chemin ---------- */}
      <section id="comment" className="bandeau relative scroll-mt-20 overflow-hidden py-16 sm:py-24">
        <Ruban className="pointer-events-none absolute -start-10 bottom-0 h-80 text-white/[0.05]" />
        <div className="relative mx-auto max-w-7xl px-4 sm:px-6">
          <Reveal className="text-center">
            <h2 className="font-display text-3xl font-semibold text-white sm:text-4xl">{t('acc_cm_titre')}</h2>
            <p className="mt-3 text-base text-white/70">{t('acc_cm_sous')}</p>
          </Reveal>
          <ol className="relative mt-14 grid gap-5 sm:grid-cols-2 lg:grid-cols-4">
            <svg aria-hidden="true" className="pointer-events-none absolute inset-x-[10%] top-[3.25rem] hidden h-2 w-[80%] lg:block" preserveAspectRatio="none" viewBox="0 0 100 2">
              <line x1="0" y1="1" x2="100" y2="1" stroke="rgba(255,255,255,.35)" strokeWidth="2" strokeDasharray="2 3" vectorEffect="non-scaling-stroke" />
            </svg>
            {etapes.map(([Icone, k], n) => (
              <Reveal key={k} delai={n * 130} className="h-full">
                <li className="group relative h-full overflow-hidden rounded-3xl bg-white/10 p-6 text-center ring-1 ring-white/15 backdrop-blur transition hover:-translate-y-1.5 hover:bg-white/15">
                  <span aria-hidden="true" className="absolute -end-2 -top-5 font-display text-8xl font-bold text-white/[0.07]">{n + 1}</span>
                  <span className="relative mx-auto flex size-16 items-center justify-center rounded-full bg-gradient-to-br from-brand-300 to-brand-600 text-white shadow-lg shadow-brand-500/40 ring-4 ring-white/10 transition group-hover:scale-110">
                    <Icone size={28} />
                  </span>
                  <h3 className="relative mt-5 text-lg font-semibold text-white">{t(`acc_${k}_t`)}</h3>
                  <p className="relative mt-1 text-sm text-white/70">{t(`acc_${k}_d`)}</p>
                </li>
              </Reveal>
            ))}
          </ol>
        </div>
      </section>

      {/* ---------- Fonctions : tuiles d'icones, une phrase chacune ---------- */}
      <section id="fonctions" className="mx-auto max-w-7xl scroll-mt-20 px-4 py-16 sm:px-6 sm:py-24">
        <Reveal className="text-center">
          <h2 className="font-display text-3xl font-semibold text-ink sm:text-4xl">{t('acc_fn_titre')}</h2>
          <p className="mt-3 text-base text-slate-600">{t('acc_fn_sous')}</p>
        </Reveal>
        <ul className="mt-12 grid grid-cols-2 gap-3 sm:gap-4 lg:grid-cols-3">
          {fonctions.map(([Icone, k], n) => (
            <Reveal key={k} delai={(n % 3) * 100} className="h-full">
              <li className="group relative flex h-full flex-col items-center overflow-hidden rounded-3xl border border-slate-200 bg-white p-5 text-center shadow-doux transition hover:-translate-y-1 hover:border-brand-300 hover:shadow-eleve sm:p-8">
                <span aria-hidden="true" className="absolute inset-x-0 top-0 h-1 origin-center scale-x-0 bg-gradient-to-r from-brand-300 via-brand-500 to-brand-300 transition group-hover:scale-x-100" />
                <span className="flex size-16 items-center justify-center rounded-2xl bg-gradient-to-br from-brand-50 to-brand-100 text-brand-600 transition duration-300 group-hover:rotate-6 group-hover:scale-110 group-hover:from-brand-400 group-hover:to-brand-600 group-hover:text-white sm:size-20">
                  <Icone size={32} />
                </span>
                <h3 className="mt-4 text-base font-semibold text-ink sm:text-lg">{t(`acc_${k}_t`)}</h3>
                <p className="mt-1 text-sm text-slate-500">{t(`acc_${k}_d`)}</p>
              </li>
            </Reveal>
          ))}
        </ul>
      </section>

      {/* ---------- Confiance ---------- */}
      <section id="confiance" className="scroll-mt-20 px-4 pb-16 sm:px-6 sm:pb-24">
        <Reveal>
          <div className="bandeau relative mx-auto grid max-w-7xl gap-8 overflow-hidden rounded-[2rem] p-8 sm:p-12 lg:grid-cols-[1fr_1.1fr] lg:items-center">
            <Ruban className="pointer-events-none absolute -end-6 -top-6 h-64 text-white/[0.07]" />
            <div className="relative">
              <h2 className="font-display text-3xl font-semibold text-white sm:text-4xl">{t('acc_cf_titre')}</h2>
              <p className="mt-4 max-w-md text-base leading-relaxed text-white/75">{t('acc_cf_sous')}</p>
            </div>
            <ul className="relative space-y-3">
              {['acc_cf1', 'acc_cf2', 'acc_cf3'].map((c) => (
                <li key={c} className="flex items-start gap-3 rounded-2xl bg-white/10 p-4 text-sm leading-relaxed text-white ring-1 ring-white/15 backdrop-blur">
                  <CheckCircle2 size={20} className="mt-0.5 shrink-0 text-brand-300" />{t(c)}
                </li>
              ))}
            </ul>
          </div>
        </Reveal>
      </section>

      {/* ---------- Appel final ---------- */}
      <section className="px-4 pb-16 sm:px-6 sm:pb-24">
        <Reveal className="mx-auto max-w-3xl text-center">
          <Ruban className="ruban-pulse mx-auto h-16 text-brand-500" />
          <h2 className="mt-5 font-display text-3xl font-semibold text-ink sm:text-4xl">{t('acc_fin_titre')}</h2>
          <p className="mt-3 text-base text-slate-600">{t('acc_fin_sous')}</p>
          <div className="mt-8 flex flex-wrap justify-center gap-3">
            <Link to="/inscription" className="btn-lumina inline-flex items-center gap-2 rounded-2xl px-7 py-3.5 text-sm font-semibold text-white">{t('acc_cta_inscription')}<ArrowRight size={18} className="rtl:rotate-180" /></Link>
            <Link to="/connexion" className="inline-flex items-center rounded-2xl border border-slate-300 bg-white px-7 py-3.5 text-sm font-semibold text-ink transition hover:border-brand-400 hover:text-brand-700">{t('acc_connexion')}</Link>
          </div>
        </Reveal>
      </section>

      {/* ---------- Pied de page ---------- */}
      <footer className="bg-brand-900 text-white/75">
        <div className="mx-auto grid max-w-7xl gap-10 px-4 py-12 sm:px-6 md:grid-cols-[1.4fr_1fr_1fr]">
          <div>
            <div className="flex items-center gap-2.5 text-white"><Logo taille={34} /><span className="font-display text-xl font-semibold">Lumina</span></div>
            <p className="mt-4 max-w-sm text-sm leading-relaxed">{t('acc_pied_phrase')}</p>
            <p className="mt-4 flex items-center gap-2 text-sm font-medium text-brand-300"><Ruban className="h-5" />{t('acc_pied_ruban')}</p>
          </div>
          <nav aria-label={t('acc_pied_nav')}>
            <h3 className="text-sm font-semibold text-white">{t('acc_pied_nav')}</h3>
            <ul className="mt-4 space-y-2.5 text-sm">
              {liens.map(([id, cle]) => <li key={id}><a href={`#${id}`} className="transition hover:text-white">{t(cle)}</a></li>)}
            </ul>
          </nav>
          <nav aria-label={t('acc_pied_acces')}>
            <h3 className="text-sm font-semibold text-white">{t('acc_pied_acces')}</h3>
            <ul className="mt-4 space-y-2.5 text-sm">
              <li><Link to="/connexion" className="transition hover:text-white">{t('acc_connexion')}</Link></li>
              <li><Link to="/inscription" className="transition hover:text-white">{t('acc_inscription')}</Link></li>
              <li><button type="button" onClick={langue} className="transition hover:text-white">{t('acc_langue')}</button></li>
            </ul>
          </nav>
        </div>
        <div className="border-t border-white/10">
          <div className="mx-auto flex max-w-7xl flex-col gap-2 px-4 py-5 text-xs sm:px-6 md:flex-row md:items-center md:justify-between">
            <p>{t('acc_pied_avert')}</p>
            <p className="shrink-0">{t('acc_pied_droits', { annee: new Date().getFullYear() })}</p>
          </div>
        </div>
      </footer>
    </div>
  )
}
