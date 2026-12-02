"use client";
import { useEffect, useState } from "react";
import { useTranslations } from "next-intl";
import { INICIO_DA_NOTA, PASSOS_DA_CADENCIA } from "@/core/treino";
import { nomeAcorde, nomeTom } from "./engine";

/**
 * Graus do campo: a cadência que fixa o tom escrita (graus e cifras), com cada acorde aceso em azul no momento em que soa, e um
 * "?" para o acorde da pergunta. Quem está começando passa a saber qual referência ouviu. Depois da resposta o "?" vira o grau.
 */
export function CadenciaVisivel({ tonica, inicio, resposta }: { tonica: number; inicio: number | null; resposta: string | null }) {
  const t = useTranslations("treino-de-ouvido");
  const [passo, setPasso] = useState<number | null>(null);
  useEffect(() => {
    if (inicio === null) return;
    let raf = 0;
    const fim = INICIO_DA_NOTA + 2;
    const tique = () => {
      const s = (performance.now() - inicio) / 1000;
      if (s >= fim) { setPasso(null); return; }
      // Cada acorde fica aceso enquanto soa (0,85 s); na pausa antes da pergunta, nada.
      const k = s >= INICIO_DA_NOTA ? PASSOS_DA_CADENCIA.length : PASSOS_DA_CADENCIA.findIndex((p) => s >= p.at && s < p.at + 0.85);
      setPasso(k < 0 ? null : k);
      raf = requestAnimationFrame(tique);
    };
    raf = requestAnimationFrame(tique);
    return () => { cancelAnimationFrame(raf); setPasso(null); };
  }, [inicio]);
  const passos = [...PASSOS_DA_CADENCIA.map((p) => ({ grau: p.grau, cifra: nomeAcorde(tonica, p.grau) })),
    resposta ? { grau: resposta, cifra: nomeAcorde(tonica, resposta) } : { grau: "?", cifra: "" }];
  return (
    <div className="treino-cadencia" aria-label={t("cadenciaRotulo")} role="group">
      <span className="treino-cadencia-tom">{t("tomMaior", { nota: nomeTom(tonica) })}</span>
      <ol>
        {passos.map((p, k) => (
          <li key={k} className={`${k === passo ? "toca" : ""}${k === passos.length - 1 ? (resposta ? " alvo" : " pergunta") : ""}`}>
            <b>{p.grau === "?" ? "?" : t(`nomes.campo.${p.grau}` as "nomes.campo.I")}</b>
            {p.cifra && <small>{p.cifra}</small>}
          </li>
        ))}
      </ol>
    </div>
  );
}
