// P-11.1 – Sayfa adresleri: hangi adres hangi sayfayı açar
import { createBrowserRouter } from 'react-router';
import SetupPage from './pages/SetupPage.jsx';

export const router = createBrowserRouter([{ path: '/', element: <SetupPage /> }]);
