import type { ReactNode } from 'react'

export default function PageHeader({ titre, sousTitre, children }: { titre: string; sousTitre?: string; children?: ReactNode }) {
  return (
    <div className="bandeau mb-4 flex flex-wrap items-end justify-between gap-4 rounded-3xl px-5 py-6 sm:px-8 sm:py-8">
      <div className="relative z-10 max-w-2xl">
        <h1 className="text-4xl font-bold leading-[1.05] text-white sm:text-5xl">{titre}</h1>
        {sousTitre && <p className="mt-3 text-base leading-relaxed text-white/75 sm:text-lg">{sousTitre}</p>}
      </div>
      {children && <div className="relative z-10 flex flex-wrap items-center gap-3">{children}</div>}
    </div>
  )
}
