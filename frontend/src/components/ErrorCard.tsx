import { Link } from "react-router-dom";

/** Full-page error with a way back. */
export default function ErrorCard({ message, backTo = "/", backLabel = "Back to shop" }:
  { message: string; backTo?: string; backLabel?: string }) {
  return (
    <section className="card narrow center">
      <h1>Oops</h1>
      <p>{message}</p>
      <Link className="btn" to={backTo}>{backLabel}</Link>
    </section>
  );
}
