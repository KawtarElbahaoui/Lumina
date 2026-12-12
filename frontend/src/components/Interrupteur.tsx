/** Interrupteur accessible (role="switch"). */
export default function Interrupteur({ actif, onChange, libelle, desactive = false }: {
  actif: boolean; onChange: (v: boolean) => void; libelle: string; desactive?: boolean
}) {
  return (
    <button type="button" role="switch" aria-checked={actif} aria-label={libelle} disabled={desactive} onClick={() => onChange(!actif)}
      className={`relative inline-flex h-7 w-12 shrink-0 items-center rounded-full transition-colors disabled:opacity-50 ${actif ? 'bg-brand-600' : 'bg-slate-300'}`}>
      <span className={`inline-block size-5 rounded-full bg-white shadow transition-transform ${actif ? 'translate-x-6 rtl:-translate-x-6' : 'translate-x-1 rtl:-translate-x-1'}`} />
    </button>
  )
}
