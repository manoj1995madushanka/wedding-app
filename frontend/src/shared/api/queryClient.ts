import { QueryClient } from '@tanstack/react-query'
import { ApiError } from './ApiError.ts'

export function createQueryClient() {
  return new QueryClient({
    defaultOptions: {
      queries: {
        retry: (failures, error) => failures < 2 && mayWorkNextTime(error),
        // Offline, the default waits silently. Try anyway, so the person is told, and load again once back online.
        networkMode: 'always',
        refetchOnReconnect: true,
      },
      mutations: { networkMode: 'always' },
    },
  })
}

/** Asking again helps when the network or server failed, not when the server understood and refused. */
function mayWorkNextTime(error: Error) {
  return error instanceof ApiError && (error.status === 0 || error.status >= 500)
}
