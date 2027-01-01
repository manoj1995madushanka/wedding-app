import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, expect, it } from 'vitest'
import { backend, open } from '../../testPages.tsx'

const me = { id: '0197f3a2-6c1e-7b3a-9d52-1f0e8a7c4b21', phone: '+94771234567', displayName: 'Nimali', language: 'en', roles: [] }
const message = (id: string, createdAt: string) => ({ id, template: 'NEW_ACCESS_REQUEST', values: {}, createdAt })
const answer = (items: object[], nextCursor: string | null = null) => ({ status: 200, body: { items, nextCursor } })

beforeEach(() => {
  backend.set('GET /api/v1/me', { status: 200, body: me })
})

it('shows what happened and when, in Sri Lankan time', async () => {
  backend.set('GET /api/v1/notifications', answer([message('a', '2026-12-30T20:00:00Z')]))
  open('/')

  await userEvent.click(await screen.findByRole('link', { name: 'Notifications' }))

  expect(await screen.findByRole('listitem')).toHaveTextContent(/You have a new request.*2026-12-31 01:30/)
  expect(screen.queryByRole('button', { name: 'Show more' })).not.toBeInTheDocument()
})

it('shows more, and goes on at the first new one', async () => {
  backend.set('GET /api/v1/notifications', answer([message('a', '2026-12-30T20:00:00Z'), message('b', '2026-12-30T19:00:00Z')], 'c'))
  open('/notifications')
  const more = await screen.findByRole('button', { name: 'Show more' })

  backend.set('GET /api/v1/notifications', answer([message('c', '2026-12-30T18:00:00Z')]))
  await userEvent.click(more)

  await waitFor(() => expect(screen.getAllByRole('listitem')).toHaveLength(3))
  expect(screen.getAllByRole('listitem')[2]).toHaveTextContent('2026-12-30 23:30')
  expect(screen.getAllByRole('listitem')[2]).toHaveFocus()
  expect(more).not.toBeInTheDocument()
})

it('says when there are none', async () => {
  backend.set('GET /api/v1/notifications', answer([]))
  open('/notifications')

  expect(await screen.findByText('You have no notifications yet.')).toBeVisible()
})

it('says when they cannot be loaded', async () => {
  open('/notifications')

  expect(await screen.findByText(/We could not find/)).toBeVisible()
})

it('sends a visitor to the login', async () => {
  backend.set('GET /api/v1/me', { status: 401, body: { code: 'UNAUTHORIZED' } })
  const router = open('/notifications')

  await waitFor(() => expect(router.state.location.pathname).toBe('/log-in'))
})
