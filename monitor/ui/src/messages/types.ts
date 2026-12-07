import type { en } from './en';

export type PluralMessage = { readonly [rule in Intl.LDMLPluralRule]?: string } & {
  readonly other: string;
};

export type Message = string | PluralMessage;

export type MessageKey = keyof typeof en;

export type Translation = { readonly [Key in MessageKey]: Message };
