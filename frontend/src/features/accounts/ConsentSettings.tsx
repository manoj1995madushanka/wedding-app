import { useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { api } from '../../shared/api/client.ts'
import { useErrorText } from '../../shared/api/useErrorText.ts'
import { formatTime } from '../../shared/formatTime.ts'
import { SavedCheckbox } from '../../shared/ui/SavedCheckbox.tsx'
import { isNeeded, type Purpose, purposes, useConsentTexts } from './consents.ts'

const KEY = ['consents']

/** What the person agreed to and when. What is not needed for the account can be withdrawn (ACC-8). */
export function ConsentSettings() {
  const { t } = useTranslation('accounts')
  const errorText = useErrorText()
  const { textOf, recordOf } = useConsentTexts()
  const consents = useQuery({ queryKey: KEY, queryFn: async () => (await api.GET('/api/v1/me/consents')).data! })
  if (!consents.data) {
    return consents.error && <p role="alert" className="font-semibold text-error">{errorText(consents.error)}</p>
  }

  function save(purpose: Purpose, given: boolean) {
    const params = { path: { purpose } }
    return given
      ? api.PUT('/api/v1/me/consents/{purpose}', { params, body: recordOf(purpose) })
      : api.DELETE('/api/v1/me/consents/{purpose}', { params })
  }

  return (
    <ul className="flex flex-col gap-4">
      {purposes.map((purpose) => {
        const given = consents.data.find((consent) => consent.purpose === purpose && !consent.withdrawnAt)
        return (
          <li key={purpose}>
            {given && isNeeded(purpose) ? (
              <p className="text-ink">{textOf(purpose)}</p>
            ) : (
              <SavedCheckbox
                label={textOf(purpose)}
                checked={!!given}
                save={(checked) => save(purpose, checked)}
                queryKey={KEY}
              />
            )}
            {given && (
              <p className="text-base">
                {t(isNeeded(purpose) ? 'settings.agreedNeeded' : 'settings.agreed', { time: formatTime(given.givenAt) })}
              </p>
            )}
          </li>
        )
      })}
    </ul>
  )
}
