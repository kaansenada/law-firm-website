import { StrictMode } from 'react';
import { createRoot } from 'react-dom/client';
import { BrowserRouter } from 'react-router';
import '@fontsource/source-serif-4/600.css';
import '../../public-web/src/styles/tokens.css';
import '../../public-web/src/styles/base.css';
import '../../public-web/src/styles/components.css';
import './styles/app.css';
import App from './App';

const root = document.getElementById('root');
if (!root) throw new Error('index.html has no #root element');

createRoot(root).render(
  <StrictMode>
    <BrowserRouter>
      <App />
    </BrowserRouter>
  </StrictMode>,
);
