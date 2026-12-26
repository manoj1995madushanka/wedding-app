import { useTranslation } from 'react-i18next'
import { Page } from './Page.tsx'

export function HomePage() {
  const { t } = useTranslation()
  return (
    <Page title={t('home.title')}>
      <p>{t('home.text')}</p>
      <p>{t('home.notReady')}</p>
    </Page>
  )
}
