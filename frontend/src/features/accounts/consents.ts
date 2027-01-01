import { useTranslation } from 'react-i18next'
import texts from '../../i18n/en/consents.json'
import type { components } from '../../shared/api/schema.d.ts'

export type Purpose = components['schemas']['Consent']['purpose']

/** Everything a person can agree to, in the order on the screen. */
export const purposes = Object.keys(texts) as Purpose[]

const NEEDED: Purpose[] = ['TERMS', 'DATA_ABROAD']

/** Without these there is no account. */
export function isNeeded(purpose: Purpose) {
  return NEEDED.includes(purpose)
}

/** People agree to the newest text. The older ones stay in the file as proof of what others agreed to. */
function newestVersion(purpose: Purpose) {
  return Math.max(...Object.keys(texts[purpose]).map(Number))
}

/** The words beside each box, and what the backend records about them: which words, and in which language. */
export function useConsentTexts() {
  const { t, i18n } = useTranslation('consents')
  return {
    textOf: (purpose: Purpose) => t(`${purpose}.${newestVersion(purpose)}` as 'TERMS.1'),
    recordOf: (purpose: Purpose) => ({ textVersion: newestVersion(purpose), language: i18n.language }),
  }
}
