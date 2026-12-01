import { useState } from 'react';
import { updateUserStatusApi } from '../../api/usersApi';
import AlertBanner from '../../components/AlertBanner';
import UserDirectoryPanel from '../../components/UserDirectoryPanel';
import { useAuth } from '../../hooks/useAuth';
import { ROLES } from '../../types/constants';
import { getErrorMessage } from '../../utils/errorFormatter';

export default function AdminUsersPage() {
  const { user: currentUser } = useAuth();
  const [actionMessage, setActionMessage] = useState(null);
  const [busyId, setBusyId] = useState(null);
  const [refreshSignal, setRefreshSignal] = useState(0);

  const handleToggleStatus = async (targetUser) => {
    const nextActive = !targetUser.active;
    if (!nextActive && typeof window !== 'undefined' && !window.confirm(`Deactivate ${targetUser.email}?`)) {
      return;
    }

    setBusyId(targetUser.id);
    setActionMessage(null);
    try {
      await updateUserStatusApi(targetUser.id, nextActive);
      setActionMessage({
        variant: 'success',
        text: `${targetUser.email} is now ${nextActive ? 'active' : 'inactive'}.`,
      });
      setRefreshSignal((prev) => prev + 1);
    } catch (err) {
      setActionMessage({ variant: 'error', text: getErrorMessage(err, 'Unable to update user status.') });
    } finally {
      setBusyId(null);
    }
  };

  const extraColumns = [
    {
      key: 'managerName',
      header: 'Manager',
      render: (row) => row.managerName || '—',
    },
    {
      key: 'actions',
      header: 'Actions',
      render: (row) => {
        const isSelf = currentUser?.id === row.id;
        return (
          <button
            type="button"
            className="lf-btn lf-btn-secondary"
            disabled={isSelf || busyId === row.id}
            onClick={() => handleToggleStatus(row)}
          >
            {row.active ? 'Deactivate' : 'Activate'}
          </button>
        );
      },
    },
  ];

  return (
    <div className="lf-grid" style={{ gap: '1rem' }}>
      {actionMessage && <AlertBanner variant={actionMessage.variant} message={actionMessage.text} />}
      <UserDirectoryPanel
        title="Admin User Management"
        subtitle="Create Marketing Manager or Underwriter accounts and manage employee activation status."
        allowedCreateRoles={[ROLES.MARKETING_MANAGER, ROLES.UNDERWRITER]}
        roleFilterOptions={Object.values(ROLES)}
        extraColumns={extraColumns}
        refreshSignal={refreshSignal}
      />
    </div>
  );
}
