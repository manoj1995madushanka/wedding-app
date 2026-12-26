import { describe, expect, it } from 'vitest'

type Texts = { [key: string]: string | Texts }

// Every folder in src/i18n is a language. A new one is checked without changing this file.
const files = import.meta.glob<Texts>('./*/*.json', { eager: true, import: 'default' })

/** "common.json home.title {{name}}": one line per text, with the values it needs. */
function describeTexts(file: string, texts: Texts, path: string[] = []): string[] {
  return Object.entries(texts).flatMap(([key, value]) => {
    const here = [...path, key]
    if (typeof value !== 'string') {
      return describeTexts(file, value, here)
    }
    const values = [...value.matchAll(/{{.*?}}/g)].map(String).sort()
    return [file, here.join('.'), ...values].join(' ')
  })
}

const languages = new Map<string, string[]>()
for (const [path, texts] of Object.entries(files)) {
  const [, language, file] = path.split('/') as [string, string, string]
  languages.set(language, [...(languages.get(language) ?? []), ...describeTexts(file, texts)])
}
const everyText = [...new Set([...languages.values()].flat())].sort()

describe('translations', () => {
  it('exist in English and Sinhala', () => {
    expect([...languages.keys()]).toEqual(expect.arrayContaining(['en', 'si']))
  })

  it.each([...languages])('%s has every text the other languages have', (_language, texts) => {
    expect(texts.toSorted()).toEqual(everyText)
  })

  it('are never empty', () => {
    expect(JSON.stringify(files)).not.toMatch(/:"\s*"/)
  })
})
