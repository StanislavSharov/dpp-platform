import { createBrowserRouter, RouterProvider } from 'react-router';
import { AppRoutes } from './AppRouter';

// One router instance, including in StrictMode. Data routing enables Back/Forward blocking.
const router = createBrowserRouter([{ path: '*', element: <AppRoutes /> }]);
export function AppRouter() { return <RouterProvider router={router} />; }
