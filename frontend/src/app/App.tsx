import { createBrowserRouter, Navigate, RouterProvider, useParams } from 'react-router';
import { AgentBuilderScreen } from '@/screens/agent-builder/AgentBuilderScreen';
import { AiHubScreen } from '@/screens/ai-hub/AiHubScreen';
import { AskDepartmentScreen } from '@/screens/ask-department/AskDepartmentScreen';
import { AssessmentScreen } from '@/screens/assessment/AssessmentScreen';
import { BidManagementScreen } from '@/screens/bid-management/BidManagementScreen';
import { BidWorkspaceScreen } from '@/screens/bid-workspace/BidWorkspaceScreen';
import { OverviewTab } from '@/screens/bid-workspace/OverviewTab';
import { PlanTab } from '@/screens/bid-workspace/PlanTab';
import { DocsTab } from '@/screens/bid-workspace/DocsTab';
import { MatrixTab } from '@/screens/bid-workspace/MatrixTab';
import { RiskTab } from '@/screens/bid-workspace/RiskTab';
import { ResultTab } from '@/screens/bid-workspace/ResultTab';
import { HistoryTab } from '@/screens/bid-workspace/HistoryTab';
import { CompanyProfileScreen } from '@/screens/company-profile/CompanyProfileScreen';
import { DepartmentsScreen } from '@/screens/departments/DepartmentsScreen';
import { DossierApprovalScreen } from '@/screens/dossier-approval/DossierApprovalScreen';
import { DossierBoardScreen } from '@/screens/dossier-board/DossierBoardScreen';
import { DossierUploadScreen } from '@/screens/dossier-upload/DossierUploadScreen';
import { HubListScreen } from '@/screens/hub-list/HubListScreen';
import { HubSetupScreen } from '@/screens/hub-setup/HubSetupScreen';
import { LoginScreen } from '@/screens/login/LoginScreen';
import { ProfileScreen } from '@/screens/profile/ProfileScreen';
import { RecommendationScreen } from '@/screens/recommendation/RecommendationScreen';
import { RegisterScreen } from '@/screens/register/RegisterScreen';
import { RequirementReviewScreen } from '@/screens/requirement-review/RequirementReviewScreen';
import { RiskRadarScreen } from '@/screens/risk-radar/RiskRadarScreen';
import { TenderDetailScreen } from '@/screens/tender-detail/TenderDetailScreen';
import { TenderListScreen } from '@/screens/tender-list/TenderListScreen';
import { TovabotScreen } from '@/screens/tovabot/TovabotScreen';
import { AdminOnly, GuestOnly, SignedInLayout } from './guards';
import { TenderLayout } from './TenderLayout';

/** Đường dẫn cũ của màn duyệt, nay là tab Duyệt nội bộ của gói. */
function ApprovalRedirect() {
  const { bidId = '' } = useParams();
  return <Navigate to={`/bids/${bidId}/approve`} replace />;
}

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
      {
        path: '/tenders/:tenderId',
        element: <TenderLayout />,
        children: [
          { index: true, element: <TenderDetailScreen /> },
          { path: 'assessment', element: <AssessmentScreen /> },
          { path: 'recommendation', element: <RecommendationScreen /> },
          { path: 'requirements', element: <RequirementReviewScreen /> },
        ],
      },
      { path: '/tenders/:tenderId/dossier', element: <DossierBoardScreen /> },
      {
        path: '/tenders/:tenderId/dossier/upload',
        element: <DossierUploadScreen />,
      },
      { path: '/dossiers/:bidId/approval', element: <ApprovalRedirect /> },
      {
        path: '/bao-som',
        element: <Navigate to="/tenders?view=early" replace />,
      },
      {
        path: '/taste-profile',
        element: <Navigate to="/tenders?dialog=taste" replace />,
      },
      { path: '/bids', element: <BidManagementScreen /> },
      {
        path: '/bids/:bidId',
        element: <BidWorkspaceScreen />,
        children: [
          { index: true, element: <OverviewTab /> },
          { path: 'plan', element: <PlanTab /> },
          { path: 'docs', element: <DocsTab /> },
          { path: 'matrix', element: <MatrixTab /> },
          { path: 'risk', element: <RiskTab /> },
          { path: 'approve', element: <DossierApprovalScreen /> },
          { path: 'result', element: <ResultTab /> },
          { path: 'history', element: <HistoryTab /> },
        ],
      },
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
