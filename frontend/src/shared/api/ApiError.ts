import type { components } from './schema.d.ts'

type Problem = components['schemas']['Problem']

/**
 * A call that did not succeed. `code` has a text in every `errors.json`.
 *
 * The backend sends most codes. Two are added here: `NETWORK_ERROR` when no answer came, with status 0, and `UNKNOWN`
 * when the answer was not in our error format.
 */
export class ApiError extends Error {
  override readonly name = 'ApiError'
  readonly status: number
  readonly code: string
  readonly errors: components['schemas']['InputError'][]
  /** The whole answer, for codes that carry more, such as the current record after `VERSION_CONFLICT`. */
  readonly problem: Problem

  constructor(problem: Problem, options?: ErrorOptions) {
    super(`${problem.status} ${problem.code}`, options)
    this.status = problem.status
    this.code = problem.code
    this.errors = problem.errors ?? []
    this.problem = problem
  }

  static async from(response: Response): Promise<ApiError> {
    const body: Partial<Problem> | null = await response.json().catch(() => null)
    return new ApiError({ ...body, status: response.status, code: body?.code ?? 'UNKNOWN' })
  }
}
