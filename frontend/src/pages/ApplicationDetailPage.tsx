import { Link, useParams } from 'react-router';
import { ApiError } from '../api/client';
import { useApplication } from '../api/queries';
import { ApprovalProgress } from '../components/ApprovalProgress';
import { DecisionPanel } from '../components/DecisionPanel';
import { StatusBadge } from '../components/StatusBadge';
import { formatDateTime, formatMoney } from '../lib/format';

export function ApplicationDetailPage() {
  const id = Number(useParams().id);
  const { data: application, isPending, error } = useApplication(id);

  if (isPending) return <p className="muted">Loading…</p>;
  if (error) {
    const notFound = error instanceof ApiError && error.status === 404;
    return (
      <div className="card empty">
        <p>{notFound ? 'This application does not exist or you do not have access to it.' : error.message}</p>
        <Link to="/">Back to all applications</Link>
      </div>
    );
  }

  return (
    <>
      <div className="page-header">
        <div>
          <Link to="/" className="back-link">
            ← All applications
          </Link>
          <h1>
            {application.title} <StatusBadge status={application.status} />
          </h1>
          <p className="muted">
            #{application.id} · requested by {application.requester} on {formatDateTime(application.createdAt)}
          </p>
        </div>
      </div>

      <div className="detail-grid">
        <div className="stack">
          <section className="card">
            <dl className="facts">
              <div>
                <dt>Amount</dt>
                <dd className="amount">{formatMoney(application.amount, application.currency)}</dd>
              </div>
              <div>
                <dt>Category</dt>
                <dd>{application.category.name}</dd>
              </div>
              <div>
                <dt>Cost center</dt>
                <dd>
                  {application.costCenter.code} – {application.costCenter.name}
                </dd>
              </div>
              <div>
                <dt>Approvals</dt>
                <dd>
                  <ApprovalProgress approvals={application.approvalCount} required={application.requiredApprovals} />
                </dd>
              </div>
            </dl>
            <h2>Description</h2>
            <p className="description">{application.description}</p>
          </section>

          {application.canDecide && <DecisionPanel applicationId={application.id} />}
        </div>

        <section className="card">
          <h2>Decision history</h2>
          {application.decisions.length === 0 ? (
            <p className="muted">No decisions yet.</p>
          ) : (
            <ol className="timeline">
              {application.decisions.map((decision) => (
                <li key={decision.approver} className={`timeline-item timeline-${decision.decision.toLowerCase()}`}>
                  <div>
                    <strong>{decision.approver}</strong> {decision.decision === 'APPROVE' ? 'approved' : 'rejected'}
                  </div>
                  <div className="muted small">{formatDateTime(decision.decidedAt)}</div>
                  {decision.comment && <blockquote>{decision.comment}</blockquote>}
                </li>
              ))}
            </ol>
          )}
          {application.finalizedAt && (
            <p className="muted small">
              Final status reached on {formatDateTime(application.finalizedAt)}.
            </p>
          )}
        </section>
      </div>
    </>
  );
}
