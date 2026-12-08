import { QueryClientProvider } from '@tanstack/react-query';
import { StrictMode } from 'react';
import './styles/global.scss';
import { createRoot } from 'react-dom/client';
import { queryClient } from './api/queryClient';
import { App } from './App';
import { followLinkWithoutReload } from './route';

document.addEventListener('click', followLinkWithoutReload);

createRoot(document.getElementById('root')!).render(
  <StrictMode>
    <QueryClientProvider client={queryClient}>
      <App />
    </QueryClientProvider>
  </StrictMode>,
);
