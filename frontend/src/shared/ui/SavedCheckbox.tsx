import { useMutation, useQueryClient } from '@tanstack/react-query'
import { useErrorText } from '../api/useErrorText.ts'
import { Checkbox } from './Checkbox.tsx'

type Props = {
  label: string
  /** What the server last said. */
  checked: boolean
  save: (checked: boolean) => Promise<unknown>
  /** Everything that is out of date after saving. */
  queryKey: string[]
}

/** Saves at once, without a button. If that fails, it goes back and says why. */
export function SavedCheckbox({ label, checked, save, queryKey }: Props) {
  const errorText = useErrorText()
  const queries = useQueryClient()
  const change = useMutation({
    mutationFn: save,
    onSuccess: () => queries.invalidateQueries({ queryKey }), // waits for the new answer, so the box does not flicker
  })
  return (
    <Checkbox
      label={label}
      checked={change.isPending ? change.variables : checked}
      error={change.error ? errorText(change.error) : undefined}
      onChange={(event) => {
        if (!change.isPending) {
          change.mutate(event.target.checked)
        }
      }}
    />
  )
}
