import styles from './control.module.scss';

export type ControlWidth = 'auto' | 'full';
export type ControlSize = 'small' | 'medium';

export function widthClass(width: ControlWidth) {
  switch (width) {
    case 'auto':
      return undefined;
    case 'full':
      return styles.full;
  }
}

export function sizeClass(size: ControlSize) {
  switch (size) {
    case 'small':
      return styles.small;
    case 'medium':
      return undefined;
  }
}
