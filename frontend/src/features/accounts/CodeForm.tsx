import { useTranslation } from 'react-i18next'
import { fieldErrors } from '../../shared/api/fieldErrors.ts'
import { linkButtonClass } from '../../shared/ui/button.ts'
import { Form } from '../../shared/ui/Form.tsx'
import { TextField } from '../../shared/ui/TextField.tsx'

type Props = {
  channel: 'sms' | 'email'
  /** The phone number or email address to which the code was sent. */
  destination: string
  /** While the typed code is checked. */
  pending: boolean
  /** While another code is sent. */
  sending: boolean
  sentAgain: boolean
  error: unknown
  onCode: (code: string) => void
  onNewCode: () => void
  onOther: () => void
}

/** Asks for the code from the SMS or email, and can send another one. */
export function CodeForm({ channel, destination, pending, sending, sentAgain, error, onCode, onNewCode, onOther }: Props) {
  const { t } = useTranslation('accounts')
  const errorOf = fieldErrors(error, { code: t(`code.${channel}.invalid`) })
  return (
    <>
      <p className="wrap-anywhere">{t(`code.${channel}.sent`, { destination })}</p>
      <Form
        submit={t('code.check')}
        pending={pending}
        error={error}
        onSubmit={(fields) => onCode(String(fields.get('code')).replace(/\s/g, ''))} // some people type 123 456
      >
        <TextField
          label={t(`code.${channel}.label`)}
          error={errorOf('code')}
          name="code"
          inputMode="numeric"
          autoComplete="one-time-code"
        />
      </Form>
      <div className="flex flex-col items-start">
        <button
          type="button"
          aria-disabled={sending}
          className={linkButtonClass}
          onClick={() => {
            if (!sending) {
              onNewCode()
            }
          }}
        >
          {t('code.sendNew')}
        </button>
        <p role="status">{sentAgain && t(`code.${channel}.sentAgain`)}</p>
        <button type="button" className={linkButtonClass} onClick={onOther}>
          {t(`code.${channel}.other`)}
        </button>
      </div>
    </>
  )
}
