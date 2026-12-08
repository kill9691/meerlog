import { LANGUAGES, setLanguage, t, useLanguage } from '../../i18n';
import { Select } from './Select';

export function LanguageSelect() {
  const language = useLanguage();
  return (
    <Select
      size="small"
      aria-label={t('language.label')}
      value={language}
      onChange={(event) => setLanguage(event.target.value)}
    >
      {LANGUAGES.map(({ code, name }) => (
        <option key={code} value={code} lang={code}>
          {name}
        </option>
      ))}
    </Select>
  );
}
