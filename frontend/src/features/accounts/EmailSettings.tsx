import { useMutation } from '@tanstack/react-query'
import { useRef, useState } from 'react'
import { useTranslation } from 'react-i18next'
import { api } from '../../shared/api/client.ts'
import { fieldErrors } from '../../shared/api/fieldErrors.ts'
import { useErrorText } from '../../shared/api/useErrorText.ts'
import { linkButtonClass } from '../../shared/ui/button.ts'
import { Form } from '../../shared/ui/Form.tsx'
import { TextField } from '../../shared/ui/TextField.tsx'
import { CodeForm } from './CodeForm.tsx'
import { useFocusOnNewStep } from './PhoneSteps.tsx'
import { type Me, useUpdateMe } from './useMe.ts'

/** Adds, changes or removes the email address. A new one is saved only after a code that was sent there (ACC-15). */
export function EmailSettings({ me }: { me: Me }) {
  const { t } = useTranslation('accounts')
  const updateMe = useUpdateMe()
  const [step, setStep] = useState<'start' | 'address' | 'code'>('start')
  const [saved, setSaved] = useState(me.email) // changes together with the step, and useMe a moment later
  const [email, setEmail] = useState('')
  const [done, setDone] = useState<'saved' | 'removed' | null>(null)
  const content = useFocusOnNewStep(step)
  const status = useRef<HTMLParagraphElement>(null)

  function finish(newMe: Me, what: 'saved' | 'removed') {
    updateMe(newMe)
    setSaved(newMe.email)
    setDone(what)
    setStep('start')
    status.current?.focus() // the button that was pressed goes away
  }

  return (
    <div ref={content} className="flex w-full flex-col items-start gap-4">
      <p ref={status} role="status" tabIndex={-1} className="outline-none">
        {done && step === 'start' && t(`email.${done}`)}
      </p>
      {step === 'start' && saved && (
        <SavedEmail email={saved} onChange={() => setStep('address')} onRemoved={(newMe) => finish(newMe, 'removed')} />
      )}
      {(step === 'address' || (step === 'start' && !saved)) && (
        <AddressForm
          email={email}
          onSent={(sentTo) => {
            setEmail(sentTo)
            setStep('code')
          }}
        />
      )}
      {step === 'code' && (
        <ConfirmEmail email={email} onSaved={(newMe) => finish(newMe, 'saved')} onOtherAddress={() => setStep('address')} />
      )}
    </div>
  )
}

function useSendCode() {
  return useMutation({ mutationFn: (email: string) => api.POST('/api/v1/me/email/code', { body: { email } }) })
}

type SavedEmailProps = { email: string; onChange: () => void; onRemoved: (me: Me) => void }

function SavedEmail({ email, onChange, onRemoved }: SavedEmailProps) {
  const { t } = useTranslation('accounts')
  const errorText = useErrorText()
  const remove = useMutation({
    mutationFn: async () => (await api.DELETE('/api/v1/me/email')).data!,
    onSuccess: onRemoved,
  })
  return (
    <div>
      <p className="wrap-anywhere font-semibold text-ink">{email}</p>
      <div className="flex flex-wrap gap-x-6">
        <button type="button" className={linkButtonClass} onClick={onChange}>
          {t('email.change')}
        </button>
        <button
          type="button"
          aria-disabled={remove.isPending}
          className={linkButtonClass}
          onClick={() => {
            if (!remove.isPending) {
              remove.mutate()
            }
          }}
        >
          {t('email.remove')}
        </button>
      </div>
      <div role="alert">{remove.error && <p className="font-semibold text-error">{errorText(remove.error)}</p>}</div>
    </div>
  )
}

function AddressForm({ email, onSent }: { email: string; onSent: (email: string) => void }) {
  const { t } = useTranslation('accounts')
  const sendCode = useSendCode()
  const errorOf = fieldErrors(sendCode.error, { email: t('email.invalid') })
  return (
    <Form
      submit={t('steps.sendCode')}
      pending={sendCode.isPending}
      error={sendCode.error}
      onSubmit={(fields) => {
        const typed = String(fields.get('email'))
        sendCode.mutate(typed, { onSuccess: () => onSent(typed) })
      }}
    >
      <TextField
        label={t('email.label')}
        hint={t('email.hint')}
        error={errorOf('email')}
        name="email"
        type="email"
        autoComplete="email"
        defaultValue={email}
      />
    </Form>
  )
}

type ConfirmEmailProps = { email: string; onSaved: (me: Me) => void; onOtherAddress: () => void }

function ConfirmEmail({ email, onSaved, onOtherAddress }: ConfirmEmailProps) {
  const sendCode = useSendCode()
  const confirm = useMutation({
    mutationFn: async (code: string) => (await api.PUT('/api/v1/me/email', { body: { email, code } })).data!,
    onSuccess: onSaved,
  })
  return (
    <CodeForm
      channel="email"
      destination={email}
      pending={confirm.isPending}
      sending={sendCode.isPending}
      sentAgain={sendCode.isSuccess}
      error={confirm.error ?? sendCode.error}
      onCode={(code) => confirm.mutate(code)}
      onNewCode={() => {
        confirm.reset()
        sendCode.mutate(email)
      }}
      onOther={onOtherAddress}
    />
  )
}
