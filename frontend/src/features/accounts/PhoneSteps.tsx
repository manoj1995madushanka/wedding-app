import { useMutation } from '@tanstack/react-query'
import { type ReactNode, useEffect, useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { ApiError } from '../../shared/api/ApiError.ts'
import { api } from '../../shared/api/client.ts'
import { fieldErrors } from '../../shared/api/fieldErrors.ts'
import type { components } from '../../shared/api/schema.d.ts'
import { Form } from '../../shared/ui/Form.tsx'
import { Page } from '../../shared/ui/Page.tsx'
import { TextField } from '../../shared/ui/TextField.tsx'
import { CodeForm } from './CodeForm.tsx'

const STEPS = ['phone', 'code', 'details'] as const

type Purpose = components['schemas']['NewCode']['purpose']

export type ConfirmedPhone = {
  phone: string
  code: string
  /** Call this when the last step failed. If the code became too old meanwhile, the person goes back to it. */
  onError: (error: unknown) => void
}

type Props = {
  title: string
  purpose: Purpose
  /** Shown below the first step. */
  footer: ReactNode
  /** The last step, once the phone number is confirmed. */
  children: (confirmed: ConfirmedPhone) => ReactNode
}

/** Phone number, then the code from the SMS, then a last step that is different for each purpose. */
export function PhoneSteps({ title, purpose, footer, children }: Props) {
  const { t } = useTranslation('accounts')
  const [step, setStep] = useState<(typeof STEPS)[number]>('phone')
  const [phone, setPhone] = useState('')
  const [code, setCode] = useState('')
  const [codeError, setCodeError] = useState<ApiError | null>(null)
  const content = useFocusOnNewStep(step)
  const current = STEPS.indexOf(step) + 1
  return (
    <div ref={content}>
      <Page title={title}>
        <div className="w-full max-w-md">
          <p className="text-base">{t('steps.step', { current, total: STEPS.length })}</p>
          <div aria-hidden className="mt-1 flex gap-1">
            {STEPS.map((name, index) => (
              <div key={name} className={`h-2 flex-1 rounded-full ${index < current ? 'bg-brand' : 'bg-line'}`} />
            ))}
          </div>
        </div>
        {step === 'phone' && (
          <>
            <PhoneStep
              purpose={purpose}
              phone={phone}
              onSent={(sentTo) => {
                setPhone(sentTo)
                setCodeError(null)
                setStep('code')
              }}
            />
            {footer}
          </>
        )}
        {step === 'code' && (
          <CodeStep
            purpose={purpose}
            phone={phone}
            firstError={codeError}
            onRight={(right) => {
              setCode(right)
              setStep('details')
            }}
            onOtherNumber={() => setStep('phone')}
          />
        )}
        {step === 'details' &&
          children({
            phone,
            code,
            onError: (error) => {
              if (error instanceof ApiError && error.code === 'CODE_NOT_VALID') {
                setCodeError(error)
                setStep('code')
              }
            },
          })}
      </Page>
    </div>
  )
}

/** The button that was pressed is gone, so the keyboard and screen readers go on at the first field of the new step. */
export function useFocusOnNewStep(step: string) {
  const content = useRef<HTMLDivElement>(null)
  const shown = useRef(step)
  useEffect(() => {
    if (shown.current !== step) {
      shown.current = step
      content.current?.querySelector<HTMLElement>('input:not([hidden])')?.focus()
    }
  }, [step])
  return content
}

function useSendCode(purpose: Purpose) {
  const { i18n } = useTranslation()
  return useMutation({
    mutationFn: (destination: string) =>
      api.POST('/api/v1/auth/codes', { body: { destination, purpose, language: i18n.language } }),
  })
}

function PhoneStep({ purpose, phone, onSent }: { purpose: Purpose; phone: string; onSent: (phone: string) => void }) {
  const { t } = useTranslation('accounts')
  const sendCode = useSendCode(purpose)
  const errorOf = fieldErrors(sendCode.error, { destination: t('phone.invalid') })
  return (
    <Form
      submit={t('steps.sendCode')}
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
  )
}

type CodeStepProps = {
  purpose: Purpose
  phone: string
  firstError: ApiError | null
  onRight: (code: string) => void
  onOtherNumber: () => void
}

function CodeStep({ purpose, phone, firstError, onRight, onOtherNumber }: CodeStepProps) {
  const sendCode = useSendCode(purpose)
  const checkCode = useMutation({
    mutationFn: (code: string) => api.POST('/api/v1/auth/codes/check', { body: { destination: phone, purpose, code } }),
  })
  const nothingTriedYet = checkCode.isIdle && sendCode.isIdle
  return (
    <CodeForm
      channel="sms"
      destination={phone}
      pending={checkCode.isPending}
      sending={sendCode.isPending}
      sentAgain={sendCode.isSuccess}
      error={checkCode.error ?? sendCode.error ?? (nothingTriedYet ? firstError : null)}
      onCode={(typed) => checkCode.mutate(typed, { onSuccess: () => onRight(typed) })}
      onNewCode={() => {
        checkCode.reset()
        sendCode.mutate(phone)
      }}
      onOther={onOtherNumber}
    />
  )
}
