import { beforeEach, describe, expect, it, vi } from 'vitest'

/** Starts the app's language as a new visit would. */
async function visit({ browser, saved }: { browser: string[]; saved?: string }) {
  localStorage.clear()
  if (saved) {
    localStorage.setItem('language', saved)
  }
  vi.spyOn(navigator, 'languages', 'get').mockReturnValue(browser)
  const i18n = await import('./i18n.ts')
  await i18n.startI18n()
  return i18n
}

beforeEach(() => {
  vi.resetModules()
  vi.restoreAllMocks()
})

describe('language of a visit', () => {
  it.each([
    { browser: ['si-LK', 'en'], language: 'si', why: 'the browser asks for it' },
    { browser: ['fr', 'si'], language: 'si', why: 'it is the first one we have' },
    { browser: ['fr'], language: 'en', why: 'we have none the browser asks for' },
    { browser: ['en'], saved: 'si', language: 'si', why: 'the person chose it before' },
    { browser: ['si'], saved: 'xx', language: 'si', why: 'the saved one no longer exists' },
  ])('is $language because $why', async ({ browser, saved, language }) => {
    await visit({ browser, saved })

    expect(document.documentElement.lang).toBe(language)
  })

  it('stays the chosen one on the next visit', async () => {
    const { changeLanguage } = await visit({ browser: ['en'] })

    await changeLanguage('si')

    expect(document.documentElement.lang).toBe('si')
    expect(localStorage.getItem('language')).toBe('si')
  })

  it('works when the browser blocks storage', async () => {
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
      throw new DOMException('Blocked', 'SecurityError')
    })
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new DOMException('Blocked', 'SecurityError')
    })
    const { changeLanguage } = await visit({ browser: ['en'] })

    await changeLanguage('si')

    expect(document.documentElement.lang).toBe('si')
  })
})
