import { useTranslation } from 'react-i18next'
import { linkButtonClass } from '../../shared/ui/button.ts'

/** Opens beside the page, so that nobody loses what they typed. */
export function TermsLink() {
  const { t } = useTranslation('accounts')
  return (
    <a href="/terms" target="_blank" rel="noopener" className={linkButtonClass}>
      {t('readTerms')}
    </a>
  )
}
