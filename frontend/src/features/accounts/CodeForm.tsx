import { useTranslation } from 'react-i18next'
import { fieldErrors } from '../../shared/api/fieldErrors.ts'
import { linkButtonClass } from '../../shared/ui/button.ts'
import { Form } from '../../shared/ui/Form.tsx'
import { TextField } from '../../shared/ui/TextField.tsx'

type Props = {
  phone: string
  /** While the typed code is checked. */
  pending: boolean
  /** While another code is sent. */
  sending: boolean
  sentAgain: boolean
  error: unknown
  onCode: (code: string) => void
  onNewCode: () => void
  onOtherNumber: () => void
}

/** Asks for the code from the SMS, and can send another one. */
export function CodeForm({ phone, pending, sending, sentAgain, error, onCode, onNewCode, onOtherNumber }: Props) {
  const { t } = useTranslation('accounts')
  const errorOf = fieldErrors(error, { code: t('code.invalid') })
  return (
    <>
      <p>{t('code.sent', { phone })}</p>
      <Form
        submit={t('code.check')}
        pending={pending}
        error={error}
        onSubmit={(fields) => onCode(String(fields.get('code')).replace(/\s/g, ''))} // some people type 123 456
      >
        <TextField
          label={t('code.label')}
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
        <p role="status">{sentAgain && t('code.sentAgain')}</p>
        <button type="button" className={linkButtonClass} onClick={onOtherNumber}>
          {t('code.otherNumber')}
        </button>
      </div>
    </>
  )
}
