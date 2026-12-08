import { compact } from 'lodash-es';

export function classes(...names: (string | false | undefined)[]) {
  return compact(names).join(' ');
}
