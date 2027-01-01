import { useState } from 'react'
import { useTranslation } from 'react-i18next'
import { Checkbox } from '../../shared/ui/Checkbox.tsx'
import { TextField } from '../../shared/ui/TextField.tsx'

type Props = { label: string; hint?: string; error: string | undefined; autoComplete: 'new-password' | 'current-password' }

/** Can show what was typed, so nobody has to type a new password twice. */
export function PasswordField({ label, hint, error, autoComplete }: Props) {
  const { t } = useTranslation('accounts')
  const [shown, setShown] = useState(false)
  return (
    <div className="w-full">
      <TextField
        label={label}
        hint={hint}
        error={error}
        name="password"
        type={shown ? 'text' : 'password'}
        autoComplete={autoComplete}
        autoCapitalize="none"
        spellCheck={false}
      />
      <Checkbox label={t('password.show')} checked={shown} onChange={() => setShown(!shown)} />
    </div>
  )
}
