import { BrowserRouter } from 'react-router';
import AppProviders from './AppProviders';
import AppRoutes from './routes';

export default function App() {
  return (
    <AppProviders>
      <BrowserRouter>
        <AppRoutes />
      </BrowserRouter>
    </AppProviders>
  );
}
