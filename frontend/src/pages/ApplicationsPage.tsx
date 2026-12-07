import { Link, useNavigate, useSearchParams } from 'react-router';
import { useApplications } from '../api/queries';
import type { ApplicationStatus } from '../api/types';
import { useAuth } from '../auth/AuthContext';
import { ApprovalProgress } from '../components/ApprovalProgress';
import { Pagination } from '../components/Pagination';
import { StatusBadge } from '../components/StatusBadge';
import { formatDateTime, formatMoney } from '../lib/format';

const FILTERS: { label: string; value?: ApplicationStatus }[] = [
  { label: 'All' },
  { label: 'Pending', value: 'PENDING' },
  { label: 'Approved', value: 'APPROVED' },
  { label: 'Rejected', value: 'REJECTED' },
];

export function ApplicationsPage() {
  const { hasRole } = useAuth();
  const navigate = useNavigate();
  // Filter and page live in the URL, so they survive a reload and can be shared as a link.
  const [params, setParams] = useSearchParams();
  const status = (params.get('status') as ApplicationStatus | null) ?? undefined;
  const page = Math.max(0, Number(params.get('page') ?? 0) || 0);
  const { data, isPending, isError, error } = useApplications(status, page);

  function setFilter(next?: ApplicationStatus) {
    setParams(next ? { status: next } : {});
  }

  function setPage(next: number) {
    const updated = new URLSearchParams(params);
    updated.set('page', String(next));
    setParams(updated);
  }

  return (
    <>
      <div className="page-header">
        <div>
          <h1>Investment applications</h1>
          <p className="muted">
            {hasRole('APPROVER') ? 'All applications in the organization.' : 'Applications you have submitted.'}
          </p>
        </div>
        {hasRole('REQUESTER') && (
          <Link to="/applications/new" className="button button-primary">
            New application
          </Link>
        )}
      </div>

      <div className="tabs" role="tablist">
        {FILTERS.map((filter) => (
          <button
            key={filter.label}
            role="tab"
            aria-selected={status === filter.value}
            className={`tab${status === filter.value ? ' tab-active' : ''}`}
            onClick={() => setFilter(filter.value)}
          >
            {filter.label}
          </button>
        ))}
      </div>

      {isPending && <p className="muted">Loading…</p>}
      {isError && <p className="alert alert-error">{error.message}</p>}

      {data && data.content.length === 0 && (
        <div className="card empty">No applications{status ? ` with status ${status.toLowerCase()}` : ''} yet.</div>
      )}

      {data && data.content.length > 0 && (
        <div className="card table-card">
          <table className="table">
            <thead>
              <tr>
                <th>#</th>
                <th>Title</th>
                <th>Category</th>
                <th>Requester</th>
                <th className="num">Amount</th>
                <th>Approvals</th>
                <th>Status</th>
                <th>Created</th>
              </tr>
            </thead>
            <tbody>
              {data.content.map((application) => (
                <tr key={application.id} className="row-link" onClick={() => navigate(`/applications/${application.id}`)}>
                  <td className="muted">{application.id}</td>
                  <td>
                    <Link to={`/applications/${application.id}`} onClick={(e) => e.stopPropagation()}>
                      {application.title}
                    </Link>
                    {application.canDecide && <span className="badge badge-action">Awaiting you</span>}
                  </td>
                  <td>{application.category.name}</td>
                  <td>{application.requester}</td>
                  <td className="num">{formatMoney(application.amount, application.currency)}</td>
                  <td>
                    <ApprovalProgress approvals={application.approvalCount} required={application.requiredApprovals} />
                  </td>
                  <td>
                    <StatusBadge status={application.status} />
                  </td>
                  <td className="muted nowrap">{formatDateTime(application.createdAt)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {data && <Pagination page={data.page} totalPages={data.totalPages} onChange={setPage} />}
    </>
  );
}
