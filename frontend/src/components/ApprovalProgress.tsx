interface Props {
  approvals: number;
  required: number;
}

export function ApprovalProgress({ approvals, required }: Props) {
  const percent = Math.min(100, Math.round((approvals / required) * 100));
  return (
    <div className="progress" title={`${approvals} of ${required} approvals`}>
      <div className="progress-track" aria-hidden="true">
        <div className="progress-fill" style={{ width: `${percent}%` }} />
      </div>
      <span className="progress-label">
        {approvals}/{required}
      </span>
    </div>
  );
}
