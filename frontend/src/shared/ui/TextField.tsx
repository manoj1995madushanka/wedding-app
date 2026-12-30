import { type ComponentProps, useId } from 'react'

type Props = Omit<ComponentProps<'input'>, 'id' | 'className' | 'aria-invalid' | 'aria-describedby'> & {
  label: string
  hint?: string
  /** What is wrong with the text, if anything. */
  error?: string
}

export function TextField({ label, hint, error, ...input }: Props) {
  const id = useId()
  const described = [hint && `${id}-hint`, error && `${id}-error`].filter(Boolean).join(' ')
  return (
    <div className="w-full max-w-md">
      <label htmlFor={id} className="font-semibold text-ink">
        {label}
      </label>
      {hint && (
        <p id={`${id}-hint`} className="text-base">
          {hint}
        </p>
      )}
      <input
        {...input}
        id={id}
        aria-invalid={!!error}
        aria-describedby={described || undefined}
        className={`mt-2 min-h-12 w-full rounded-lg border bg-white px-3 text-ink ${error ? 'border-error' : 'border-ink-soft'}`}
      />
      <FieldError id={`${id}-error`} error={error} />
    </div>
  )
}

export function FieldError({ id, error }: { id: string; error: string | undefined }) {
  return (
    error && (
      <p id={id} className="mt-1 text-base font-semibold text-error">
        {error}
      </p>
    )
  )
}
