import { useTranslation } from 'react-i18next'
import { changeLanguage, languages } from '../i18n/i18n.ts'

export function LanguageSwitcher() {
  const { t, i18n } = useTranslation()
  return (
    <div role="group" aria-label={t('language')} className="flex flex-wrap gap-1">
      {languages.map((code) => {
        const current = code === i18n.language
        return (
          <button
            key={code}
            type="button"
            lang={code}
            aria-pressed={current}
            onClick={() => changeLanguage(code)}
            // The device's own font is enough for one word. Our Sinhala font is 125 KB.
            className={`min-h-11 rounded-lg px-3 font-system ${
              current ? 'bg-brand-soft font-semibold text-brand' : 'text-ink-soft hover:bg-brand-soft'
            }`}
          >
            {t('languageName', { lng: code })}
          </button>
        )
      })}
    </div>
  )
}
