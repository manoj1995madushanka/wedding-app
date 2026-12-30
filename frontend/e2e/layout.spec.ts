import { gzipSync } from 'node:zlib'
import { expect } from '@playwright/test'
import { brokenControls, expectFitsAndIsAccessible, languages, pageIsWiderThanScreen, test } from './page.ts'

const LONG_WORD = 'විශ්වවිද්‍යාලයාධිපතිවරුන්ගේසම්බන්ධීකරණකාර්යාලයාධිකාරීවරුන්ගේ'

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
        await expectFitsAndIsAccessible(page)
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

  // Backwards through the links for visitors, then the language buttons, however many there are.
  for (const address of ['/sign-up', '/log-in']) {
    await page.keyboard.press('Shift+Tab')
    await expect(page.locator(`header a[href="${address}"]`)).toBeFocused()
  }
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
