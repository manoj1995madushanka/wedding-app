import type { ReactNode } from 'react'
import { useTranslation } from 'react-i18next'

/** A page with its heading, which is also the name of the browser tab. */
export function Page({ title, children }: { title: string; children: ReactNode }) {
  const { t } = useTranslation()
  return (
    <>
      <title>{`${title} | ${t('productName')}`}</title>
      <h1 className="max-w-3xl text-3xl leading-snug font-semibold text-balance wrap-anywhere sm:text-5xl sm:leading-snug">
        {title}
      </h1>
      <div className="mt-4 flex max-w-2xl flex-col items-start gap-6 text-lg text-ink-soft">{children}</div>
    </>
  )
}
