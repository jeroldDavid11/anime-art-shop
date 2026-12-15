import { Link, useParams } from "react-router-dom";
import { api } from "../api/client";
import ErrorCard from "../components/ErrorCard";
import Loading from "../components/Loading";
import { useLoad } from "../hooks/useLoad";
import { fileSize, fmtDate, packLabel } from "../lib/format";

export default function Download() {
  const { token = "" } = useParams<{ token: string }>();
  const { data: info, error, loading } = useLoad(() => api.download(token), [token]);

  if (loading) return <Loading />;
  if (error || !info) {
    return <ErrorCard message={error?.message ?? "This download link is not valid."} backTo="/find-order" backLabel="Find my order" />;
  }

  return (
    <section className="card narrow">
      <p className="badge ok">Payment confirmed</p>
      <h1>Thank you! Your files are ready</h1>
      <p className="muted">
        Order <strong>{info.ref}</strong> · {info.title} · {packLabel(info.withPsd)}
      </p>

      <a className="btn big" href={api.zipUrl(token)}>Download all (ZIP)</a>

      <ul className="dl-list">
        {info.files.map((f) => (
          <li key={f.id}>
            <div>
              <strong>{f.label}</strong>
              <span className="muted small">{f.originalName} · {fileSize(f.size)}</span>
            </div>
            <a className="btn ghost" href={api.fileUrl(token, f.id)}>Download</a>
          </li>
        ))}
        <li>
          <div>
            <strong>License</strong>
            <span className="muted small">What you can and can't do with this art</span>
          </div>
          <a className="btn ghost" href={api.licenseUrl(token)}>Download</a>
        </li>
      </ul>

      <div className="note">
        {info.emailed ? <>We've also emailed this link to <strong>{info.email}</strong>. </> : <strong>Bookmark this page. </strong>}
        This link works until {fmtDate(info.expiresAt)}.<br />
        Lost it later? Use <Link to="/find-order">Find my order</Link> with your email and order code{" "}
        <strong>{info.ref}</strong>.
      </div>
    </section>
  );
}
