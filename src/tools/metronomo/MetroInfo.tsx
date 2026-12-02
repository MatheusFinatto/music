"use client";
import { useTranslations } from "next-intl";
import { Info } from "@/components/Info";

/** O "?" do metrônomo: no computador no topo da página, ao lado dos favoritos; no celular na linha de cima do app ([className]). */
export function MetroInfo({ className }: { className?: string }) {
  const t = useTranslations("metronomo");
  return <Info label={t("infoOpen")} title={t("infoTitle")} close={t("close")} travado={t("infoTravado")} items={t.raw("infoItems") as string[]} className={className} />;
}
