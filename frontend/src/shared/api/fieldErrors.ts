import { ApiError } from './ApiError.ts'

/** Gives the text for a field that the backend refused. `texts` has one for each field, whatever is wrong with it. */
export function fieldErrors<Field extends string>(error: unknown, texts: Record<Field, string>) {
  const refused = error instanceof ApiError ? error.errors.map(({ field }) => field) : []
  return (field: Field) => (refused.includes(field) ? texts[field] : undefined)
}
