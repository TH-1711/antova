import { createBrowserRouter, Navigate, RouterProvider } from 'react-router';
import { AgentBuilderScreen } from '@/screens/agent-builder/AgentBuilderScreen';
import { AiHubScreen } from '@/screens/ai-hub/AiHubScreen';
import { AskDepartmentScreen } from '@/screens/ask-department/AskDepartmentScreen';
import { AssessmentScreen } from '@/screens/assessment/AssessmentScreen';
import { BidManagementScreen } from '@/screens/bid-management/BidManagementScreen';
import { BidWorkspaceScreen } from '@/screens/bid-workspace/BidWorkspaceScreen';
import { CompanyProfileScreen } from '@/screens/company-profile/CompanyProfileScreen';
import { DepartmentsScreen } from '@/screens/departments/DepartmentsScreen';
import { DossierApprovalScreen } from '@/screens/dossier-approval/DossierApprovalScreen';
import { DossierBoardScreen } from '@/screens/dossier-board/DossierBoardScreen';
import { DossierUploadScreen } from '@/screens/dossier-upload/DossierUploadScreen';
import { HubListScreen } from '@/screens/hub-list/HubListScreen';
import { HubSetupScreen } from '@/screens/hub-setup/HubSetupScreen';
import { LoginScreen } from '@/screens/login/LoginScreen';
import { ProfileScreen } from '@/screens/profile/ProfileScreen';
import { RegisterScreen } from '@/screens/register/RegisterScreen';
import { RequirementReviewScreen } from '@/screens/requirement-review/RequirementReviewScreen';
import { RiskRadarScreen } from '@/screens/risk-radar/RiskRadarScreen';
import { TenderDetailScreen } from '@/screens/tender-detail/TenderDetailScreen';
import { TenderListScreen } from '@/screens/tender-list/TenderListScreen';
import { TovabotScreen } from '@/screens/tovabot/TovabotScreen';
import { AdminOnly, GuestOnly, SignedInLayout } from './guards';

// Mỗi screen một route. Thêm screen: tạo thư mục trong src/screens rồi khai báo ở đây.
const router = createBrowserRouter([
  {
    element: <GuestOnly />,
    children: [
      { path: '/login', element: <LoginScreen /> },
      { path: '/register', element: <RegisterScreen /> },
    ],
  },
  {
    element: <SignedInLayout />,
    children: [
      { path: '/tovabot', element: <TovabotScreen /> },
      { path: '/tenders', element: <TenderListScreen /> },
      { path: '/tenders/:tenderId', element: <TenderDetailScreen /> },
      { path: '/tenders/:tenderId/requirements', element: <RequirementReviewScreen /> },
      { path: '/tenders/:tenderId/dossier', element: <DossierBoardScreen /> },
      { path: '/tenders/:tenderId/dossier/upload', element: <DossierUploadScreen /> },
      { path: '/dossiers/:bidId/approval', element: <DossierApprovalScreen /> },
      { path: '/bao-som', element: <Navigate to="/tenders?view=early" replace /> },
      { path: '/taste-profile', element: <Navigate to="/tenders?dialog=taste" replace /> },
      { path: '/tenders/:tenderId/assessment', element: <AssessmentScreen /> },
      { path: '/bids', element: <BidManagementScreen /> },
      { path: '/bids/:bidId', element: <BidWorkspaceScreen /> },
      { path: '/dossiers', element: <Navigate to="/bids" replace /> },
      {
        element: <AdminOnly />,
        children: [
          { path: '/company', element: <CompanyProfileScreen /> },
          { path: '/departments', element: <DepartmentsScreen /> },
          { path: '/ai-hub/new', element: <HubSetupScreen /> },
        ],
      },
      { path: '/profile', element: <ProfileScreen /> },
      { path: '/risk-radar', element: <RiskRadarScreen /> },
      { path: '/ai-hub', element: <HubListScreen /> },
      { path: '/ai-hub/:bidId', element: <AiHubScreen /> },
      { path: '/ai-hub/agents', element: <AgentBuilderScreen /> },
      { path: '/ai-hub/ask', element: <AskDepartmentScreen /> },
    ],
  },
  { path: '*', element: <Navigate to="/tenders" replace /> },
]);

export function App() {
  return <RouterProvider router={router} />;
}
