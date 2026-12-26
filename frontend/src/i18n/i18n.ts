import i18next, { type Resource, type ResourceLanguage } from 'i18next'
import { initReactI18next } from 'react-i18next'

type Texts = ResourceLanguage[string]

// Each folder here is a language. To add one, add a folder: nothing else lists them.
// All texts come with the app, about 1 KB for each language, so a language is never missing or half loaded.
const files = import.meta.glob<Texts>('./*/*.json', { eager: true, import: 'default' })

const FALLBACK = 'en'
const STORAGE_KEY = 'language'

const resources: Resource = {}
for (const [path, texts] of Object.entries(files)) {
  const [, code, file] = path.split('/') as [string, string, string]
  resources[code] = { ...resources[code], [file.replace('.json', '')]: texts }
}

/** The code of every language. */
export const languages = Object.keys(resources)

/** Sets up the person's language. Wait for it before showing anything. */
export async function startI18n() {
  i18next.on('languageChanged', (code) => {
    document.documentElement.lang = code
  })
  await i18next.use(initReactI18next).init({
    resources,
    lng: firstLanguage(),
    fallbackLng: false, // a test makes sure no text is missing
    defaultNS: 'common',
    interpolation: { escapeValue: false }, // React does this
  })
}

export async function changeLanguage(code: string) {
  await i18next.changeLanguage(code)
  try {
    localStorage.setItem(STORAGE_KEY, code)
  } catch {
    // Storage is blocked. The choice lasts until the page is closed.
  }
}

function firstLanguage() {
  const wanted = [savedLanguage(), ...navigator.languages.map((tag) => tag.split('-')[0])]
  return wanted.find((code) => code && languages.includes(code)) ?? FALLBACK
}

function savedLanguage() {
  try {
    return localStorage.getItem(STORAGE_KEY)
  } catch {
    return null
  }
}
