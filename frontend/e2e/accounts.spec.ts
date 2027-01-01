import { expect } from '@playwright/test'
import { answer, expectFitsAndIsAccessible, languages, test } from './page.ts'

const VALIDATION_FAILED = (...fields: string[]) => ({
  code: 'VALIDATION_FAILED',
  errors: fields.map((field) => ({ field, code: 'INVALID' })),
})

for (const { code, accounts } of languages) {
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
      await expect(page.getByLabel(accounts.code.label)).toBeFocused()
      await expectFitsAndIsAccessible(page)

      await answer(page, 'auth/codes/check', 422, { code: 'CODE_NOT_VALID' })
      await page.getByLabel(accounts.code.label).fill('000000')
      await page.getByRole('button', { name: accounts.code.check }).click()
      await expect(page.getByRole('alert')).not.toBeEmpty()
      await expectFitsAndIsAccessible(page)

      await answer(page, 'auth/codes/check', 204)
      await page.getByRole('button', { name: accounts.code.check }).click()
      await expect(page.getByLabel(accounts.name.label)).toBeFocused()
      await expectFitsAndIsAccessible(page)

      await answer(page, 'auth/register', 400, VALIDATION_FAILED('displayName', 'password', 'adult'))
      await page.getByRole('button', { name: accounts.signUp.create }).click()
      await expect(page.getByText(accounts.adult.invalid)).toBeVisible()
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
      await page.getByLabel(accounts.code.label).fill('123456')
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

      await expect(page.getByLabel(accounts.code.label)).toBeFocused()
      await expect(page.getByRole('heading', { level: 1 })).toHaveText(accounts.newDevice.title)
      await expectFitsAndIsAccessible(page)
    })

    test('the list of devices fits the screen and is accessible', async ({ page }) => {
      await answer(page, 'me', 200, { id: 'a', phone: '+94771234567', displayName: 'Nimali', language: code })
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

    test('the login fits the screen and is accessible, and so does the home page after it', async ({ page }) => {
      await page.goto('/log-in')
      await expect(page.getByRole('heading', { level: 1 })).toHaveText(accounts.logIn.title)
      await expectFitsAndIsAccessible(page)

      const me = {
        id: '0197f3a2-6c1e-7b3a-9d52-1f0e8a7c4b21',
        phone: '+94771234567',
        displayName: 'Wijesundara Mudiyanselage Nimali Chandrasekara-Rathnayake',
        language: code,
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
