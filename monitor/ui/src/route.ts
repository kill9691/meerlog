import { omitBy } from 'lodash-es';
import { useSyncExternalStore } from 'react';

export type Query = Record<string, string>;

function subscribe(onChange: () => void) {
  window.addEventListener('popstate', onChange);
  return () => window.removeEventListener('popstate', onChange);
}

export function useRoute() {
  const url = useSyncExternalStore(
    subscribe,
    () => window.location.pathname + window.location.search,
  );
  const [path, search] = url.split('?');
  const [page, id] = path.slice(1).split('/');
  const query: Query = Object.fromEntries(new URLSearchParams(search));
  return { page: page || 'dashboard', id, query };
}

export function navigate(url: string) {
  window.history.pushState(null, '', url);
  window.dispatchEvent(new PopStateEvent('popstate'));
  window.scrollTo(0, 0);
}

export function replaceUrl(url: string) {
  window.history.replaceState(null, '', url);
  window.dispatchEvent(new PopStateEvent('popstate'));
}

export function followLinkWithoutReload(event: MouseEvent) {
  const link = event.target instanceof Element && event.target.closest('a');
  const opensElsewhere =
    event.button !== 0 || event.ctrlKey || event.metaKey || event.shiftKey || event.altKey;
  if (!link || opensElsewhere || link.origin !== window.location.origin) {
    return;
  }
  event.preventDefault();
  navigate(link.href);
}

export function toSearch(query: Query) {
  return new URLSearchParams(omitBy(query, (value) => value === '')).toString();
}

export function logsLink(query: Query) {
  return `/logs?${toSearch(query)}`;
}
