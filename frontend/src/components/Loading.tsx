export default function Loading({ text = "Loading…" }: { text?: string }) {
  return <p className="muted center loading">{text}</p>;
}
