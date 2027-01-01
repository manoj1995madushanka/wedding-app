import { useQuery } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { api } from '../../shared/api/client.ts'
import { useErrorText } from '../../shared/api/useErrorText.ts'
import { SavedCheckbox } from '../../shared/ui/SavedCheckbox.tsx'

const KEY = ['emailSwitches']

/** One box for each kind of email. The app shows every notification, whatever is chosen here. */
export function EmailSwitches() {
  const { t } = useTranslation('notifications')
  const errorText = useErrorText()
  const switches = useQuery({ queryKey: KEY, queryFn: async () => (await api.GET('/api/v1/notifications/emails')).data! })
  if (!switches.data) {
    return switches.error && <p role="alert" className="font-semibold text-error">{errorText(switches.error)}</p>
  }
  return (
    <>
      <p>{t('emailsText')}</p>
      <ul>
        {switches.data.map(({ template, on }) => (
          <li key={template}>
            <SavedCheckbox
              label={t(`${template}.email`)}
              checked={on}
              save={(checked) =>
                api.PUT('/api/v1/notifications/emails/{template}', { params: { path: { template } }, body: { on: checked } })
              }
              queryKey={KEY}
            />
          </li>
        ))}
      </ul>
    </>
  )
}
