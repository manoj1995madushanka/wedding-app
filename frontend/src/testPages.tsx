import { QueryClientProvider } from '@tanstack/react-query'
import { render } from '@testing-library/react'
import { createMemoryRouter, RouterProvider } from 'react-router'
import { beforeEach, vi } from 'vitest'
import { routes } from './app/routes.tsx'
import { changeLanguage, startI18n } from './i18n/i18n.ts'
import { createQueryClient } from './shared/api/queryClient.ts'

type Answer = { status: number; body?: object }

const VISITOR: Answer = { status: 401, body: { code: 'UNAUTHORIZED' } }

const LOGINS = ['login', 'register', 'password-reset'].map((call) => `POST /api/v1/auth/${call}`)

/** Answers of the backend for tests, such as `'POST /api/v1/auth/login'`. Without one, a call gets a 404. */
export const backend = new Map<string, Answer>()

/** The body of every change that was sent, with its address. */
export const sent: { call: string; body: unknown }[] = []

beforeEach(async () => {
  backend.clear()
  backend.set('GET /api/v1/me', VISITOR)
  sent.length = 0
  vi.stubGlobal('fetch', async (request: Request) => {
    const call = `${request.method} ${new URL(request.url).pathname}`
    if (request.method !== 'GET') {
      const text = await request.text()
      sent.push({ call, body: text && JSON.parse(text) })
    }
    // The real server knows from now on who is logged in, and the pages ask it again.
    const login = LOGINS.includes(call) ? backend.get(call) : undefined
    if (login && login.status < 300) {
      backend.set('GET /api/v1/me', { ...login, status: 200 })
    }
    if (call === 'POST /api/v1/auth/logout') {
      backend.set('GET /api/v1/me', VISITOR)
    }
    const { status, body } = backend.get(call) ?? { status: 404, body: { code: 'NOT_FOUND' } }
    return body ? Response.json(body, { status }) : new Response(null, { status })
  })
  vi.spyOn(window, 'scrollTo').mockImplementation(() => {}) // jsdom cannot scroll
  await startI18n()
  await changeLanguage('en')
})

export function open(address: string, pages = routes) {
  const router = createMemoryRouter(pages, { initialEntries: [address] })
  render(
    <QueryClientProvider client={createQueryClient()}>
      <RouterProvider router={router} />
    </QueryClientProvider>,
  )
  return router
}
