import { createContext, useContext, useEffect, useState, type ReactNode } from "react";
import { api } from "../api/client";
import { setTimezone } from "../lib/format";
import type { ShopConfig } from "../types/api";

const fallback: ShopConfig = {
  shopName: "Anime Art Shop", artistName: "Jerold David L. Caballero", mockPayments: true,
  linkDays: 7, timezone: "Asia/Manila", mailEnabled: false,
  country: "PH", paypalAvailable: false, mockProviders: {}, contactEmail: "",
};

const ConfigContext = createContext<ShopConfig>(fallback);

/** Loads shop name, mock mode etc. once from /api/config and shares it with every page. */
export function ConfigProvider({ children }: { children: ReactNode }) {
  const [config, setConfig] = useState<ShopConfig>(fallback);
  useEffect(() => {
    api.config()
      .then((c) => {
        setTimezone(c.timezone);
        setConfig(c);
        document.title = c.shopName;
      })
      .catch(() => { /* keep fallback */ });
  }, []);
  return <ConfigContext.Provider value={config}>{children}</ConfigContext.Provider>;
}

export const useConfig = () => useContext(ConfigContext);
