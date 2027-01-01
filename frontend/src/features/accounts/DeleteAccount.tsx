import { useMutation } from '@tanstack/react-query'
import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { api } from '../../shared/api/client.ts'
import { fieldErrors } from '../../shared/api/fieldErrors.ts'
import { linkButtonClass } from '../../shared/ui/button.ts'
import { focusOnContent } from '../../shared/ui/focusOnContent.ts'
import { Form } from '../../shared/ui/Form.tsx'
import { PasswordField } from './PasswordField.tsx'
import { useFocusOnNewStep } from './PhoneSteps.tsx'
import { useUpdateMe } from './useMe.ts'

/** "Delete my account" (ACC-11). Asks for the password, because somebody else may hold the phone. */
export function DeleteAccount() {
  const { t } = useTranslation('accounts')
  const [sure, setSure] = useState(false)
  const content = useFocusOnNewStep(sure ? 'password' : 'start')
  const updateMe = useUpdateMe()
  const remove = useMutation({
    mutationFn: async (password: string) => (await api.POST('/api/v1/me/deletion', { body: { password } })).data!,
    onSuccess: (me) => {
      updateMe(me) // from now on ForMembers shows the LeavingPage
      focusOnContent()
    },
  })
  const errorOf = fieldErrors(remove.error, { password: t('password.missing') })
  return (
    <div ref={content} className="flex w-full flex-col items-start gap-4">
      <p>{t('deletion.text')}</p>
      {sure ? (
        <Form
          submit={t('deletion.confirm')}
          pending={remove.isPending}
          error={remove.error}
          onSubmit={(fields) => remove.mutate(String(fields.get('password')))}
        >
          <PasswordField label={t('password.label')} error={errorOf('password')} autoComplete="current-password" />
        </Form>
      ) : (
        <button type="button" className={linkButtonClass} onClick={() => setSure(true)}>
          {t('deletion.start')}
        </button>
      )}
    </div>
  )
}
