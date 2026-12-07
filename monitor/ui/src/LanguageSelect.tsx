import { LANGUAGES, setLanguage, t, useLanguage } from './i18n';

export function LanguageSelect() {
  const language = useLanguage();
  return (
    <select
      className="language"
      aria-label={t('language.label')}
      value={language}
      onChange={(event) => setLanguage(event.target.value)}
    >
      {LANGUAGES.map(({ code, name }) => (
        <option key={code} value={code} lang={code}>
          {name}
        </option>
      ))}
    </select>
  );
}
