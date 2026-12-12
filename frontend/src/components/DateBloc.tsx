import { formatCourt, moisCourt, versDate } from '../lib/format'

/** Petit bloc "jour / mois" pour les rendez-vous et evenements. */
export default function DateBloc({ date, accent = false }: { date: string; accent?: boolean }) {
  const d = versDate(date)
  return (
    <div title={formatCourt(d)}
      className={`flex size-14 shrink-0 flex-col items-center justify-center rounded-2xl ${accent ? 'bg-brand-600 text-white' : 'bg-slate-100 text-slate-700'}`}>
      <span className="text-xl font-bold leading-none">{d.getDate()}</span>
      <span className="mt-0.5 text-[11px] font-medium uppercase tracking-wide opacity-80">{moisCourt(d)}</span>
    </div>
  )
}
