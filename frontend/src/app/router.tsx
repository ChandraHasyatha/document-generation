import { createBrowserRouter } from 'react-router-dom';
import { AppLayout } from '../components/AppLayout';
import { DashboardPage } from '../pages/DashboardPage';
import { DocumentDetailsPage } from '../pages/DocumentDetailsPage';
import { DocumentHistoryPage } from '../pages/DocumentHistoryPage';
import { GenerateDocumentPage } from '../pages/GenerateDocumentPage';
import { TemplatesPage } from '../pages/TemplatesPage';
import { NotFoundPage } from '../pages/NotFoundPage';

export const router = createBrowserRouter([
  {
    element: <AppLayout />,
    children: [
      { path: '/', element: <DashboardPage /> },
      { path: '/templates', element: <TemplatesPage /> },
      { path: '/generate', element: <GenerateDocumentPage /> },
      { path: '/documents', element: <DocumentHistoryPage /> },
      { path: '/documents/:id', element: <DocumentDetailsPage /> },
      { path: '*', element: <NotFoundPage /> },
    ],
  },
]);
