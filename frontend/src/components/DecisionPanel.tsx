import { useState } from 'react';
import { ApiError } from '../api/client';
import { useDecide } from '../api/queries';
import type { DecisionType } from '../api/types';

export function DecisionPanel({ applicationId }: { applicationId: number }) {
  const [comment, setComment] = useState('');
  const decide = useDecide(applicationId);

  function submit(decision: DecisionType) {
    if (decision === 'REJECT' && !window.confirm('Reject this application? A single rejection is final.')) return;
    decide.mutate({ decision, comment: comment.trim() || undefined });
  }

  return (
    <section className="card decision-panel">
      <h2>Your decision</h2>
      <div className="field">
        <label htmlFor="comment">Comment (optional)</label>
        <textarea
          id="comment"
          rows={3}
          maxLength={1000}
          value={comment}
          onChange={(e) => setComment(e.target.value)}
        />
      </div>
      {decide.error && (
        <p className="alert alert-error">
          {decide.error instanceof ApiError ? decide.error.message : 'Could not save your decision.'}
        </p>
      )}
      <div className="form-actions">
        <button className="button button-danger" disabled={decide.isPending} onClick={() => submit('REJECT')}>
          Reject
        </button>
        <button className="button button-primary" disabled={decide.isPending} onClick={() => submit('APPROVE')}>
          Approve
        </button>
      </div>
    </section>
  );
}
