import { expect } from '@playwright/test'
import { answer, expectFitsAndIsAccessible, languages, test } from './page.ts'

const VALIDATION_FAILED = (...fields: string[]) => ({
  code: 'VALIDATION_FAILED',
  errors: fields.map((field) => ({ field, code: 'INVALID' })),
})

for (const { code, accounts, notifications } of languages) {
  test.describe(`in ${code}`, () => {
    test.use({ locale: code })

    test('each step of the sign-up fits the screen and is accessible, also with errors', async ({ page }) => {
      await page.goto('/sign-up')
      await expect(page.getByRole('heading', { level: 1 })).toHaveText(accounts.signUp.title)
      await expectFitsAndIsAccessible(page)

      await answer(page, 'auth/codes', 400, VALIDATION_FAILED('destination'))
      await page.getByRole('button', { name: accounts.steps.sendCode }).click()
      await expect(page.getByText(accounts.phone.invalid)).toBeVisible()
      await expectFitsAndIsAccessible(page)

      await answer(page, 'auth/codes', 204)
      await page.getByLabel(accounts.phone.label).fill('077 123 4567')
      await page.getByRole('button', { name: accounts.steps.sendCode }).click()
      await expect(page.getByLabel(accounts.code.sms.label)).toBeFocused()
      await expectFitsAndIsAccessible(page)

      await answer(page, 'auth/codes/check', 422, { code: 'CODE_NOT_VALID' })
      await page.getByLabel(accounts.code.sms.label).fill('000000')
      await page.getByRole('button', { name: accounts.code.check }).click()
      await expect(page.getByRole('alert')).not.toBeEmpty()
      await expectFitsAndIsAccessible(page)

      await answer(page, 'auth/codes/check', 204)
      await page.getByRole('button', { name: accounts.code.check }).click()
      await expect(page.getByLabel(accounts.name.label)).toBeFocused()
      await expectFitsAndIsAccessible(page)

      await answer(page, 'auth/register', 400, VALIDATION_FAILED('displayName', 'password', 'adult', 'consents'))
      await page.getByRole('button', { name: accounts.signUp.create }).click()
      await expect(page.getByText(accounts.adult.invalid)).toBeVisible()
      await expect(page.getByText(accounts.consentMissing)).toHaveCount(2)
      await expect(page.getByLabel(accounts.name.label)).toBeFocused()
      await expectFitsAndIsAccessible(page)
    })

    test('each step of the password reset fits the screen and is accessible', async ({ page }) => {
      await answer(page, 'auth/codes', 204)
      await answer(page, 'auth/codes/check', 204)
      await page.goto('/forgot-password')
      await expect(page.getByRole('heading', { level: 1 })).toHaveText(accounts.forgotPassword.title)
      await expectFitsAndIsAccessible(page)

      await page.getByLabel(accounts.phone.label).fill('077 123 4567')
      await page.getByRole('button', { name: accounts.steps.sendCode }).click()
      await page.getByLabel(accounts.code.sms.label).fill('123456')
      await page.getByRole('button', { name: accounts.code.check }).click()
      await expect(page.getByLabel(accounts.password.new)).toBeFocused()
      await expectFitsAndIsAccessible(page)

      await answer(page, 'auth/password-reset', 400, VALIDATION_FAILED('newPassword'))
      await page.getByRole('button', { name: accounts.forgotPassword.save }).click()
      await expect(page.getByText(accounts.password.invalid)).toBeVisible()
      await expectFitsAndIsAccessible(page)
    })

    test('the code for a new device fits the screen and is accessible', async ({ page }) => {
      await answer(page, 'auth/login', 403, { code: 'CODE_REQUIRED' })
      await page.goto('/log-in')
      await page.getByLabel(accounts.phone.label).fill('0771234567')
      await page.getByLabel(accounts.password.label, { exact: true }).fill('long enough 1')
      await page.getByRole('button', { name: accounts.menu.logIn }).click()

      await expect(page.getByLabel(accounts.code.sms.label)).toBeFocused()
      await expect(page.getByRole('heading', { level: 1 })).toHaveText(accounts.newDevice.title)
      await expectFitsAndIsAccessible(page)
    })

    test('the list of devices fits the screen and is accessible', async ({ page }) => {
      await answer(page, 'me', 200, { id: 'a', phone: '+94771234567', displayName: 'Nimali', language: code, roles: [] })
      await page.route('**/api/v1/me/devices', (route) =>
        route.fulfill({
          json: [
            { id: 'a', browser: 'Samsung Internet', system: 'Android', loggedInAt: '2026-12-30T04:30:00Z', current: true },
            { id: 'b', browser: null, system: null, loggedInAt: '2026-12-29T04:30:00Z', current: false },
          ],
        }),
      )
      await page.route('**/api/v1/me/devices/b', (route) => route.fulfill({ status: 204 }))
      await page.goto('/devices')
      await expect(page.getByText(accounts.devices.current)).toBeVisible()
      await expect(page.getByText(accounts.devices.unknown)).toBeVisible()
      await expectFitsAndIsAccessible(page)

      await page.getByRole('listitem').getByRole('button').click()
      await expect(page.getByText(accounts.devices.ended)).toBeVisible()
      await expectFitsAndIsAccessible(page)
    })

    test('the settings fit the screen and are accessible, also while an email address is confirmed', async ({ page }) => {
      const me = { id: 'a', phone: '+94771234567', displayName: 'Nimali', language: code, roles: [], email: null as string | null }
      const given = { textVersion: 1, language: code, givenAt: '2026-12-30T04:30:00Z', withdrawnAt: null }
      await answer(page, 'me', 200, me)
      await answer(page, 'me/email/code', 204)
      await page.route('**/api/v1/me/consents', (route) =>
        route.fulfill({ json: ['TERMS', 'DATA_ABROAD', 'MARKETING'].map((purpose) => ({ ...given, purpose })) }),
      )
      await page.route('**/api/v1/notifications/emails', (route) =>
        route.fulfill({ json: [{ template: 'NEW_ACCESS_REQUEST', on: true }] }),
      )
      await answer(page, 'me/data-export', 200, { state: 'NONE', availableUntil: null })
      await page.goto('/settings')
      await expect(page.getByRole('checkbox')).toBeChecked()
      await expect(page.getByRole('button', { name: accounts.data.prepare })).toBeVisible()
      await expectFitsAndIsAccessible(page)

      await page.getByLabel(accounts.email.label).fill('nimali.chandrasekara.rathnayake@department.example.com')
      await page.getByRole('button', { name: accounts.steps.sendCode }).click()
      await expect(page.getByLabel(accounts.code.email.label)).toBeFocused()
      await expectFitsAndIsAccessible(page)

      me.email = 'nimali.chandrasekara.rathnayake@department.example.com'
      await answer(page, 'me/email', 200, me)
      await page.getByLabel(accounts.code.email.label).fill('123456')
      await page.getByRole('button', { name: accounts.code.check }).click()
      await expect(page.getByText(accounts.email.saved)).toBeFocused()
      await expect(page.getByRole('checkbox', { name: notifications.NEW_ACCESS_REQUEST.email })).toBeChecked()
      await expectFitsAndIsAccessible(page)
    })

    test('deleting the account, the data download and the way back fit the screen and are accessible', async ({ page }) => {
      const me = { id: 'a', phone: '+94771234567', displayName: 'Nimali', language: code, roles: [], email: null }
      await answer(page, 'me', 200, me)
      await page.route('**/api/v1/me/consents', (route) => route.fulfill({ json: [] }))
      await answer(page, 'me/data-export', 200, { state: 'READY', availableUntil: '2027-01-22T04:30:00Z' })
      await page.goto('/settings')
      await expect(page.getByRole('link', { name: accounts.data.download })).toBeVisible()

      await page.getByRole('button', { name: accounts.deletion.start, exact: true }).click()
      await expect(page.getByLabel(accounts.password.label, { exact: true })).toBeFocused()
      await expectFitsAndIsAccessible(page)

      await answer(page, 'me/deletion', 422, { code: 'PASSWORD_NOT_CORRECT' })
      await page.getByRole('button', { name: accounts.deletion.confirm }).click()
      await expect(page.getByRole('alert').filter({ hasText: /./ })).toBeVisible()
      await expectFitsAndIsAccessible(page)

      await answer(page, 'me/deletion', 200, { ...me, deletionAt: '2027-01-29T04:30:00Z' })
      await page.getByRole('button', { name: accounts.deletion.confirm }).click()
      await expect(page.getByRole('heading', { level: 1 })).toHaveText(accounts.leaving.title)
      await expect(page.getByRole('main')).toBeFocused()
      await expectFitsAndIsAccessible(page)

      await answer(page, 'me/deletion', 200, { ...me, deletionAt: null })
      await page.getByRole('button', { name: accounts.leaving.keep }).click()
      await expect(page.getByRole('heading', { level: 1 })).toHaveText(accounts.settings.title)
    })

    test('the notifications fit the screen and are accessible', async ({ page }) => {
      await answer(page, 'me', 200, { id: 'a', phone: '+94771234567', displayName: 'Nimali', language: code, roles: [] })
      const items = ['a', 'b'].map((id) => ({ id, template: 'NEW_ACCESS_REQUEST', values: {}, createdAt: '2026-12-30T04:30:00Z' }))
      await page.route('**/api/v1/notifications', (route) => route.fulfill({ json: { items, nextCursor: 'c' } }))
      await page.goto('/notifications')
      await expect(page.getByText(notifications.NEW_ACCESS_REQUEST.text)).toHaveCount(2)
      await expect(page.getByRole('button', { name: notifications.showMore })).toBeVisible()
      await expectFitsAndIsAccessible(page)
    })

    test('the data requests fit the screen and are accessible, and so do the codes before them', async ({ page }) => {
      const account = '0197f3a2-6c1e-7b3a-9d52-1f0e8a7c4b21'
      await answer(page, 'me', 200, { id: 'a', phone: '+94771234567', displayName: 'Nimali', language: code, roles: ['ADMIN'] })
      await answer(page, 'admin/data-requests', 403, { code: 'SECOND_FACTOR_REQUIRED' })
      await page.goto('/')
      await page.getByRole('link', { name: accounts.menu.administration }).click()
      await expect(page.getByRole('heading', { level: 1 })).toHaveText(accounts.secondFactor.title)
      await expectFitsAndIsAccessible(page)

      await answer(page, 'admin/second-factor', 422, { code: 'SECOND_FACTOR_NOT_CORRECT' })
      await page.getByLabel(accounts.secondFactor.label).fill('123456')
      await page.getByRole('button', { name: accounts.code.check }).click()
      await expect(page.getByRole('alert')).not.toBeEmpty()
      await expectFitsAndIsAccessible(page)

      await answer(page, 'admin/second-factor', 204)
      const request = { account, requestedAt: '2026-12-10T04:30:00Z', dueAt: '2026-12-25T04:30:00Z' }
      const items = [
        { ...request, kind: 'DELETION', late: true },
        { ...request, kind: 'DOWNLOAD', late: false },
      ]
      await answer(page, 'admin/data-requests', 200, { items, nextCursor: 'next' })
      await page.getByRole('button', { name: accounts.code.check }).click()
      await expect(page.getByRole('heading', { level: 1 })).toHaveText(accounts.dataRequests.title)
      await expect(page.getByRole('main')).toBeFocused()
      await expectFitsAndIsAccessible(page)

      const first = page.getByRole('listitem').first()
      await first.getByRole('button').click()
      await expect(page.getByLabel(accounts.dataRequests.reason)).toBeFocused()
      await answer(page, `admin/data-requests/${account}/holder`, 400, VALIDATION_FAILED('reason'))
      await first.getByRole('button').click()
      await expect(page.getByText(accounts.dataRequests.reasonInvalid)).toBeVisible()
      await expectFitsAndIsAccessible(page)

      const displayName = 'Wijesundara Mudiyanselage Nimali Chandrasekara-Rathnayake'
      await answer(page, `admin/data-requests/${account}/holder`, 200, { displayName, phone: '+94771234567' })
      await first.getByRole('button').click()
      await expect(page.getByText(displayName)).toBeVisible()
      await expectFitsAndIsAccessible(page)
    })

    test('a visitor can read the terms', async ({ page }) => {
      await page.goto('/terms')
      await expect(page.getByRole('heading', { level: 2 })).toHaveCount(4)
      await expectFitsAndIsAccessible(page)
    })

    test('the login fits the screen and is accessible, and so does the home page after it', async ({ page }) => {
      await page.goto('/log-in')
      await expect(page.getByRole('heading', { level: 1 })).toHaveText(accounts.logIn.title)
      await expectFitsAndIsAccessible(page)

      const me = {
        id: '0197f3a2-6c1e-7b3a-9d52-1f0e8a7c4b21',
        phone: '+94771234567',
        displayName: 'Wijesundara Mudiyanselage Nimali Chandrasekara-Rathnayake',
        language: code,
        roles: [],
      }
      await answer(page, 'auth/login', 200, me)
      await answer(page, 'me', 200, me)
      await page.getByLabel(accounts.phone.label).fill('0771234567')
      await page.getByLabel(accounts.password.label, { exact: true }).fill('long enough 1')
      await page.getByRole('button', { name: accounts.menu.logIn }).click()

      await expect(page.getByRole('button', { name: accounts.menu.logOut })).toBeVisible()
      await expect(page.getByRole('heading', { level: 1 })).toContainText('Nimali')
      await expectFitsAndIsAccessible(page)
    })
  })
}
