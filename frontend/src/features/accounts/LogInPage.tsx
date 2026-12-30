import { useMutation } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { Link, Navigate } from 'react-router'
import { api } from '../../shared/api/client.ts'
import { fieldErrors } from '../../shared/api/fieldErrors.ts'
import type { components } from '../../shared/api/schema.d.ts'
import { linkButtonClass } from '../../shared/ui/button.ts'
import { Form } from '../../shared/ui/Form.tsx'
import { Page } from '../../shared/ui/Page.tsx'
import { TextField } from '../../shared/ui/TextField.tsx'
import { PasswordField } from './PasswordField.tsx'
import { useChangePerson, useMe } from './useMe.ts'

export function LogInPage() {
  const { t } = useTranslation('accounts')
  const { data: me } = useMe()
  const changePerson = useChangePerson()
  const logIn = useMutation({
    mutationFn: async (body: components['schemas']['Login']) => (await api.POST('/api/v1/auth/login', { body })).data!,
    onSuccess: changePerson,
  })
  const errorOf = fieldErrors(logIn.error, { phone: t('phone.invalid'), password: t('password.missing') })
  if (me) {
    return <Navigate to="/" replace />
  }
  return (
    <Page title={t('logIn.title')}>
      <Form
        submit={t('menu.logIn')}
        pending={logIn.isPending}
        error={logIn.error}
        onSubmit={(fields) => logIn.mutate({ phone: String(fields.get('phone')), password: String(fields.get('password')) })}
      >
        <TextField label={t('phone.label')} error={errorOf('phone')} name="phone" type="tel" autoComplete="username" />
        <PasswordField error={errorOf('password')} autoComplete="current-password" />
      </Form>
      <p>
        {t('logIn.noAccount')}{' '}
        <Link to="/sign-up" className={linkButtonClass}>
          {t('menu.signUp')}
        </Link>
      </p>
    </Page>
  )
}
