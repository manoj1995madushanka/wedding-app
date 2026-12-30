import { useMutation } from '@tanstack/react-query'
import { type ReactNode, useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Link, Navigate } from 'react-router'
import { languages } from '../../i18n/i18n.ts'
import { ApiError } from '../../shared/api/ApiError.ts'
import { api } from '../../shared/api/client.ts'
import { fieldErrors } from '../../shared/api/fieldErrors.ts'
import type { components } from '../../shared/api/schema.d.ts'
import { linkButtonClass } from '../../shared/ui/button.ts'
import { Checkbox } from '../../shared/ui/Checkbox.tsx'
import { Form } from '../../shared/ui/Form.tsx'
import { Page } from '../../shared/ui/Page.tsx'
import { TextField } from '../../shared/ui/TextField.tsx'
import { PasswordField } from './PasswordField.tsx'
import { useChangePerson, useMe } from './useMe.ts'

const STEPS = ['phone', 'code', 'details'] as const

/** Phone number, then the code from the SMS, then the rest (docs/specs/01-accounts.md, screen 1). */
export function SignUpPage() {
  const { data: me } = useMe()
  const [step, setStep] = useState<(typeof STEPS)[number]>('phone')
  const [phone, setPhone] = useState('')
  const [code, setCode] = useState('')
  const [codeError, setCodeError] = useState<ApiError | null>(null)
  const content = useFocusOnNewStep(step)
  if (me) {
    return <Navigate to="/" replace />
  }
  return (
    <div ref={content}>
      {step === 'phone' && (
        <PhoneStep
          phone={phone}
          onSent={(sentTo) => {
            setPhone(sentTo)
            setCodeError(null)
            setStep('code')
          }}
        />
      )}
      {step === 'code' && (
        <CodeStep
          phone={phone}
          firstError={codeError}
          onRight={(right) => {
            setCode(right)
            setStep('details')
          }}
          onOtherNumber={() => setStep('phone')}
        />
      )}
      {step === 'details' && (
        <DetailsStep
          phone={phone}
          code={code}
          onCodeTooOld={(error) => {
            setCodeError(error)
            setStep('code')
          }}
        />
      )}
    </div>
  )
}

/** The button that was pressed is gone, so the keyboard and screen readers go on at the first field of the new step. */
function useFocusOnNewStep(step: string) {
  const content = useRef<HTMLDivElement>(null)
  const shown = useRef(step)
  useEffect(() => {
    if (shown.current !== step) {
      shown.current = step
      content.current?.querySelector('input')?.focus()
    }
  }, [step])
  return content
}

function StepPage({ step, children }: { step: (typeof STEPS)[number]; children: ReactNode }) {
  const { t } = useTranslation('accounts')
  const current = STEPS.indexOf(step) + 1
  return (
    <Page title={t('signUp.title')}>
      <div className="w-full max-w-md">
        <p className="text-base">{t('signUp.step', { current, total: STEPS.length })}</p>
        <div aria-hidden className="mt-1 flex gap-1">
          {STEPS.map((name, index) => (
            <div key={name} className={`h-2 flex-1 rounded-full ${index < current ? 'bg-brand' : 'bg-line'}`} />
          ))}
        </div>
      </div>
      {children}
    </Page>
  )
}

function useSendCode() {
  const { i18n } = useTranslation()
  return useMutation({
    mutationFn: (destination: string) =>
      api.POST('/api/v1/auth/codes', { body: { destination, purpose: 'SIGN_UP', language: i18n.language } }),
  })
}

function PhoneStep({ phone, onSent }: { phone: string; onSent: (phone: string) => void }) {
  const { t } = useTranslation('accounts')
  const sendCode = useSendCode()
  const errorOf = fieldErrors(sendCode.error, { destination: t('phone.invalid') })
  return (
    <StepPage step="phone">
      <Form
        submit={t('signUp.sendCode')}
        pending={sendCode.isPending}
        error={sendCode.error}
        onSubmit={(fields) => {
          const typed = String(fields.get('phone'))
          sendCode.mutate(typed, { onSuccess: () => onSent(typed) })
        }}
      >
        <TextField
          label={t('phone.label')}
          hint={t('phone.hint')}
          error={errorOf('destination')}
          name="phone"
          type="tel"
          autoComplete="tel"
          defaultValue={phone}
        />
      </Form>
      <p>
        {t('signUp.haveAccount')}{' '}
        <Link to="/log-in" className={linkButtonClass}>
          {t('menu.logIn')}
        </Link>
      </p>
    </StepPage>
  )
}

type CodeStepProps = {
  phone: string
  firstError: ApiError | null
  onRight: (code: string) => void
  onOtherNumber: () => void
}

function CodeStep({ phone, firstError, onRight, onOtherNumber }: CodeStepProps) {
  const { t } = useTranslation('accounts')
  const sendCode = useSendCode()
  const checkCode = useMutation({
    mutationFn: (code: string) =>
      api.POST('/api/v1/auth/codes/check', { body: { destination: phone, purpose: 'SIGN_UP', code } }),
  })
  const nothingTriedYet = checkCode.isIdle && sendCode.isIdle
  const error = checkCode.error ?? sendCode.error ?? (nothingTriedYet ? firstError : null)
  const errorOf = fieldErrors(error, { code: t('code.invalid') })
  return (
    <StepPage step="code">
      <p>{t('signUp.codeSent', { phone })}</p>
      <Form
        submit={t('signUp.checkCode')}
        pending={checkCode.isPending}
        error={error}
        onSubmit={(fields) => {
          const typed = String(fields.get('code')).replace(/\s/g, '') // some people type 123 456
          checkCode.mutate(typed, { onSuccess: () => onRight(typed) })
        }}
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
          aria-disabled={sendCode.isPending}
          className={linkButtonClass}
          onClick={() => {
            if (!sendCode.isPending) {
              checkCode.reset()
              sendCode.mutate(phone)
            }
          }}
        >
          {t('signUp.newCode')}
        </button>
        <p role="status">{sendCode.isSuccess && t('signUp.newCodeSent')}</p>
        <button type="button" className={linkButtonClass} onClick={onOtherNumber}>
          {t('signUp.otherNumber')}
        </button>
      </div>
    </StepPage>
  )
}

type DetailsStepProps = { phone: string; code: string; onCodeTooOld: (error: ApiError) => void }

function DetailsStep({ phone, code, onCodeTooOld }: DetailsStepProps) {
  const { t, i18n } = useTranslation(['accounts', 'common'])
  const changePerson = useChangePerson()
  const register = useMutation({
    mutationFn: async (body: components['schemas']['NewAccount']) =>
      (await api.POST('/api/v1/auth/register', { body })).data!,
    onSuccess: changePerson,
    onError: (error) => {
      if (error instanceof ApiError && error.code === 'CODE_NOT_VALID') {
        onCodeTooOld(error)
      }
    },
  })
  const errorOf = fieldErrors(register.error, {
    displayName: t('name.invalid'),
    password: t('password.invalid'),
    adult: t('adult.invalid'),
  })
  return (
    <StepPage step="details">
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
        <PasswordField hint={t('password.hint')} error={errorOf('password')} autoComplete="new-password" />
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
    </StepPage>
  )
}
