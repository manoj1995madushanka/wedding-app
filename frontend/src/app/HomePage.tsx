import { useTranslation } from 'react-i18next'
import { LeavingPage } from '../features/accounts/LeavingPage.tsx'
import { useMe } from '../features/accounts/useMe.ts'
import { Page } from '../shared/ui/Page.tsx'

export function HomePage() {
  const { t } = useTranslation(['common', 'accounts'])
  const { data: me } = useMe()
  if (me?.deletionAt) {
    return <LeavingPage deletionAt={me.deletionAt} />
  }
  return (
    <Page title={me ? t('accounts:welcome', { name: me.displayName }) : t('home.title')}>
      <p>{t('home.text')}</p>
      <p>{t('home.notReady')}</p>
    </Page>
  )
}
