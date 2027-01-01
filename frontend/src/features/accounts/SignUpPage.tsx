import { useMutation } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { Link, Navigate } from 'react-router'
import { api } from '../../shared/api/client.ts'
import { fieldErrors } from '../../shared/api/fieldErrors.ts'
import type { components } from '../../shared/api/schema.d.ts'
import { linkButtonClass } from '../../shared/ui/button.ts'
import { Checkbox } from '../../shared/ui/Checkbox.tsx'
import { Form } from '../../shared/ui/Form.tsx'
import { TextField } from '../../shared/ui/TextField.tsx'
import { isNeeded, type Purpose, purposes, useConsentTexts } from './consents.ts'
import { LanguageChoice } from './LanguageChoice.tsx'
import { PasswordField } from './PasswordField.tsx'
import { type ConfirmedPhone, PhoneSteps } from './PhoneSteps.tsx'
import { TermsLink } from './TermsLink.tsx'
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
  const { t, i18n } = useTranslation('accounts')
  const { textOf, recordOf } = useConsentTexts()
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
    consents: t('consentMissing'),
  })
  /** The backend refuses the whole list. What was sent shows which box is meant. */
  function isMissing(purpose: Purpose) {
    const sent = register.variables?.consents.some((consent) => consent.purpose === purpose)
    return errorOf('consents') && isNeeded(purpose) && !sent
  }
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
          consents: (fields.getAll('consent') as Purpose[]).map((purpose) => ({ purpose, ...recordOf(purpose) })),
        })
      }
    >
      <TextField label={t('name.label')} error={errorOf('displayName')} name="displayName" autoComplete="name" />
      {/* Tells the browser to save the password together with the phone number. */}
      <input type="text" name="username" autoComplete="username" value={phone} readOnly hidden />
      <PasswordField label={t('password.label')} hint={t('password.hint')} error={errorOf('password')} autoComplete="new-password" />
      <LanguageChoice input={(language) => ({ defaultChecked: language === i18n.language })} />
      <Checkbox label={t('signUp.adult')} error={errorOf('adult')} name="adult" />
      <div className="flex flex-col items-start gap-4">
        {purposes.map((purpose) => (
          <Checkbox
            key={purpose}
            label={textOf(purpose)}
            error={isMissing(purpose) ? t('consentMissing') : undefined}
            name="consent"
            value={purpose}
          />
        ))}
        <TermsLink />
      </div>
    </Form>
  )
}
