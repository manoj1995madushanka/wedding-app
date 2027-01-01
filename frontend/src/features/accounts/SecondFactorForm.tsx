import { useMutation } from '@tanstack/react-query'
import { useTranslation } from 'react-i18next'
import { ApiError } from '../../shared/api/ApiError.ts'
import { api } from '../../shared/api/client.ts'
import { fieldErrors } from '../../shared/api/fieldErrors.ts'
import { Form } from '../../shared/ui/Form.tsx'
import { TextField } from '../../shared/ui/TextField.tsx'

/** An administrator call was refused, because the code of the app is missing or was entered too long ago. */
export function needsSecondFactor(error: unknown) {
  return error instanceof ApiError && error.code === 'SECOND_FACTOR_REQUIRED'
}

/** Asks an administrator for the code of their authenticator app (ACC-17). */
export function SecondFactorForm({ onConfirmed }: { onConfirmed: () => Promise<unknown> }) {
  const { t } = useTranslation('accounts')
  const confirm = useMutation({
    mutationFn: (code: string) => api.POST('/api/v1/admin/second-factor', { body: { code } }),
    onSuccess: onConfirmed,
  })
  const errorOf = fieldErrors(confirm.error, { code: t('secondFactor.invalid') })
  return (
    <>
      <p>{t('secondFactor.text')}</p>
      <Form
        submit={t('code.check')}
        pending={confirm.isPending}
        error={confirm.error}
        onSubmit={(fields) => confirm.mutate(String(fields.get('code')).replace(/\s/g, ''))} // apps show 123 456
      >
        <TextField
          label={t('secondFactor.label')}
          error={errorOf('code')}
          name="code"
          inputMode="numeric"
          autoComplete="one-time-code"
        />
      </Form>
      <p className="text-base">{t('secondFactor.lost')}</p>
    </>
  )
}
