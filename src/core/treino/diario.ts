// O registro diário do treino (metrônomo, ouvido e voz): por dia, quantas respostas, quantos acertos e quanto tempo (o
// metrônomo só tem tempo). Alimenta o cartão "Hoje" do treino e a página de estatísticas. Fica no navegador (`musica:treino-diario`); a lógica é a do app (Diario.kt).
// Mora no núcleo porque é lido fora do treino (a página de estatísticas).
import { createStore } from "@/core/storage";
import { hojeLocal, registrarDia, registrarTempo, SECOES_DO_DIARIO, type Dia, type SecaoDoDiario } from "./index";

export type { SecaoDoDiario };
export type Diario = { version: 1; dias: Dia[] };
const INICIAL: Diario = { version: 1, dias: [] };

const dia = (v: unknown): Dia | null => {
  const x = v as Partial<Dia> | null;
  if (!x || typeof x.data !== "string" || !/^\d{4}-\d{2}-\d{2}$/.test(x.data) || typeof x.secao !== "string" || !(SECOES_DO_DIARIO as readonly string[]).includes(x.secao)) return null;
  const n = (k: unknown) => (typeof k === "number" && Number.isFinite(k) && k >= 0 ? k : 0);
  return { data: x.data, secao: x.secao, respostas: n(x.respostas), acertos: n(x.acertos), segundos: n(x.segundos) };
};

export const diario = createStore<Diario>("treino-diario", INICIAL, (saved) => {
  const s = saved as Partial<Diario> | null;
  if (!s || !Array.isArray(s.dias)) return null;
  return { version: 1, dias: s.dias.map(dia).filter((x): x is Dia => x !== null) };
});

/** Uma resposta (ouvido) ou uma tentativa (voz) a mais hoje, com quanto ela levou em ms. */
export const anotarDia = (secao: Exclude<SecaoDoDiario, "metronomo">, certo: boolean, ms: number) =>
  diario.set((d) => ({ ...d, dias: registrarDia(d.dias, hojeLocal(), secao, certo, ms / 1000) }));

/** Mais [ms] de metrônomo tocando hoje (sem teto: ele toca alto, não fica esquecido em silêncio). */
export const anotarTempo = (secao: "metronomo", ms: number) =>
  diario.set((d) => ({ ...d, dias: registrarTempo(d.dias, hojeLocal(), secao, ms / 1000) }));
