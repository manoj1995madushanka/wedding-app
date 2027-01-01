import { readdirSync, readFileSync } from 'node:fs'
import AxeBuilder from '@axe-core/playwright'
import { expect, type Page, test as base } from '@playwright/test'

const folder = new URL('../src/i18n/', import.meta.url)
export const languages = readdirSync(folder, { withFileTypes: true })
  .filter((entry) => entry.isDirectory())
  .map(({ name: code }) => ({ code, texts: read(code, 'common'), accounts: read(code, 'accounts'), notifications: read(code, 'notifications') }))

function read(code: string, file: string) {
  return JSON.parse(readFileSync(new URL(`${code}/${file}.json`, folder), 'utf8'))
}

/** No backend runs during these tests, so each one answers the calls it needs. By default the person is a visitor. */
export const test = base.extend<{ visitor: void }>({
  visitor: [
    async ({ page }, use) => {
      await answer(page, 'me', 401, { code: 'UNAUTHORIZED' })
      await use()
    },
    { auto: true },
  ],
})

export async function answer(page: Page, call: string, status: number, body?: object) {
  await page.route(`**/api/v1/${call}`, (route) => route.fulfill(body ? { status, json: { status, ...body } } : { status }))
}

/** The names of buttons and links whose text is cut off, or that leave the screen. */
export function brokenControls(page: Page) {
  return page.locator('main, header').locator('a, button, input:not([type=radio], [type=checkbox])').evaluateAll((controls) =>
    controls
      .filter((control) => {
        const { left, right } = control.getBoundingClientRect()
        return (
          control.scrollWidth > control.clientWidth ||
          control.scrollHeight > control.clientHeight ||
          left < 0 ||
          right > document.documentElement.clientWidth
        )
      })
      .map((control) => control.textContent),
  )
}

export function pageIsWiderThanScreen(page: Page) {
  return page.evaluate(() => document.documentElement.scrollWidth > document.documentElement.clientWidth)
}

/** Nothing is cut off or too wide, and axe finds no problem (WCAG 2.2 AA). */
export async function expectFitsAndIsAccessible(page: Page) {
  await page.evaluate(() => document.fonts.ready)
  expect(await pageIsWiderThanScreen(page)).toBe(false)
  expect(await brokenControls(page)).toEqual([])
  const { violations } = await new AxeBuilder({ page })
    .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'])
    .analyze()
  expect(violations).toEqual([])
}
