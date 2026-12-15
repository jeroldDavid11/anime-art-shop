import type { CharacterProfile } from "../types/api";

/** Character name, role, personality and short story, shown under the artwork. Hidden if nothing is filled in. */
export default function CharacterProfileCard({ character }: { character: CharacterProfile }) {
  const { name, role, personality, story } = character;
  if (!name && !role && !personality && !story) return null;
  return (
    <section className="profile-card">
      <p className="eyebrow">Character profile</p>
      {name && <h2>{name}</h2>}
      <dl>
        {role && <><dt>Role</dt><dd>{role}</dd></>}
        {personality && <><dt>Personality</dt><dd>{personality}</dd></>}
      </dl>
      {story && <p className="story pre">{story}</p>}
    </section>
  );
}
