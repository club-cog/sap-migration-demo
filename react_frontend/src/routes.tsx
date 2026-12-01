import { Navigate, useRoutes } from 'react-router';
import Layout from './components/Layout';
import InventoryPage from './pages/InventoryPage';
import OrdersPage from './pages/OrdersPage';
import VendorsPage from './pages/VendorsPage';

export default function AppRoutes() {
  return useRoutes([
    {
      path: '/',
      element: <Layout />,
      children: [
        { index: true, element: <Navigate to="/inventory" replace /> },
        { path: 'inventory', element: <InventoryPage /> },
        { path: 'vendors', element: <VendorsPage /> },
        { path: 'orders', element: <OrdersPage /> },
        { path: '*', element: <Navigate to="/inventory" replace /> },
      ],
    },
  ]);
}
