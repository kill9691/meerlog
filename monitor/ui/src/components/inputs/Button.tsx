import type { ComponentProps } from 'react';
import { classes } from '../classes';
import styles from './Button.module.scss';

export type ButtonVariant = 'primary' | 'outlined' | 'danger' | 'ghost' | 'link';

type ButtonProps = ComponentProps<'button'> & { variant?: ButtonVariant };
type ButtonLinkProps = ComponentProps<'a'> & { variant?: ButtonVariant };

function variantClass(variant: ButtonVariant) {
  switch (variant) {
    case 'primary':
      return undefined;
    case 'outlined':
      return styles.outlined;
    case 'danger':
      return styles.danger;
    case 'ghost':
      return styles.ghost;
    case 'link':
      return styles.link;
  }
}

export function Button({ variant = 'primary', type = 'button', className, ...props }: ButtonProps) {
  return (
    <button
      type={type}
      className={classes(styles.button, variantClass(variant), className)}
      {...props}
    />
  );
}

export function ButtonLink({
  variant = 'primary',
  className,
  children,
  ...props
}: ButtonLinkProps) {
  return (
    <a className={classes(styles.button, variantClass(variant), className)} {...props}>
      {children}
    </a>
  );
}
