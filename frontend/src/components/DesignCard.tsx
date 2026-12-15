import { Link } from "react-router-dom";
import { peso } from "../lib/format";
import type { DesignSummary } from "../types/api";

/** One tile in the shop gallery. */
export default function DesignCard({ design }: { design: DesignSummary }) {
  return (
    <Link className="tile" to={`/design/${design.slug}`}>
      <div className="tile-img">
        <img src={design.previewUrl} alt={design.title} loading="lazy" />
      </div>
      <div className="tile-body">
        <h3>{design.title}</h3>
        {design.characterName && <p className="muted small tile-sub">{design.characterName}</p>}
        <p className="price">{peso(design.price)}</p>
      </div>
    </Link>
  );
}
