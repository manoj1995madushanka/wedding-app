import { readdirSync, readFileSync } from 'node:fs'
import { gzipSync } from 'node:zlib'
import AxeBuilder from '@axe-core/playwright'
import { expect, type Page, test } from '@playwright/test'

const folder = new URL('../src/i18n/', import.meta.url)
const languages = readdirSync(folder, { withFileTypes: true })
  .filter((entry) => entry.isDirectory())
  .map(({ name: code }) => ({ code, texts: JSON.parse(readFileSync(new URL(`${code}/common.json`, folder), 'utf8')) }))

const LONG_WORD = 'විශ්වවිද්‍යාලයාධිපතිවරුන්ගේසම්බන්ධීකරණකාර්යාලයාධිකාරීවරුන්ගේ'

/** The names of buttons and links whose text is cut off, or that leave the screen. */
function brokenControls(page: Page) {
  return page.locator('main, header').locator('a, button').evaluateAll((controls) =>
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

function pageIsWiderThanScreen(page: Page) {
  return page.evaluate(() => document.documentElement.scrollWidth > document.documentElement.clientWidth)
}

for (const { code, texts } of languages) {
  test.describe(`in ${code}`, () => {
    test.use({ locale: code })

    for (const { address, title } of [
      { address: '/', title: texts.home.title },
      { address: '/nothing-here', title: texts.notFound.title },
    ]) {
      test(`${address} fits the screen and is accessible`, async ({ page }) => {
        await page.goto(address)
        await expect(page.getByRole('heading', { level: 1 })).toHaveText(title)
        await expect(page.locator('html')).toHaveAttribute('lang', code)
        await page.evaluate(() => document.fonts.ready)

        expect(await pageIsWiderThanScreen(page)).toBe(false)
        expect(await brokenControls(page)).toEqual([])
        const { violations } = await new AxeBuilder({ page })
          .withTags(['wcag2a', 'wcag2aa', 'wcag21a', 'wcag21aa', 'wcag22aa'])
          .analyze()
        expect(violations).toEqual([])
      })
    }
  })
}

test('a very long Sinhala word wraps inside a button', async ({ page }) => {
  await page.goto('/nothing-here')
  const button = page.getByRole('main').getByRole('link')
  const before = (await button.boundingBox())!.height

  await button.evaluate((element, word) => (element.textContent = word + word), LONG_WORD)

  expect(await brokenControls(page)).toEqual([])
  expect(await pageIsWiderThanScreen(page)).toBe(false)
  expect((await button.boundingBox())!.height).toBeGreaterThan(before)
})

test('everything works with the keyboard', async ({ page }) => {
  await page.goto('/nothing-here')
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible()

  await page.keyboard.press('Tab')
  const skip = page.locator('a[href="#content"]')
  await expect(skip).toBeFocused()
  await expect(skip).toBeInViewport({ ratio: 1 })
  await page.keyboard.press('Enter')
  await expect(page.getByRole('main')).toBeFocused()

  // Backwards through the language buttons, however many there are.
  const sinhala = page.getByRole('button', { name: 'සිංහල' })
  for (const { code } of languages.toReversed()) {
    await page.keyboard.press('Shift+Tab')
    await expect(page.locator(`header button[lang=${code}]`)).toBeFocused()
    if (code === 'si') {
      break
    }
  }
  await expect(sinhala).toHaveCSS('outline-style', 'solid')
  await page.keyboard.press('Enter')
  await expect(page.locator('html')).toHaveAttribute('lang', 'si')
  await expect(sinhala).toBeFocused()

  await skip.focus()
  await page.keyboard.press('Enter')
  await page.keyboard.press('Tab')
  await expect(page.getByRole('main').getByRole('link')).toBeFocused()
  await page.keyboard.press('Enter')
  await expect(page).toHaveURL('/')
})

test('the first screen needs less than 200 KB of compressed JavaScript', async ({ page }) => {
  const sizes: Promise<number>[] = []
  page.on('response', (response) => {
    if (response.headers()['content-type']?.includes('javascript')) {
      sizes.push(response.body().then((body) => gzipSync(body).length))
    }
  })
  await page.goto('/', { waitUntil: 'networkidle' })

  const total = (await Promise.all(sizes)).reduce((sum, size) => sum + size, 0)
  test.info().annotations.push({ type: 'size', description: `${total} bytes` })
  console.log(`First screen: ${(total / 1000).toFixed(1)} KB of compressed JavaScript in ${sizes.length} files`)
  expect(total).toBeGreaterThan(0)
  expect(total).toBeLessThan(200_000)
})

test('the Sinhala font is downloaded only for Sinhala pages', async ({ page }) => {
  const fonts: string[] = []
  page.on('request', (request) => {
    if (request.resourceType() === 'font') {
      fonts.push(request.url())
    }
  })
  await page.goto('/', { waitUntil: 'networkidle' })
  expect(fonts).toEqual([])

  await page.getByRole('button', { name: 'සිංහල' }).click()
  await expect.poll(() => fonts).toEqual([expect.stringContaining('sinhala-sinhala')])
})
