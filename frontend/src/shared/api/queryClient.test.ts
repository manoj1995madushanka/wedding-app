import { onlineManager } from '@tanstack/react-query'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { ApiError } from './ApiError.ts'
import { createQueryClient } from './queryClient.ts'

beforeEach(() => void vi.useFakeTimers())
afterEach(() => {
  vi.useRealTimers()
  onlineManager.setOnline(true)
})

describe('a failed read', () => {
  it.each([
    { status: 0, code: 'NETWORK_ERROR', calls: 3 },
    { status: 503, code: 'UNAVAILABLE', calls: 3 },
    { status: 404, code: 'NOT_FOUND', calls: 1 },
    { status: 429, code: 'TOO_MANY_REQUESTS', calls: 1 },
  ])('with status $status is sent $calls time(s)', async ({ calls, ...problem }) => {
    const read = vi.fn<() => Promise<never>>().mockRejectedValue(new ApiError(problem))

    const result = createQueryClient().fetchQuery({ queryKey: ['sample'], queryFn: read })
    await Promise.all([expect(result).rejects.toMatchObject({ code: problem.code }), vi.runAllTimersAsync()])

    expect(read).toHaveBeenCalledTimes(calls)
  })

  it('is reported when the device is offline, instead of waiting without a word', async () => {
    onlineManager.setOnline(false)
    const failed = vi.fn<(error: unknown) => void>()

    createQueryClient()
      .fetchQuery({
        queryKey: ['sample'],
        queryFn: () => Promise.reject(new ApiError({ status: 0, code: 'NETWORK_ERROR' })),
      })
      .catch(failed)
    await vi.runAllTimersAsync()

    expect(failed).toHaveBeenCalledWith(expect.objectContaining({ code: 'NETWORK_ERROR' }))
  })
})
