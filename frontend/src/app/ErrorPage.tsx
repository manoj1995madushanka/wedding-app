import { useTranslation } from 'react-i18next'
import { useRouteError } from 'react-router'
import { useErrorText } from '../shared/api/useErrorText.ts'
import { buttonClass } from '../shared/ui/button.ts'
import { Page } from '../shared/ui/Page.tsx'

/** Replaces a page that failed. The header stays, so the person can go elsewhere. */
export function ErrorPage() {
  const { t } = useTranslation()
  const errorText = useErrorText()
  const error = useRouteError()
  return (
    <Page title={t('failure.title')}>
      <p role="alert">{errorText(error)}</p>
      <button type="button" className={buttonClass} onClick={() => window.location.reload()}>
        {t('failure.tryAgain')}
      </button>
    </Page>
  )
}
