import { screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { beforeEach, describe, expect, it } from 'vitest'
import { backend, open, sent } from '../../testPages.tsx'

const me = { id: '0197f3a2-6c1e-7b3a-9d52-1f0e8a7c4b21', phone: '+94771234567', displayName: 'Nimali', language: 'en', email: null, roles: [] }
const withEmail = { ...me, email: 'nimali@example.com' }
const consent = { textVersion: 1, language: 'en', givenAt: '2026-12-30T20:00:00Z', withdrawnAt: null }
const needed = [
  { ...consent, purpose: 'TERMS' },
  { ...consent, purpose: 'DATA_ABROAD' },
]
const refused = (code: string, status = 422) => ({ status, body: { status, code } })
const click = (name: string) => userEvent.click(screen.getByRole('button', { name }))

beforeEach(() => {
  backend.set('GET /api/v1/me', { status: 200, body: me })
  backend.set('GET /api/v1/me/consents', { status: 200, body: needed })
  backend.set('GET /api/v1/me/data-export', { status: 200, body: { state: 'NONE', availableUntil: null } })
  backend.set('GET /api/v1/notifications/emails', { status: 200, body: [{ template: 'NEW_ACCESS_REQUEST', on: true }] })
})

it('opens from the header, and sends a visitor to the login', async () => {
  open('/')
  await userEvent.click(await screen.findByRole('link', { name: 'Settings' }))
  await waitFor(() => expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Settings'))

  backend.set('GET /api/v1/me', refused('UNAUTHORIZED', 401))
  const router = open('/settings')
  await waitFor(() => expect(router.state.location.pathname).toBe('/log-in'))
})

describe('language of messages', () => {
  it('is saved at once and does not change the website', async () => {
    backend.set('PATCH /api/v1/me', { status: 200, body: { ...me, language: 'si' } })
    open('/settings')
    const sinhala = await screen.findByRole('radio', { name: 'සිංහල' })
    expect(screen.getByRole('radio', { name: 'English' })).toBeChecked()

    await userEvent.click(sinhala)

    await waitFor(() => expect(sinhala).toBeChecked())
    expect(sent).toEqual([{ call: 'PATCH /api/v1/me', body: { language: 'si' } }])
    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Settings')
  })

  it('goes back when saving fails, and says why', async () => {
    backend.set('PATCH /api/v1/me', refused('NOT_FOUND', 404))
    open('/settings')

    await userEvent.click(await screen.findByRole('radio', { name: 'සිංහල' }))

    expect(await screen.findByText(/We could not find/)).toBeVisible()
    expect(screen.getByRole('radio', { name: 'English' })).toBeChecked()
  })
})

describe('email address', () => {
  async function openCodeStep() {
    backend.set('POST /api/v1/me/email/code', { status: 204 })
    open('/settings')
    await userEvent.type(await screen.findByLabelText('Your email address'), 'nimali@example.com')
    await click('Send code')
    return screen.findByLabelText('Code from the email')
  }

  it('ACC-15: is saved after the code from the email, and then brings the switches for emails', async () => {
    const code = await openCodeStep()
    expect(code).toHaveFocus()
    expect(screen.getByText(/We sent an email to nimali@example.com/)).toBeVisible()
    expect(screen.queryByRole('heading', { name: 'Emails from us' })).not.toBeInTheDocument()
    backend.set('PUT /api/v1/me/email', { status: 200, body: withEmail })

    await userEvent.type(code, '123 456{Enter}')

    expect(await screen.findByText('Your email address is saved.')).toHaveFocus()
    expect(screen.getByText('nimali@example.com')).toBeVisible()
    expect(await screen.findByRole('checkbox', { name: 'Somebody sends me a request' })).toBeChecked()
    expect(sent).toEqual([
      { call: 'POST /api/v1/me/email/code', body: { email: 'nimali@example.com' } },
      { call: 'PUT /api/v1/me/email', body: { email: 'nimali@example.com', code: '123456' } },
    ])
  })

  it('ACC-15: says that another account has it, and lets the person type another one', async () => {
    backend.set('PUT /api/v1/me/email', refused('EMAIL_TAKEN', 409))
    await userEvent.type(await openCodeStep(), '123456{Enter}')
    expect(await screen.findByText(/Another account already uses/)).toBeVisible()

    await click('Use another address')

    expect(screen.getByLabelText('Your email address')).toHaveValue('nimali@example.com')
    expect(screen.getByLabelText('Your email address')).toHaveFocus()
  })

  it('ACC-15: names an address that is wrong', async () => {
    backend.set('POST /api/v1/me/email/code', {
      status: 400,
      body: { status: 400, code: 'VALIDATION_FAILED', errors: [{ field: 'email', code: 'INVALID' }] },
    })
    open('/settings')
    const address = await screen.findByLabelText('Your email address')

    await userEvent.type(address, 'nimali{Enter}')

    await waitFor(() => expect(address).toBeInvalid())
    expect(address).toHaveAccessibleDescription(/such as nimali@example.com/)
  })

  it('ACC-15: can be changed and removed', async () => {
    backend.set('GET /api/v1/me', { status: 200, body: withEmail })
    backend.set('DELETE /api/v1/me/email', { status: 200, body: me })
    open('/settings')
    await screen.findByText('nimali@example.com')
    await click('Change')
    expect(screen.getByLabelText('Your email address')).toHaveFocus()

    open('/settings')
    await userEvent.click(await screen.findByRole('button', { name: 'Remove' }))

    expect(await screen.findByText('Your email address is removed.')).toHaveFocus()
    expect(sent).toEqual([{ call: 'DELETE /api/v1/me/email', body: '' }])
  })
})

it('switches an email off', async () => {
  backend.set('GET /api/v1/me', { status: 200, body: withEmail })
  backend.set('PUT /api/v1/notifications/emails/NEW_ACCESS_REQUEST', { status: 204 })
  open('/settings')
  const box = await screen.findByRole('checkbox', { name: 'Somebody sends me a request' })
  backend.set('GET /api/v1/notifications/emails', { status: 200, body: [{ template: 'NEW_ACCESS_REQUEST', on: false }] })

  await userEvent.click(box)

  await waitFor(() => expect(box).not.toBeChecked())
  expect(sent).toEqual([{ call: 'PUT /api/v1/notifications/emails/NEW_ACCESS_REQUEST', body: { on: false } }])
})

describe('consents', () => {
  const marketing = () => screen.findByRole('checkbox', { name: /^Send me news and offers/ })

  it('ACC-8: shows when the person agreed, and only marketing can be changed', async () => {
    open('/settings')

    const items = within((await marketing()).closest('ul')!).getAllByRole('listitem')
    expect(items[0]).toHaveTextContent(/I agree to the terms.*2026-12-31 01:30.*Your account needs this/)
    expect(items[1]).toHaveTextContent(/outside Sri Lanka.*Your account needs this/)
    expect(items[2]).not.toHaveTextContent('You agreed on')
    expect(screen.getAllByRole('checkbox')).toEqual([await marketing()])
    expect(await marketing()).not.toBeChecked()
  })

  it('ACC-8: gives and withdraws the consent to marketing', async () => {
    backend.set('PUT /api/v1/me/consents/MARKETING', { status: 204 })
    backend.set('DELETE /api/v1/me/consents/MARKETING', { status: 204 })
    open('/settings')
    const box = await marketing()

    backend.set('GET /api/v1/me/consents', { status: 200, body: [{ ...consent, purpose: 'MARKETING' }, ...needed] })
    await userEvent.click(box)
    await waitFor(() => expect(box.closest('li')).toHaveTextContent('You agreed on 2026-12-31 01:30.'))
    expect(box).toBeChecked()

    const withdrawn = { ...consent, purpose: 'MARKETING', withdrawnAt: '2026-12-30T21:00:00Z' }
    backend.set('GET /api/v1/me/consents', { status: 200, body: [withdrawn, ...needed] })
    await userEvent.click(box)
    await waitFor(() => expect(box.closest('li')).not.toHaveTextContent('You agreed on'))
    expect(box).not.toBeChecked()

    expect(sent).toEqual([
      { call: 'PUT /api/v1/me/consents/MARKETING', body: { textVersion: 1, language: 'en' } },
      { call: 'DELETE /api/v1/me/consents/MARKETING', body: '' },
    ])
  })

  it('goes back when saving fails, and says why', async () => {
    backend.set('PUT /api/v1/me/consents/MARKETING', refused('CONSENT_TEXT_OUTDATED', 409))
    open('/settings')
    const box = await marketing()

    await userEvent.click(box)

    await waitFor(() => expect(box).toHaveAccessibleDescription(/Reload the page/))
    expect(box).not.toBeChecked()
  })
})

it('a visitor can read the terms', async () => {
  backend.set('GET /api/v1/me', refused('UNAUTHORIZED', 401))
  open('/terms')

  await waitFor(() => expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Terms and privacy notice'))
  expect(screen.getByText(/This is a draft/)).toBeVisible()
})
