import { useState, type FormEvent } from 'react';
import { Navigate, useLocation, useNavigate } from 'react-router';
import { ApiError } from '../api/client';
import { useAuth } from '../auth/AuthContext';

const DEMO_USERS = [
  { name: 'alice', roles: 'requester' },
  { name: 'bob', roles: 'requester' },
  { name: 'carol', roles: 'approver' },
  { name: 'dave', roles: 'approver' },
  { name: 'erin', roles: 'approver' },
  { name: 'frank', roles: 'requester + approver' },
];

export function LoginPage() {
  const { user, login } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const from = (location.state as { from?: string } | null)?.from ?? '/';
  if (user) return <Navigate to={from} replace />;

  async function handleSubmit(event: FormEvent) {
    event.preventDefault();
    setSubmitting(true);
    setError(null);
    try {
      await login(username.trim(), password);
      navigate(from, { replace: true });
    } catch (e) {
      setError(e instanceof ApiError && e.status === 401 ? 'Wrong username or password.' : 'Login failed. Is the backend running?');
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="login">
      <form className="card login-card" onSubmit={handleSubmit}>
        <h1>Sign in</h1>
        <div className="field">
          <label htmlFor="username">Username</label>
          <input id="username" autoComplete="username" autoFocus value={username} onChange={(e) => setUsername(e.target.value)} />
        </div>
        <div className="field">
          <label htmlFor="password">Password</label>
          <input
            id="password"
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
          />
        </div>
        {error && <p className="alert alert-error">{error}</p>}
        <button type="submit" className="button button-primary button-block" disabled={submitting || !username || !password}>
          {submitting ? 'Signing in…' : 'Sign in'}
        </button>
        <details className="demo-users">
          <summary>Demo users (password: "password")</summary>
          <ul>
            {DEMO_USERS.map((u) => (
              <li key={u.name}>
                <button type="button" className="link" onClick={() => setUsername(u.name)}>
                  {u.name}
                </button>{' '}
                <span className="muted">{u.roles}</span>
              </li>
            ))}
          </ul>
        </details>
      </form>
    </div>
  );
}
