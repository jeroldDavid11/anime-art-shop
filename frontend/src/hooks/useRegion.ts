import { useEffect, useState } from "react";
import { useConfig } from "./useConfig";

const KEY = "artshop.region"; // remembers the buyer's own choice ("ph" or "intl")

function readChoice(): "ph" | "intl" | null {
  try {
    const v = window.localStorage.getItem(KEY);
    return v === "ph" || v === "intl" ? v : null;
  } catch {
    return null; // storage can be blocked (private mode); then we just use the detected country
  }
}

/**
 * Is the buyer paying from the Philippines or from abroad?
 * Starts from the country the server detected, but the buyer can switch (and we remember it),
 * because Filipinos abroad, travellers and VPN users are often detected wrong.
 */
export function useRegion() {
  const { country } = useConfig();
  const [choice, setChoice] = useState<"ph" | "intl" | null>(readChoice);

  useEffect(() => {
    try {
      if (choice) window.localStorage.setItem(KEY, choice);
    } catch {
      /* ignore */
    }
  }, [choice]);

  const international = choice ? choice === "intl" : country !== "PH";
  return {
    international,
    detectedCountry: country,
    setInternational: (intl: boolean) => setChoice(intl ? "intl" : "ph"),
  };
}
