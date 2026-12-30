import { useEffect, useRef } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, Outlet, ScrollRestoration, useLocation } from 'react-router'
import { AccountMenu } from '../features/accounts/AccountMenu.tsx'
import { LanguageSwitcher } from './LanguageSwitcher.tsx'

export function Layout() {
  const { t } = useTranslation()
  const main = useFocusOnNewPage()
  return (
    <>
      <a
        href="#content"
        className="fixed top-2 left-2 z-10 -translate-y-20 rounded-lg bg-white px-4 py-3 font-semibold text-brand focus:translate-y-0"
      >
        {t('skipToContent')}
      </a>
      <header className="border-b border-line">
        <div className="mx-auto flex max-w-5xl flex-wrap items-center justify-between gap-x-6 gap-y-1 px-4 py-2">
          <Link to="/" className="flex min-h-11 items-center rounded-lg text-lg font-semibold text-brand">
            {t('productName')}
          </Link>
          <div className="flex flex-wrap items-center gap-x-6 gap-y-1">
            <LanguageSwitcher />
            <AccountMenu />
          </div>
        </div>
      </header>
      <main ref={main} id="content" tabIndex={-1} className="mx-auto max-w-5xl px-4 py-10 outline-none sm:py-20">
        <Outlet />
      </main>
      <ScrollRestoration />
    </>
  )
}

/** Moves the keyboard and screen readers to the new page, as a full page load would. */
function useFocusOnNewPage() {
  const main = useRef<HTMLElement>(null)
  const { pathname } = useLocation()
  const shown = useRef(pathname)
  useEffect(() => {
    if (shown.current !== pathname) {
      shown.current = pathname
      main.current?.focus({ preventScroll: true })
    }
  }, [pathname])
  return main
}
