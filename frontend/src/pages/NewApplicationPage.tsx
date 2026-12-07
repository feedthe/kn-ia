import { Link, useNavigate } from 'react-router';
import { ApiError } from '../api/client';
import { useCatalog, useCreateApplication } from '../api/queries';
import { ApplicationForm } from '../components/ApplicationForm';

export function NewApplicationPage() {
  const navigate = useNavigate();
  const catalog = useCatalog();
  const create = useCreateApplication();

  const serverError = create.error instanceof ApiError ? create.error : null;

  return (
    <>
      <div className="page-header">
        <div>
          <Link to="/" className="back-link">
            ← All applications
          </Link>
          <h1>New investment application</h1>
        </div>
      </div>

      <section className="card">
        {catalog.isPending && <p className="muted">Loading…</p>}
        {catalog.isError && <p className="alert alert-error">Could not load categories: {catalog.error.message}</p>}
        {serverError && Object.keys(serverError.fieldErrors).length === 0 && (
          <p className="alert alert-error">{serverError.message}</p>
        )}
        {catalog.data && (
          <ApplicationForm
            catalog={catalog.data}
            submitting={create.isPending}
            serverErrors={serverError?.fieldErrors}
            onSubmit={(request) =>
              create.mutate(request, { onSuccess: (created) => navigate(`/applications/${created.id}`) })
            }
          />
        )}
      </section>
    </>
  );
}
