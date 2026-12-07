import { Link, Outlet } from 'react-router';
import { useAuth } from '../auth/AuthContext';

export function Layout() {
  const { user, logout } = useAuth();
  return (
    <div className="app">
      <header className="topbar">
        <Link to="/" className="brand">
          Investment Approvals
        </Link>
        {user && (
          <div className="topbar-user">
            <span>
              <strong>{user.username}</strong>
              <span className="muted"> · {user.roles.map((r) => r.toLowerCase()).join(', ')}</span>
            </span>
            <button className="button button-ghost" onClick={logout}>
              Log out
            </button>
          </div>
        )}
      </header>
      <main className="content">
        <Outlet />
      </main>
    </div>
  );
}
