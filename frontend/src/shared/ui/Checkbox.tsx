import { type ComponentProps, useId } from 'react'
import { FieldError } from './TextField.tsx'

type Props = Omit<ComponentProps<'input'>, 'id' | 'type' | 'className' | 'aria-invalid' | 'aria-describedby'> & {
  label: string
  error?: string
}

export function Checkbox({ label, error, ...input }: Props) {
  const id = useId()
  return (
    <div>
      <label className="flex min-h-11 items-center gap-3 text-ink">
        <input
          {...input}
          type="checkbox"
          aria-invalid={!!error}
          aria-describedby={error ? `${id}-error` : undefined}
          className="size-6 shrink-0 accent-brand"
        />
        {label}
      </label>
      <FieldError id={`${id}-error`} error={error} />
    </div>
  )
}
