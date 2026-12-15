import { api } from "../../api/client";
import ErrorCard from "../../components/ErrorCard";
import Loading from "../../components/Loading";
import { useConfig } from "../../hooks/useConfig";
import { useLoad } from "../../hooks/useLoad";
import { fmtDate } from "../../lib/format";

export default function Emails() {
  const { data: emails, error, loading } = useLoad(api.emails);
  const { mailEnabled } = useConfig();

  if (loading) return <Loading />;
  if (error || !emails) return <ErrorCard message={error?.message ?? "Could not load emails."} />;

  return (
    <>
      <h1>Emails</h1>
      {!mailEnabled && (
        <div className="note" style={{ marginBottom: "1rem" }}>
          <strong>Test outbox mode.</strong> No real emails are sent yet. Each email is saved here so you can open it and
          see what the buyer would get. To send real emails, add your SMTP settings in <code>.env</code> (see README).
        </div>
      )}
      {emails.length === 0 ? (
        <div className="card center empty"><p>No emails yet. Buy a design (mock checkout) and the download email shows up here.</p></div>
      ) : (
        <div className="table-wrap">
          <table>
            <thead><tr><th>Date</th><th>To</th><th>Subject</th><th>Type</th><th>Status</th><th></th></tr></thead>
            <tbody>
              {emails.map((e) => (
                <tr key={e.id}>
                  <td className="nowrap">{fmtDate(e.createdAt)}</td>
                  <td>{e.toEmail}</td>
                  <td>{e.subject}{e.ref && <><br /><span className="muted small">{e.ref}</span></>}</td>
                  <td>{e.kind === "download" ? "Download link" : "Find my order"}</td>
                  <td>
                    <span className={`tag ${e.status === "sent" ? "ok" : e.status === "failed" ? "expired" : "off"}`}>
                      {e.status === "outbox" ? "test outbox" : e.status}
                    </span>
                    {e.error && <><br /><span className="muted small">{e.error}</span></>}
                  </td>
                  <td><a className="btn ghost small-btn" href={api.emailHtmlUrl(e.id)} target="_blank" rel="noreferrer">Open</a></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}
