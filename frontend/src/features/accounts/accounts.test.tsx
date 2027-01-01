import { screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it } from 'vitest'
import { backend, open, sent } from '../../testPages.tsx'

const me = { id: '0197f3a2-6c1e-7b3a-9d52-1f0e8a7c4b21', phone: '+94771234567', displayName: 'Nimali', language: 'en', roles: [] }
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
    await userEvent.click(screen.getByRole('checkbox', { name: /^I agree to the terms/ }))
    await userEvent.click(screen.getByRole('checkbox', { name: /^I agree that my data/ }))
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
          // The words were in English, although the person wants Sinhala messages.
          consents: [
            { purpose: 'TERMS', textVersion: 1, language: 'en' },
            { purpose: 'DATA_ABROAD', textVersion: 1, language: 'en' },
          ],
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

  it('ACC-8: every consent has its own box, unticked, and the terms can be read without leaving', async () => {
    await openDetailsStep()

    for (const name of [/^I agree to the terms/, /^I agree that my data/, /^Send me news and offers/]) {
      expect(screen.getByRole('checkbox', { name })).not.toBeChecked()
    }
    expect(screen.getByRole('link', { name: /Read the terms/ })).toHaveAttribute('target', '_blank')
  })

  it('ACC-8: shows which needed consent is missing, and never asks for marketing', async () => {
    backend.set('POST /api/v1/auth/register', invalid('consents'))
    await openDetailsStep()
    const abroad = screen.getByRole('checkbox', { name: /^I agree that my data/ })
    await userEvent.click(screen.getByRole('checkbox', { name: /^I agree to the terms/ }))

    await click('Create account')

    await waitFor(() => expect(abroad).toBeInvalid())
    expect(abroad).toHaveAccessibleDescription(/You need to agree to this/)
    expect(abroad).toHaveFocus()
    expect(screen.getByRole('checkbox', { name: /^I agree to the terms/ })).toBeValid()
    expect(screen.getByRole('checkbox', { name: /^Send me news and offers/ })).toBeValid()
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

async function openForgotPassword() {
  backend.set('POST /api/v1/auth/codes', { status: 204 })
  backend.set('POST /api/v1/auth/codes/check', { status: 204 })
  open('/log-in')
  await userEvent.click(await screen.findByRole('link', { name: 'Forgot your password?' }))
  // The login page has the same field and stays until the new page is downloaded.
  await screen.findByRole('heading', { name: 'Choose a new password' })
  await userEvent.type(await screen.findByLabelText('Your mobile number'), '0771234567')
  await click('Send code')
  await userEvent.type(await screen.findByLabelText('Code from the SMS'), '123456')
  await click('Continue')
  return screen.findByLabelText('New password')
}

describe('password reset', () => {
  it('ACC-7: saves a new password after a code, says that other devices are logged out, and logs in', async () => {
    backend.set('POST /api/v1/auth/password-reset', { status: 200, body: me })

    const password = await openForgotPassword()
    expect(password).toHaveFocus()
    expect(screen.getByText('You will be logged out on all other devices.')).toBeVisible()
    await userEvent.type(password, 'another long one 2')
    await click('Save and log in')

    expect(await screen.findByRole('heading', { level: 1 })).toHaveTextContent('Welcome, Nimali')
    const destination = '0771234567'
    expect(sent).toEqual([
      { call: 'POST /api/v1/auth/codes', body: { destination, purpose: 'PASSWORD_RESET', language: 'en' } },
      { call: 'POST /api/v1/auth/codes/check', body: { destination, purpose: 'PASSWORD_RESET', code: '123456' } },
      {
        call: 'POST /api/v1/auth/password-reset',
        body: { phone: destination, code: '123456', newPassword: 'another long one 2' },
      },
    ])
  })

  it('ACC-1: names a new password that is too short', async () => {
    backend.set('POST /api/v1/auth/password-reset', invalid('newPassword'))
    const password = await openForgotPassword()

    await userEvent.type(password, 'short{Enter}')

    await waitFor(() => expect(password).toBeInvalid())
    expect(password).toHaveAccessibleDescription(/10 to 200 characters/)
    expect(password).toHaveFocus()
  })

  it('ACC-3: goes back to the code when it became too old', async () => {
    backend.set('POST /api/v1/auth/password-reset', refused('CODE_NOT_VALID'))
    await userEvent.type(await openForgotPassword(), 'another long one 2{Enter}')

    expect(await screen.findByText('Step 2 of 3')).toBeVisible()
    expect(screen.getByText(/This code is wrong or too old/)).toBeVisible()
  })
})

async function logInOnNewDevice() {
  backend.set('POST /api/v1/auth/login', refused('CODE_REQUIRED', 403))
  open('/log-in')
  await userEvent.type(await screen.findByLabelText('Your mobile number'), '0771234567')
  await userEvent.type(screen.getByLabelText('Password'), 'long enough 1')
  await click('Log in')
  return screen.findByLabelText('Code from the SMS')
}

describe('login on a new device', () => {
  const login = { phone: '0771234567', password: 'long enough 1' }

  it('ACC-6: asks for the code after the password, then logs in', async () => {
    const code = await logInOnNewDevice()
    expect(screen.getByRole('heading', { level: 1 })).toHaveTextContent('Confirm this device')
    expect(screen.getByRole('alert')).toBeEmptyDOMElement()
    expect(code).toHaveFocus()

    backend.set('POST /api/v1/auth/login', refused('CODE_NOT_VALID'))
    await userEvent.type(code, '000000{Enter}')
    expect(await screen.findByText(/This code is wrong or too old/)).toBeVisible()

    backend.set('POST /api/v1/auth/login', { status: 200, body: me })
    await userEvent.clear(code)
    await userEvent.type(code, '123 456{Enter}')

    expect(await screen.findByText('Welcome, Nimali')).toBeVisible()
    expect(sent.map(({ body }) => body)).toEqual([login, { ...login, code: '000000' }, { ...login, code: '123456' }])
  })

  it('ACC-6: sends another code, or says why not', async () => {
    await logInOnNewDevice()

    await click('Send a new code')
    expect(await screen.findByText(/We sent another SMS/)).toBeVisible()
    expect(sent.at(-1)!.body).toEqual(login)

    backend.set('POST /api/v1/auth/login', refused('TOO_MANY_CODES', 429))
    await click('Send a new code')
    expect(await screen.findByText(/Wait an hour/)).toBeVisible()
    expect(screen.queryByText(/We sent another SMS/)).not.toBeInTheDocument()
  })

  it('goes back to the login for another number', async () => {
    await logInOnNewDevice()

    await click('Use another number')

    expect(screen.getByLabelText('Your mobile number')).toHaveValue('0771234567')
    expect(screen.getByLabelText('Password')).toHaveValue('')
  })
})

describe('devices', () => {
  const here = { id: 'a1', browser: 'Chrome', system: 'Mac', loggedInAt: '2026-12-30T20:00:00Z', current: true }
  const phone = { id: 'b2', browser: 'Safari', system: 'iPhone', loggedInAt: '2026-12-29T04:30:00Z', current: false }
  const unknown = { id: 'c3', browser: null, system: null, loggedInAt: '2026-12-28T04:30:00Z', current: false }

  it('ACC-7: shows where the person is logged in, and ends one', async () => {
    backend.set('GET /api/v1/me', { status: 200, body: me })
    backend.set('GET /api/v1/me/devices', { status: 200, body: [here, phone, unknown] })
    backend.set('DELETE /api/v1/me/devices/b2', { status: 204 })
    open('/settings')
    await userEvent.click(await screen.findByRole('link', { name: 'See where you are logged in' }))


    await screen.findByRole('heading', { level: 1, name: 'Your devices' })
    await waitFor(() => expect(screen.getAllByRole('listitem')).toHaveLength(3))
    const [first, second, third] = screen.getAllByRole('listitem')
    expect(first).toHaveTextContent(/Chrome, Mac.*2026-12-31 01:30.*This device/) // the date in Colombo
    expect(second).toHaveTextContent('Safari, iPhone')
    expect(third).toHaveTextContent('Unknown device')
    expect(screen.getAllByRole('button', { name: /^Log out: / })).toHaveLength(2)

    backend.set('GET /api/v1/me/devices', { status: 200, body: [here, unknown] })
    await userEvent.click(screen.getByRole('button', { name: /^Log out: Safari, iPhone/ }))

    await waitFor(() => expect(screen.getAllByRole('listitem')).toHaveLength(2))
    expect(screen.getByText('The device is logged out.')).toHaveFocus()
    expect(sent).toEqual([{ call: 'DELETE /api/v1/me/devices/b2', body: '' }])
  })

  it('sends a visitor to the login', async () => {
    const router = open('/devices')

    await waitFor(() => expect(router.state.location.pathname).toBe('/log-in'))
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
