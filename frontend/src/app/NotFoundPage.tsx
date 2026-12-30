import { useTranslation } from 'react-i18next'
import { Link } from 'react-router'
import { buttonClass } from '../shared/ui/button.ts'
import { Page } from '../shared/ui/Page.tsx'

export function NotFoundPage() {
  const { t } = useTranslation()
  return (
    <Page title={t('notFound.title')}>
      <p>{t('notFound.text')}</p>
      <Link to="/" className={buttonClass}>
        {t('notFound.goHome')}
      </Link>
    </Page>
  )
}
