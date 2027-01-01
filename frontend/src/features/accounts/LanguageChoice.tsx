import type { ComponentProps } from 'react'
import { useTranslation } from 'react-i18next'
import { languages } from '../../i18n/i18n.ts'

type Props = {
  /** Gives each radio button its state, such as `checked` or `defaultChecked`. */
  input: (language: string) => Pick<ComponentProps<'input'>, 'checked' | 'defaultChecked' | 'onChange'>
}

/** In which language a person gets SMS and emails. */
export function LanguageChoice({ input }: Props) {
  const { t } = useTranslation(['accounts', 'common'])
  return (
    <fieldset>
      <legend className="font-semibold text-ink">{t('messageLanguage')}</legend>
      <div className="flex flex-wrap gap-x-6">
        {languages.map((language) => (
          <label key={language} lang={language} className="flex min-h-11 items-center gap-3 font-system text-ink">
            <input type="radio" name="language" value={language} className="size-6 accent-brand" {...input(language)} />
            {t('common:languageName', { lng: language })}
          </label>
        ))}
      </div>
    </fieldset>
  )
}
