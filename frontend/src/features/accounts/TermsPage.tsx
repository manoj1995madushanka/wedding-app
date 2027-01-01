import { useTranslation } from 'react-i18next'
import { Page } from '../../shared/ui/Page.tsx'

const SECTIONS = ['account', 'saved', 'place', 'choice'] as const

/** What people agree to with the first box of the sign-up. Visitors can read it too. */
export function TermsPage() {
  const { t } = useTranslation('terms')
  return (
    <Page title={t('title')}>
      <p className="font-semibold text-ink">{t('draft')}</p>
      {SECTIONS.map((section) => (
        <section key={section}>
          <h2 className="text-xl font-semibold text-ink">{t(`${section}.title`)}</h2>
          <p>{t(`${section}.text`)}</p>
        </section>
      ))}
    </Page>
  )
}
