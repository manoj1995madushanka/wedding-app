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
      await page.getByRole('button', { name: accounts.signUp.sendCode }).click()
      await expect(page.getByText(accounts.phone.invalid)).toBeVisible()
      await expectFitsAndIsAccessible(page)

      await answer(page, 'auth/codes', 204)
      await page.getByLabel(accounts.phone.label).fill('077 123 4567')
      await page.getByRole('button', { name: accounts.signUp.sendCode }).click()
      await expect(page.getByLabel(accounts.code.label)).toBeFocused()
      await expectFitsAndIsAccessible(page)

      await answer(page, 'auth/codes/check', 422, { code: 'CODE_NOT_VALID' })
      await page.getByLabel(accounts.code.label).fill('000000')
      await page.getByRole('button', { name: accounts.signUp.checkCode }).click()
      await expect(page.getByRole('alert')).not.toBeEmpty()
      await expectFitsAndIsAccessible(page)

      await answer(page, 'auth/codes/check', 204)
      await page.getByRole('button', { name: accounts.signUp.checkCode }).click()
      await expect(page.getByLabel(accounts.name.label)).toBeFocused()
      await expectFitsAndIsAccessible(page)

      await answer(page, 'auth/register', 400, VALIDATION_FAILED('displayName', 'password', 'adult'))
      await page.getByRole('button', { name: accounts.signUp.create }).click()
      await expect(page.getByText(accounts.adult.invalid)).toBeVisible()
      await expect(page.getByLabel(accounts.name.label)).toBeFocused()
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
