import { useQuery, useQueryClient } from '@tanstack/react-query'
import { Bell, LockKeyhole, ShieldCheck, UserRound, type LucideIcon } from 'lucide-react'
import { useTranslation } from 'react-i18next'
import { useSearchParams } from 'react-router-dom'
import { api, messageErreur } from '../../api/client'
import { Chargement, Erreur } from '../../components/Etats'
import Formulaire, { type Valeurs } from '../../components/Formulaire'
import PageHeader from '../../components/PageHeader'
import { Badge } from '../../components/Pastille'
import { carte } from '../../components/ui'
import { initiales } from '../../lib/format'
import PreferencesNotifications from '../notifications/PreferencesNotifications'
import Confidentialite from './Confidentialite'
import Securite from './Securite'

const LANGUES = { fr: 'Français', ar: 'العربية', ary: 'الدارجة' } as Record<string, string>
const FUSEAUX = ['Africa/Casablanca', 'Europe/Paris', 'Europe/Brussels', 'Europe/Madrid', 'UTC']
const ONGLETS: { id: string; Icone: LucideIcon }[] = [
  { id: 'profil', Icone: UserRound }, { id: 'confidentialite', Icone: ShieldCheck },
  { id: 'notifications', Icone: Bell }, { id: 'securite', Icone: LockKeyhole },
]
const CHAMPS_SUIVIS = ['prenom', 'nom', 'dateNaissance', 'telephone', 'ville', 'region']

export default function Parametres() {
  const { t, i18n } = useTranslation()
  const cache = useQueryClient()
  const [params, setParams] = useSearchParams()
  const onglet = ONGLETS.some((o) => o.id === params.get('onglet')) ? params.get('onglet')! : 'profil'
  const { data, error } = useQuery({ queryKey: ['profil'], queryFn: async () => (await api.get<Valeurs>('/profil')).data })
  if (error) return <Erreur message={messageErreur(error)} />
  if (!data) return <Chargement />

  const nom = [data.prenom, data.nom].filter(Boolean).join(' ')
  const remplis = CHAMPS_SUIVIS.filter((c) => data[c] != null && String(data[c]).trim() !== '').length
  const pourcent = Math.round((remplis / CHAMPS_SUIVIS.length) * 100)

  return (
    <>
      <PageHeader titre={t('m_parametres')} sousTitre={t('sous_param')} />
      <div className="w-full space-y-4">
        <section className={`${carte} anim-entree`}>
          <div className="flex items-center gap-4">
            <span className="flex size-16 shrink-0 items-center justify-center rounded-full bg-gradient-to-br from-brand-500 to-brand-700 text-xl font-bold text-white">
              {initiales(String(data.prenom ?? ''), String(data.nom ?? ''), String(data.email ?? ''))}
            </span>
            <div className="min-w-0">
              <p className="truncate text-lg font-semibold text-slate-900">{nom || String(data.email)}</p>
              <p className="truncate text-sm text-slate-500">{String(data.email)}</p>
            </div>
            <div className="ms-auto"><Badge ton="brand">{LANGUES[String(data.langue)] ?? String(data.langue)}</Badge></div>
          </div>
          <div className="mt-4">
            <div className="flex items-center justify-between text-xs text-slate-500"><span>{t('p10_profil_complet')}</span><span className="font-semibold text-slate-700">{pourcent} %</span></div>
            <div className="mt-1.5 h-2 overflow-hidden rounded-full bg-slate-100" role="progressbar" aria-valuenow={pourcent} aria-valuemin={0} aria-valuemax={100}>
              <div className="h-full rounded-full bg-gradient-to-r from-brand-400 to-brand-600 transition-all duration-700" style={{ width: `${pourcent}%` }} />
            </div>
          </div>
        </section>

        <div className="flex gap-1 overflow-x-auto rounded-2xl bg-slate-200/60 p-1" role="tablist">
          {ONGLETS.map(({ id, Icone }) => (
            <button key={id} type="button" role="tab" aria-selected={onglet === id} onClick={() => setParams({ onglet: id }, { replace: true })}
              className={`flex flex-1 items-center justify-center gap-2 whitespace-nowrap rounded-xl px-3 py-2 text-sm font-medium transition ${onglet === id ? 'bg-white text-slate-900 shadow-sm' : 'text-slate-600 hover:text-slate-900'}`}>
              <Icone size={16} />{t(`p10_o_${id}`)}
            </button>
          ))}
        </div>

        {onglet === 'profil' && (
          <section className={carte}>
            <h2 className="mb-5 font-semibold text-slate-900">{t('infos_perso')}</h2>
            <Formulaire
              initial={data}
              champs={[
                { nom: 'prenom', libelle: 'prenom', longueur: 100 },
                { nom: 'nom', libelle: 'nom', longueur: 100 },
                { nom: 'dateNaissance', libelle: 'naissance', type: 'date' },
                { nom: 'telephone', libelle: 'telephone', longueur: 30 },
                { nom: 'ville', libelle: 'ville', longueur: 100 },
                { nom: 'region', libelle: 'region', longueur: 100 },
                { nom: 'langue', libelle: 'langue', type: 'select', requis: true,
                  options: Object.entries(LANGUES).map(([valeur, texte]) => ({ valeur, texte })) },
                { nom: 'fuseauHoraire', libelle: 'p10_fuseau', type: 'select',
                  options: [...new Set([String(data.fuseauHoraire ?? 'Africa/Casablanca'), ...FUSEAUX])].map((v) => ({ valeur: v, texte: v })) },
              ]}
              envoyer={async (v) => {
                await api.put('/profil', v)
                await i18n.changeLanguage(String(v.langue))
                await cache.invalidateQueries()
              }}
            />
          </section>
        )}
        {onglet === 'confidentialite' && <Confidentialite />}
        {onglet === 'notifications' && <PreferencesNotifications />}
        {onglet === 'securite' && <Securite />}
      </div>
    </>
  )
}
