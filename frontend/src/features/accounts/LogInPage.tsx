import { useMutation } from '@tanstack/react-query'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, Navigate } from 'react-router'
import { ApiError } from '../../shared/api/ApiError.ts'
import { api } from '../../shared/api/client.ts'
import { fieldErrors } from '../../shared/api/fieldErrors.ts'
import type { components } from '../../shared/api/schema.d.ts'
import { linkButtonClass } from '../../shared/ui/button.ts'
import { Form } from '../../shared/ui/Form.tsx'
import { Page } from '../../shared/ui/Page.tsx'
import { TextField } from '../../shared/ui/TextField.tsx'
import { CodeForm } from './CodeForm.tsx'
import { PasswordField } from './PasswordField.tsx'
import { useFocusOnNewStep } from './PhoneSteps.tsx'
import { useChangePerson, useMe } from './useMe.ts'

type Login = components['schemas']['Login']

/** Phone number and password, and on a new device also the code from an SMS. */
export function LogInPage() {
  const { data: me } = useMe()
  const [phone, setPhone] = useState('')
  const [waiting, setWaiting] = useState<Login | null>(null)
  const content = useFocusOnNewStep(waiting ? 'code' : 'password')
  if (me) {
    return <Navigate to="/" replace />
  }
  return (
    <div ref={content}>
      {waiting ? (
        <NewDeviceStep login={waiting} onOtherNumber={() => setWaiting(null)} />
      ) : (
        <PasswordStep
          phone={phone}
          onCodeSent={(login) => {
            setPhone(login.phone)
            setWaiting(login)
          }}
        />
      )}
    </div>
  )
}

function useLogIn() {
  const changePerson = useChangePerson()
  return useMutation({
    mutationFn: async (body: Login) => (await api.POST('/api/v1/auth/login', { body })).data!,
    onSuccess: changePerson,
  })
}

/** The password was right, and the server sent a code because it does not know this device. */
function codeWasSent(error: unknown) {
  return error instanceof ApiError && error.code === 'CODE_REQUIRED'
}

function PasswordStep({ phone, onCodeSent }: { phone: string; onCodeSent: (login: Login) => void }) {
  const { t } = useTranslation('accounts')
  const logIn = useLogIn()
  const errorOf = fieldErrors(logIn.error, { phone: t('phone.invalid'), password: t('password.missing') })
  return (
    <Page title={t('logIn.title')}>
      <Form
        submit={t('menu.logIn')}
        pending={logIn.isPending}
        error={codeWasSent(logIn.error) ? null : logIn.error}
        onSubmit={(fields) => {
          const login = { phone: String(fields.get('phone')), password: String(fields.get('password')) }
          logIn.mutate(login, { onError: (error) => codeWasSent(error) && onCodeSent(login) })
        }}
      >
        <TextField
          label={t('phone.label')}
          error={errorOf('phone')}
          name="phone"
          type="tel"
          autoComplete="username"
          defaultValue={phone}
        />
        <PasswordField label={t('password.label')} error={errorOf('password')} autoComplete="current-password" />
      </Form>
      <div>
        <Link to="/forgot-password" className={linkButtonClass}>
          {t('logIn.forgotPassword')}
        </Link>
        <p>
          {t('logIn.noAccount')}{' '}
          <Link to="/sign-up" className={linkButtonClass}>
            {t('menu.signUp')}
          </Link>
        </p>
      </div>
    </Page>
  )
}

function NewDeviceStep({ login, onOtherNumber }: { login: Login; onOtherNumber: () => void }) {
  const { t } = useTranslation('accounts')
  const logIn = useLogIn()
  const sendAgain = useLogIn() // without a code, the login sends another one
  return (
    <Page title={t('newDevice.title')}>
      <p>{t('newDevice.why')}</p>
      <CodeForm
        channel="sms"
        destination={login.phone}
        pending={logIn.isPending}
        sending={sendAgain.isPending}
        sentAgain={codeWasSent(sendAgain.error)}
        error={logIn.error ?? (codeWasSent(sendAgain.error) ? null : sendAgain.error)}
        onCode={(code) => logIn.mutate({ ...login, code })}
        onNewCode={() => {
          logIn.reset()
          sendAgain.mutate(login)
        }}
        onOther={onOtherNumber}
      />
    </Page>
  )
}
