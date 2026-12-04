import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { App } from './App';
import { followLinkWithoutReload } from './route';
import './styles.css';

document.addEventListener('click', followLinkWithoutReload);

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <App />
  </StrictMode>,
);
