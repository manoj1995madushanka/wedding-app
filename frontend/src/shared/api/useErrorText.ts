import { useTranslation } from 'react-i18next'
import { ApiError } from './ApiError.ts'

/** Gives the text for any error, in the current language. A code without a text gets the general one. */
export function useErrorText() {
  const { t, i18n } = useTranslation('errors')
  return (error: unknown) => {
    const code = error instanceof ApiError ? error.code : 'UNKNOWN'
    return i18n.exists(code, { ns: 'errors' }) ? t(code as 'UNKNOWN') : t('UNKNOWN')
  }
}
