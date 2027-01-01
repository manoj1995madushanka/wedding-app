import { useMutation } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { Link, Navigate } from 'react-router'
import { api } from '../../shared/api/client.ts'
import { fieldErrors } from '../../shared/api/fieldErrors.ts'
import type { components } from '../../shared/api/schema.d.ts'
import { linkButtonClass } from '../../shared/ui/button.ts'
import { Form } from '../../shared/ui/Form.tsx'
import { PasswordField } from './PasswordField.tsx'
import { type ConfirmedPhone, PhoneSteps } from './PhoneSteps.tsx'
import { useChangePerson, useMe } from './useMe.ts'

/** Phone number, then the code from the SMS, then a new password. */
export function ForgotPasswordPage() {
  const { t } = useTranslation('accounts')
  const { data: me } = useMe()
  if (me) {
    return <Navigate to="/" replace />
  }
  return (
    <PhoneSteps
      title={t('forgotPassword.title')}
      purpose="PASSWORD_RESET"
      footer={
        <Link to="/log-in" className={linkButtonClass}>
          {t('forgotPassword.back')}
        </Link>
      }
    >
      {(confirmed) => <NewPasswordStep {...confirmed} />}
    </PhoneSteps>
  )
}

function NewPasswordStep({ phone, code, onError }: ConfirmedPhone) {
  const { t } = useTranslation('accounts')
  const changePerson = useChangePerson()
  const reset = useMutation({
    mutationFn: async (body: components['schemas']['NewPassword']) =>
      (await api.POST('/api/v1/auth/password-reset', { body })).data!,
    onSuccess: changePerson,
    onError,
  })
  const errorOf = fieldErrors(reset.error, { newPassword: t('password.invalid') })
  return (
    <>
      <p>{t('forgotPassword.otherDevices')}</p>
      <Form
        submit={t('forgotPassword.save')}
        pending={reset.isPending}
        error={reset.error}
        onSubmit={(fields) => reset.mutate({ phone, code, newPassword: String(fields.get('password')) })}
      >
        {/* Tells the browser to save the password together with the phone number. */}
        <input type="text" name="username" autoComplete="username" value={phone} readOnly hidden />
        <PasswordField
          label={t('password.new')}
          hint={t('password.hint')}
          error={errorOf('newPassword')}
          autoComplete="new-password"
        />
      </Form>
    </>
  )
}
