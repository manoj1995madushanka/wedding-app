import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it, vi } from 'vitest'
import { backend, open, sent } from '../../testPages.tsx'

const ACCOUNT = '0197f3a2-6c1e-7b3a-9d52-1f0e8a7c4b21'
const HOLDER = `POST /api/v1/admin/data-requests/${ACCOUNT}/holder`
const LIST = 'GET /api/v1/admin/data-requests'
const member = { id: 'a', phone: '+94771234567', displayName: 'Nimali', language: 'en', email: null, deletionAt: null, roles: [] }
const administrator = { ...member, roles: ['ADMIN'] }
const deletion = {
  kind: 'DELETION',
  account: ACCOUNT,
  requestedAt: '2027-01-01T20:00:00Z',
  dueAt: '2027-01-16T20:00:00Z',
  late: false,
}
const answer = (body: object) => ({ status: 200, body })
const refused = (code: string, status: number, body = {}) => ({ status, body: { status, code, ...body } })
const list = (...items: object[]) => answer({ items, nextCursor: null })
const title = () => screen.findByRole('heading', { level: 1 })
const click = async (name: string | RegExp) => userEvent.click(await screen.findByRole('button', { name }))

beforeEach(() => {
  backend.set('GET /api/v1/me', answer(administrator))
  backend.set(LIST, list(deletion))
})

it('ACC-16: an administrator has a link in the menu', async () => {
  open('/')
  await userEvent.click(await screen.findByRole('link', { name: 'Administration' }))
  await waitFor(async () => expect(await title()).toHaveTextContent('Data requests'))
})

it('ACC-16: others have no link and find nothing at the address', async () => {
  backend.set('GET /api/v1/me', answer(member))
  backend.set(LIST, refused('NOT_FOUND', 404))
  open('/admin/data-requests')

  expect(await screen.findByText('We could not find what you were looking for.')).toBeVisible()
  expect(screen.getByRole('link', { name: 'Settings' })).toBeVisible()
  expect(screen.queryByRole('link', { name: 'Administration' })).not.toBeInTheDocument()
  expect(screen.queryByText(/These people/)).not.toBeInTheDocument()
})

it('ACC-16: an administrator who wants to delete the account reads what to do first', async () => {
  backend.set('GET /api/v1/me/consents', { status: 200, body: [] })
  backend.set('GET /api/v1/me/data-export', answer({ state: 'NONE', availableUntil: null }))
  backend.set('POST /api/v1/me/deletion', refused('ADMINISTRATOR_CANNOT_LEAVE', 409))
  open('/settings')

  await click('Delete my account')
  await userEvent.type(screen.getByLabelText('Password'), 'long enough 1')
  await click('Yes, delete my account')

  expect(await screen.findByText(/^You are an administrator/)).toBeVisible()
})

describe('second factor', () => {
  beforeEach(() => {
    backend.set(LIST, refused('SECOND_FACTOR_REQUIRED', 403))
  })

  it('ACC-17: asks for the code of the app before it shows the list', async () => {
    backend.set('POST /api/v1/admin/second-factor', { status: 204 })
    open('/admin/data-requests')
    const code = await screen.findByLabelText('Code from the app')
    expect(await title()).toHaveTextContent('Confirm that it is you')
    backend.set(LIST, list(deletion))

    await userEvent.type(code, '123 456')
    await click('Continue')

    expect(await screen.findByText('Deletion of their account')).toBeVisible()
    expect(await title()).toHaveTextContent('Data requests')
    expect(screen.getByRole('main')).toHaveFocus()
    expect(sent).toEqual([{ call: 'POST /api/v1/admin/second-factor', body: { code: '123456' } }])
  })

  it.each([
    { code: 'SECOND_FACTOR_NOT_CORRECT', status: 422, text: /^This code is wrong, too old or already used/ },
    { code: 'TOO_MANY_WRONG_CODES', status: 429, text: 'Too many wrong codes. Wait an hour and try again.' },
  ])('ACC-17: explains $code', async ({ code, status, text }) => {
    backend.set('POST /api/v1/admin/second-factor', refused(code, status))
    open('/admin/data-requests')

    await userEvent.type(await screen.findByLabelText('Code from the app'), '123456')
    await click('Continue')

    expect(await screen.findByText(text)).toBeVisible()
  })

  it('ACC-17: asks again when the twelve hours end while the list is open', async () => {
    backend.set(LIST, list(deletion))
    backend.set(HOLDER, refused('SECOND_FACTOR_REQUIRED', 403))
    open('/admin/data-requests')
    await click(/^Show name/)
    backend.set(LIST, refused('SECOND_FACTOR_REQUIRED', 403))

    await userEvent.type(screen.getByLabelText('Why do you need the name and phone number?'), 'She asked us to call')
    await click('Log and show')

    expect(await screen.findByLabelText('Code from the app')).toBeVisible()
  })
})

describe('data requests', () => {
  it('ACC-19: shows when each is due and marks what is late', async () => {
    backend.set(LIST, list({ ...deletion, late: true }, { ...deletion, kind: 'DOWNLOAD', account: 'b' }))
    open('/admin/data-requests')

    const [late, other] = await screen.findAllByRole('listitem')
    expect(late).toHaveTextContent('Deletion of their account')
    expect(late).toHaveTextContent('Late. It was due: 2027-01-17 01:30')
    expect(late).toHaveTextContent('Requested: 2027-01-02 01:30')
    expect(late).toHaveTextContent(`Account: ${ACCOUNT}`)
    expect(other).toHaveTextContent('Download of their data')
    expect(other).toHaveTextContent('Due: 2027-01-17 01:30')
    expect(other).not.toHaveTextContent('Late')
  })

  it('ACC-19: says that there are none', async () => {
    backend.set(LIST, list())
    open('/admin/data-requests')

    expect(await screen.findByText('There are no open requests.')).toBeVisible()
  })

  it('ACC-19: shows more when asked', async () => {
    backend.set(LIST, answer({ items: [deletion], nextCursor: 'next' }))
    open('/admin/data-requests')
    await screen.findByRole('listitem')
    backend.set(LIST, list({ ...deletion, account: 'b' }))

    await click('Show more')

    await waitFor(() => expect(screen.getAllByRole('listitem')).toHaveLength(2))
    expect(screen.getAllByRole('listitem')[1]).toHaveFocus()
    expect(screen.queryByRole('button', { name: 'Show more' })).not.toBeInTheDocument()
  })

  /** Each call is an entry in the log, so it has to mean that somebody looked. */
  it('ACC-19: does not load again by itself', async () => {
    const calls = vi.spyOn(globalThis, 'fetch')
    open('/admin/data-requests')
    await screen.findByRole('listitem')
    const before = calls.mock.calls.length

    window.dispatchEvent(new Event('visibilitychange'))
    window.dispatchEvent(new Event('online'))

    await new Promise((resolve) => setTimeout(resolve, 50))
    const since = calls.mock.calls.slice(before).map(([request]) => (request as Request).url)
    expect(since.filter((url) => url.includes('/admin/'))).toEqual([])
  })

  it('ACC-20: shows the name and phone number only after a reason', async () => {
    backend.set(HOLDER, refused('VALIDATION_FAILED', 400, { errors: [{ field: 'reason', code: 'NOT_BLANK' }] }))
    open('/admin/data-requests')
    await click(`Show name and phone number: Deletion of their account, ${ACCOUNT}`)
    const reason = screen.getByLabelText('Why do you need the name and phone number?')
    expect(reason).toHaveFocus()

    await click('Log and show')
    expect(await screen.findByText('Enter a reason, with at most 500 letters.')).toBeVisible()
    expect(reason).toHaveFocus()

    backend.set(HOLDER, answer({ displayName: 'Kamala', phone: '+94777654321' }))
    await userEvent.type(reason, 'She asked us to call')
    await click('Log and show')

    const item = screen.getByRole('listitem')
    expect(await within(item).findByText('Kamala')).toBeVisible()
    expect(within(item).getByRole('link', { name: '+94777654321' })).toHaveAttribute('href', 'tel:+94777654321')
    expect(sent.at(-1)).toEqual({ call: HOLDER, body: { reason: 'She asked us to call' } })
  })
})
