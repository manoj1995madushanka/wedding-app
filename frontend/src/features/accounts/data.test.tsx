import { act, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { backend, open, sent } from '../../testPages.tsx'

const me = { id: '0197f3a2-6c1e-7b3a-9d52-1f0e8a7c4b21', phone: '+94771234567', displayName: 'Nimali', language: 'en', email: null, deletionAt: null, roles: [] }
const leaving = { ...me, deletionAt: '2027-01-28T20:00:00Z' }
const PREPARING = { state: 'PREPARING', availableUntil: null }
const READY = { state: 'READY', availableUntil: '2027-01-21T20:00:00Z' }
const title = () => screen.findByRole('heading', { level: 1 })
const answer = (body: object) => ({ status: 200, body })
const prepare = () => screen.findByRole('button', { name: 'Prepare my data' })

beforeEach(() => {
  backend.set('GET /api/v1/me', answer(me))
  backend.set('GET /api/v1/me/consents', answer([]))
  backend.set('GET /api/v1/me/data-export', answer({ state: 'NONE', availableUntil: null }))
})

describe('data download', () => {
  afterEach(() => {
    vi.useRealTimers()
  })

  it('ACC-10: asks for the data, waits, and then offers the file', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true })
    const user = userEvent.setup({ advanceTimers: vi.advanceTimersByTime })
    backend.set('POST /api/v1/me/data-export', { status: 202, body: PREPARING })
    open('/settings')
    const button = await prepare()
    backend.set('GET /api/v1/me/data-export', answer(PREPARING))

    await user.click(button)

    const status = await screen.findByText(/We are preparing your data/)
    expect(status).toHaveFocus()
    expect(screen.queryByRole('link', { name: 'Download my data' })).not.toBeInTheDocument()
    expect(sent).toEqual([{ call: 'POST /api/v1/me/data-export', body: '' }])

    backend.set('GET /api/v1/me/data-export', answer(READY))
    await act(() => vi.advanceTimersByTimeAsync(5_000))

    expect(await screen.findByRole('link', { name: 'Download my data' })).toHaveAttribute('href', '/api/v1/me/data-export/file')
    expect(status).toHaveTextContent('You can download it until 2027-01-22 01:30.')
  })

  it('ACC-10: can be prepared again', async () => {
    backend.set('GET /api/v1/me/data-export', answer(READY))
    backend.set('POST /api/v1/me/data-export', { status: 202, body: PREPARING })
    open('/settings')

    await userEvent.click(await screen.findByRole('button', { name: /^Prepare it again/ }))

    expect(await screen.findByText(/We are preparing your data/)).toBeVisible()
  })

  it('says why when asking fails', async () => {
    open('/settings')

    await userEvent.click(await prepare())

    expect(await screen.findByText(/We could not find/)).toBeVisible()
    expect(await prepare()).toBeVisible()
  })
})

describe('account deletion', () => {
  async function typePassword(password: string) {
    open('/settings')
    await userEvent.click(await screen.findByRole('button', { name: 'Delete my account' }))
    expect(screen.getByLabelText('Password')).toHaveFocus()
    await userEvent.type(screen.getByLabelText('Password'), password)
    expect(sent).toEqual([])
    await userEvent.click(screen.getByRole('button', { name: 'Yes, delete my account' }))
  }

  it('ACC-11: needs the password, then shows only how to keep the account', async () => {
    backend.set('POST /api/v1/me/deletion', answer(leaving))
    await typePassword('long enough 1')

    await waitFor(async () => expect(await title()).toHaveTextContent('Your account will be deleted'))
    expect(screen.getByText(/You can keep your account until 2027-01-29 01:30/)).toBeVisible()
    expect(screen.getByRole('main')).toHaveFocus()
    expect(screen.queryByText('Email address')).not.toBeInTheDocument()
    expect(sent).toEqual([{ call: 'POST /api/v1/me/deletion', body: { password: 'long enough 1' } }])
  })

  it('ACC-11: says that the password is wrong', async () => {
    backend.set('POST /api/v1/me/deletion', { status: 422, body: { status: 422, code: 'PASSWORD_NOT_CORRECT' } })
    await typePassword('wrong')

    expect(await screen.findByText(/This password is not correct/)).toBeVisible()
    expect(await title()).toHaveTextContent('Settings')
  })

  it.each(['/', '/settings', '/devices', '/notifications'])('ACC-11: %s is hidden until the person keeps the account', async (page) => {
    backend.set('GET /api/v1/me', answer(leaving))
    backend.set('DELETE /api/v1/me/deletion', answer(me))
    open(page)
    const keep = await screen.findByRole('button', { name: 'Keep my account' })
    expect(await title()).toHaveTextContent('Your account will be deleted')
    expect(await prepare()).toBeVisible()

    backend.set('GET /api/v1/me', answer(me))
    await userEvent.click(keep)

    await waitFor(async () => expect(await title()).not.toHaveTextContent('Your account will be deleted'))
    expect(screen.getByRole('main')).toHaveFocus()
    expect(sent).toEqual([{ call: 'DELETE /api/v1/me/deletion', body: '' }])
  })

  it('ACC-11: says why when keeping the account fails', async () => {
    backend.set('GET /api/v1/me', answer(leaving))
    open('/')

    await userEvent.click(await screen.findByRole('button', { name: 'Keep my account' }))

    expect(await screen.findByText(/We could not find/)).toBeVisible()
    expect(await title()).toHaveTextContent('Your account will be deleted')
  })
})
