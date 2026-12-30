import { type ReactNode, useEffect, useRef } from 'react'
import { useErrorText } from '../api/useErrorText.ts'
import { buttonClass } from './button.ts'

type Props = {
  /** The text of the button that sends the form. */
  submit: string
  /** While true, sending again does nothing. */
  pending: boolean
  /** Why the last try failed, or null. */
  error: unknown
  onSubmit: (fields: FormData) => void
  children: ReactNode
}

/** Shows why sending failed, and moves to the first field that is wrong. The backend decides what is wrong. */
export function Form({ submit, pending, error, onSubmit, children }: Props) {
  const errorText = useErrorText()
  const form = useRef<HTMLFormElement>(null)
  useEffect(() => {
    if (error) {
      form.current?.querySelector<HTMLElement>('[aria-invalid=true]')?.focus()
    }
  }, [error])
  return (
    <form
      ref={form}
      noValidate // the browser would use its own language, not the chosen one
      onSubmit={(event) => {
        event.preventDefault()
        if (!pending) {
          onSubmit(new FormData(event.currentTarget))
        }
      }}
      className="flex w-full flex-col items-start gap-6"
    >
      {children}
      <div role="alert">{error ? <p className="font-semibold text-error">{errorText(error)}</p> : null}</div>
      <button type="submit" aria-disabled={pending} className={`${buttonClass} aria-disabled:opacity-60`}>
        {submit}
      </button>
    </form>
  )
}
