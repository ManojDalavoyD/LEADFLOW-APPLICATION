import UserDirectoryPanel from '../../components/UserDirectoryPanel';
import { ROLES } from '../../types/constants';

export default function MarketingTeamPage() {
  return (
    <UserDirectoryPanel
      title="Marketing Department Team"
      subtitle="Create Campaign Manager and Sales Agent accounts and view department staff."
      allowedCreateRoles={[ROLES.CAMPAIGN_MANAGER, ROLES.SALES_AGENT]}
      roleFilterOptions={[ROLES.CAMPAIGN_MANAGER, ROLES.SALES_AGENT]}
      extraColumns={[
        {
          key: 'managerName',
          header: 'Reports To',
          render: (row) => row.managerName || '—',
        },
      ]}
    />
  );
}
