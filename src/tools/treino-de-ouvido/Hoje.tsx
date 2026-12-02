"use client";
import { useSyncExternalStore } from "react";
import { useTranslations } from "next-intl";
import { hojeLocal, resumoDiario } from "@/core/treino";
import { comOutros, diariosOutros } from "@/core/conta";
import { Link } from "@/i18n/navigation";
import { diario } from "./diario";
import type { Secao } from "./programas";

/**
 * O cartão "Hoje", no topo do programa: os minutos e os acertos de hoje, os últimos 7 dias em barras de pixel e os dias
 * seguidos. Só números; sem prática nenhuma ainda, não aparece. O cartão inteiro leva às estatísticas (o resumo leva ao detalhe).
 */
export function Hoje({ secao }: { secao: Secao }) {
  const t = useTranslations("treino-de-ouvido.hoje");
  const d = useSyncExternalStore(diario.subscribe, diario.get, diario.getInitial);
  // Com a conta, soma o que se treinou nos outros aparelhos (site e apps).
  const outros = useSyncExternalStore(diariosOutros.subscribe, diariosOutros.get, diariosOutros.getInitial);
  const dias = comOutros(d.dias, outros);
  if (!dias.some((x) => x.secao === secao)) return null;
  const r = resumoDiario(dias, hojeLocal(), secao);
  const maior = Math.max(1, ...r.semana);
  return (
    <Link className="treino-hoje" href={{ pathname: "/estatisticas", query: { aba: secao } }} title={t("verEstatisticas")}>
      <div className="treino-hoje-texto">
        <p className="treino-hoje-titulo">{t("titulo")}</p>
        <p className="treino-hoje-num">
          {r.respostasHoje === 0 ? t("vazio") : t("resumo", { minutos: r.minutosHoje, acertos: r.acertosHoje, respostas: r.respostasHoje })}
        </p>
        {r.sequencia > 1 && <p className="treino-hoje-seq">{t("sequencia", { n: r.sequencia })}</p>}
      </div>
      {/* 7 colunas, hoje à direita; a altura anda em degraus de 4px (pixel). */}
      <ol className="treino-hoje-semana" aria-label={t("semana", { lista: r.semana.join(", ") })}>
        {r.semana.map((m, k) => (
          <li key={k} className={[k === 6 ? "hoje" : "", m === 0 ? "zero" : ""].join(" ").trim() || undefined} style={{ "--h": m === 0 ? 0 : Math.max(1, Math.round((m / maior) * 8)) } as React.CSSProperties} />
        ))}
      </ol>
      <span className="sr-only">{t("verEstatisticas")}</span>
    </Link>
  );
}
