import { useQuery, useQueryClient } from '@tanstack/react-query'
import { ApiError } from '../../shared/api/ApiError.ts'
import { api } from '../../shared/api/client.ts'
import type { components } from '../../shared/api/schema.d.ts'

export type Me = components['schemas']['Me']

const KEY = ['me']

/** The person who is logged in. The data is null for a visitor, and undefined while nobody knows yet. */
export function useMe() {
  return useQuery({
    queryKey: KEY,
    queryFn: async () => {
      try {
        return (await api.GET('/api/v1/me')).data ?? null
      } catch (error) {
        if (error instanceof ApiError && error.status === 401) {
          return null
        }
        throw error
      }
    },
  })
}

/** Shows a change that the person made to their own account. */
export function useUpdateMe() {
  const queries = useQueryClient()
  return (me: Me) => {
    queries.setQueryData(KEY, me)
  }
}

/** Call this after a login or logout. It forgets everything that the person before was allowed to see. */
export function useChangePerson() {
  const queries = useQueryClient()
  return (me: Me | null) => {
    queries.removeQueries({ predicate: (query) => query.queryKey[0] !== KEY[0] })
    queries.setQueryData(KEY, me)
  }
}
