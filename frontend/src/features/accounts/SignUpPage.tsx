import { useMutation } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { Link, Navigate } from 'react-router'
import { languages } from '../../i18n/i18n.ts'
import { api } from '../../shared/api/client.ts'
import { fieldErrors } from '../../shared/api/fieldErrors.ts'
import type { components } from '../../shared/api/schema.d.ts'
import { linkButtonClass } from '../../shared/ui/button.ts'
import { Checkbox } from '../../shared/ui/Checkbox.tsx'
import { Form } from '../../shared/ui/Form.tsx'
import { TextField } from '../../shared/ui/TextField.tsx'
import { PasswordField } from './PasswordField.tsx'
import { type ConfirmedPhone, PhoneSteps } from './PhoneSteps.tsx'
import { useChangePerson, useMe } from './useMe.ts'

/** Phone number, then the code from the SMS, then the rest (docs/specs/01-accounts.md, screen 1). */
export function SignUpPage() {
  const { t } = useTranslation('accounts')
  const { data: me } = useMe()
  if (me) {
    return <Navigate to="/" replace />
  }
  return (
    <PhoneSteps
      title={t('signUp.title')}
      purpose="SIGN_UP"
      footer={
        <p>
          {t('signUp.haveAccount')}{' '}
          <Link to="/log-in" className={linkButtonClass}>
            {t('menu.logIn')}
          </Link>
        </p>
      }
    >
      {(confirmed) => <DetailsStep {...confirmed} />}
    </PhoneSteps>
  )
}

function DetailsStep({ phone, code, onError }: ConfirmedPhone) {
  const { t, i18n } = useTranslation(['accounts', 'common'])
  const changePerson = useChangePerson()
  const register = useMutation({
    mutationFn: async (body: components['schemas']['NewAccount']) =>
      (await api.POST('/api/v1/auth/register', { body })).data!,
    onSuccess: changePerson,
    onError,
  })
  const errorOf = fieldErrors(register.error, {
    displayName: t('name.invalid'),
    password: t('password.invalid'),
    adult: t('adult.invalid'),
  })
  return (
    <Form
      submit={t('signUp.create')}
      pending={register.isPending}
      error={register.error}
      onSubmit={(fields) =>
        register.mutate({
          phone,
          code,
          displayName: String(fields.get('displayName')),
          password: String(fields.get('password')),
          language: String(fields.get('language')),
          adult: fields.has('adult'),
        })
      }
    >
      <TextField label={t('name.label')} error={errorOf('displayName')} name="displayName" autoComplete="name" />
      {/* Tells the browser to save the password together with the phone number. */}
      <input type="text" name="username" autoComplete="username" value={phone} readOnly hidden />
      <PasswordField label={t('password.label')} hint={t('password.hint')} error={errorOf('password')} autoComplete="new-password" />
      <fieldset>
        <legend className="font-semibold text-ink">{t('signUp.messageLanguage')}</legend>
        <div className="flex flex-wrap gap-x-6">
          {languages.map((language) => (
            <label key={language} lang={language} className="flex min-h-11 items-center gap-3 font-system text-ink">
              <input
                type="radio"
                name="language"
                value={language}
                defaultChecked={language === i18n.language}
                className="size-6 accent-brand"
              />
              {t('common:languageName', { lng: language })}
            </label>
          ))}
        </div>
      </fieldset>
      <Checkbox label={t('signUp.adult')} error={errorOf('adult')} name="adult" />
    </Form>
  )
}
