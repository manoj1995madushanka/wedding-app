import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { backend, open, sent } from '../../testPages.tsx'

const me = { id: '0197f3a2-6c1e-7b3a-9d52-1f0e8a7c4b21', phone: '+94771234567', displayName: 'Nimali', language: 'en' }
const refused = (code: string, status = 422) => ({ status, body: { status, code } })
const invalid = (...fields: string[]) => ({
  status: 400,
  body: { status: 400, code: 'VALIDATION_FAILED', errors: fields.map((field) => ({ field, code: 'INVALID' })) },
})
const click = (name: string) => userEvent.click(screen.getByRole('button', { name }))

async function openCodeStep() {
  backend.set('POST /api/v1/auth/codes', { status: 204 })
  open('/sign-up')
  await userEvent.type(await screen.findByLabelText('Your mobile number'), '077 123 4567')
  await click('Send code')
  return screen.findByLabelText('Code from the SMS')
}

async function openDetailsStep() {
  backend.set('POST /api/v1/auth/codes/check', { status: 204 })
  await userEvent.type(await openCodeStep(), '123 456')
  await click('Continue')
  return screen.findByLabelText('Your name')
}

describe('sign-up', () => {
  it('ACC-1: creates an account in three steps and logs the person in', async () => {
    backend.set('POST /api/v1/auth/register', { status: 201, body: me })

    const name = await openDetailsStep()
    expect(screen.getByText('Step 3 of 3')).toBeVisible()
    expect(name).toHaveFocus()
    await userEvent.type(name, 'Nimali')
    await userEvent.type(screen.getByLabelText('Password'), 'long enough 1')
    await userEvent.click(screen.getByRole('radio', { name: 'සිංහල' }))
    await userEvent.click(screen.getByRole('checkbox', { name: 'I am 18 or older' }))
    await click('Create account')

    expect(await screen.findByRole('heading', { level: 1 })).toHaveTextContent('Welcome, Nimali')
    expect(screen.getByRole('button', { name: 'Log out' })).toBeVisible()
    const destination = '077 123 4567'
    expect(sent).toEqual([
      { call: 'POST /api/v1/auth/codes', body: { destination, purpose: 'SIGN_UP', language: 'en' } },
      { call: 'POST /api/v1/auth/codes/check', body: { destination, purpose: 'SIGN_UP', code: '123456' } },
      {
        call: 'POST /api/v1/auth/register',
        body: {
          phone: destination,
          code: '123456',
          displayName: 'Nimali',
          password: 'long enough 1',
          language: 'si',
          adult: true,
        },
      },
    ])
  })

  it('ACC-1: the box shows an error when it is not ticked, and starts unticked', async () => {
    backend.set('POST /api/v1/auth/register', invalid('adult'))
    await userEvent.type(await openDetailsStep(), 'Nimali')
    const adult = screen.getByRole('checkbox', { name: 'I am 18 or older' })
    expect(adult).not.toBeChecked()

    await click('Create account')

    await waitFor(() => expect(adult).toBeInvalid())
    expect(adult).toHaveAccessibleDescription(/You must be 18 or older/)
    expect(adult).toHaveFocus()
    expect(screen.getByLabelText('Your name')).toHaveValue('Nimali')
  })

  it('names a phone number that is wrong and stays on the first step', async () => {
    backend.set('POST /api/v1/auth/codes', invalid('destination'))
    open('/sign-up')
    const phone = await screen.findByLabelText('Your mobile number')

    await userEvent.type(phone, '077{Enter}')

    await waitFor(() => expect(phone).toBeInvalid())
    expect(phone).toHaveAccessibleDescription(/such as 077 123 4567/)
    expect(phone).toHaveFocus()
    expect(screen.getByText('Step 1 of 3')).toBeVisible()
  })

  it('ACC-3: a wrong code keeps the person on the second step, where a new code can be sent', async () => {
    backend.set('POST /api/v1/auth/codes/check', refused('CODE_NOT_VALID'))
    await userEvent.type(await openCodeStep(), '000000')
    await click('Continue')
    expect(await screen.findByText(/This code is wrong or too old/)).toBeVisible()

    await click('Send a new code')

    expect(await screen.findByText(/We sent another SMS/)).toBeVisible()
    expect(screen.queryByText(/This code is wrong or too old/)).not.toBeInTheDocument()
    expect(sent.filter(({ call }) => call === 'POST /api/v1/auth/codes')).toHaveLength(2)
  })

  it('ACC-4: says how long to wait after too many codes', async () => {
    await openCodeStep()
    backend.set('POST /api/v1/auth/codes', refused('TOO_MANY_CODES', 429))

    await click('Send a new code')

    expect(await screen.findByText(/Wait an hour/)).toBeVisible()
  })

  it('goes back to the first step for another number', async () => {
    await openCodeStep()

    await click('Use another number')

    expect(screen.getByLabelText('Your mobile number')).toHaveValue('077 123 4567')
    expect(screen.getByLabelText('Your mobile number')).toHaveFocus()
  })

  it('goes back to the code when it became too old while the person filled in the rest', async () => {
    backend.set('POST /api/v1/auth/register', refused('CODE_NOT_VALID'))
    await openDetailsStep()

    await click('Create account')

    expect(await screen.findByText('Step 2 of 3')).toBeVisible()
    expect(screen.getByText(/This code is wrong or too old/)).toBeVisible()
  })

  it('shows the password only when asked', async () => {
    await openDetailsStep()
    expect(screen.getByLabelText('Password')).toHaveAttribute('type', 'password')

    await userEvent.click(screen.getByRole('checkbox', { name: 'Show password' }))

    expect(screen.getByLabelText('Password')).toHaveAttribute('type', 'text')
  })
})

describe('login', () => {
  it('logs in from the link in the header, and out again', async () => {
    backend.set('POST /api/v1/auth/login', { status: 200, body: me })
    backend.set('POST /api/v1/auth/logout', { status: 204 })
    const router = open('/')

    await userEvent.click(await screen.findByRole('link', { name: 'Log in' }))
    await userEvent.type(await screen.findByLabelText('Your mobile number'), '0771234567')
    await userEvent.type(screen.getByLabelText('Password'), 'long enough 1')
    await click('Log in')
    expect(await screen.findByRole('button', { name: 'Log out' })).toBeVisible()
    expect(router.state.location.pathname).toBe('/')
    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Welcome, Nimali')

    await click('Log out')

    expect(await screen.findByRole('link', { name: 'Log in' })).toBeVisible()
    expect(screen.getByRole('heading', { level: 1 })).not.toHaveTextContent('Nimali')
  })

  it('ACC-5: does not say whether the number or the password is wrong', async () => {
    backend.set('POST /api/v1/auth/login', refused('LOGIN_NOT_CORRECT'))
    open('/log-in')
    await userEvent.type(await screen.findByLabelText('Your mobile number'), '0771234567')
    await userEvent.type(screen.getByLabelText('Password'), 'wrong{Enter}')

    expect(await screen.findByText(/do not belong together/)).toBeVisible()
    expect(screen.getByLabelText('Your mobile number')).toBeValid()
    expect(screen.getByLabelText('Password')).toBeValid()
  })

  it('names the fields that are empty', async () => {
    backend.set('POST /api/v1/auth/login', invalid('phone', 'password'))
    open('/log-in')
    await screen.findByLabelText('Password')

    await click('Log in')

    await waitFor(() => expect(screen.getByLabelText('Password')).toBeInvalid())
    expect(screen.getByLabelText('Your mobile number')).toHaveFocus()
  })

  it('sends a person who is already logged in to the home page', async () => {
    backend.set('GET /api/v1/me', { status: 200, body: me })
    const router = open('/log-in')

    await waitFor(() => expect(router.state.location.pathname).toBe('/'))
  })

  it('stays open when the server does not answer', async () => {
    backend.set('GET /api/v1/me', { status: 400, body: { code: 'UNKNOWN' } })
    open('/')

    expect(await screen.findByRole('link', { name: 'Log in' })).toBeVisible()
  })
})
