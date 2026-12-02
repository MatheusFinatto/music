"use client";
import { useSyncExternalStore } from "react";
import { useFormatter, useTranslations } from "next-intl";
import { useSearchParams } from "next/navigation";
import { estatisticas, hojeLocal, SECOES_DO_DIARIO, type SecaoDoDiario } from "@/core/treino";
import { diario } from "@/core/treino/diario";
import { comOutros, diariosOutros } from "@/core/conta";
import { Link } from "@/i18n/navigation";
import { onRadioKeyDown } from "@/core/ui/radioGroup";
import { Info } from "./Info";

const DIA_MS = 86_400_000;
/** Data (UTC, só para nomear) de um número de dia. */
const dataDe = (n: number) => new Date(n * DIA_MS);
const vazio = () => () => {};
const sempre = () => true;
const nunca = () => false;

/** As abas: tudo junto e cada seção do registro. "" = tudo (o padrão, sem nada na URL). */
type Aba = SecaoDoDiario | "";
const ABAS: readonly Aba[] = ["", ...SECOES_DO_DIARIO];
const abaDe = (v: string | null): Aba => ABAS.find((a) => a === v) ?? "";
/** Onde se treina cada seção (o link do vazio). */
const ONDE: Record<SecaoDoDiario, "/metronomo" | "/treino-de-ouvido" | "/treino-de-voz"> = {
  metronomo: "/metronomo", ouvido: "/treino-de-ouvido", voz: "/treino-de-voz",
};

/**
 * Estatísticas do treino, em abas (Tudo, Metrônomo, Ouvido, Voz): os dias guardados num calendário de semanas em pixel e os
 * totais; no ouvido e na voz, também o acerto. A aba fica na URL (`?aba=ouvido`), para o cartão "Hoje" abrir na dele.
 * Lê o registro diário deste aparelho e, com a conta, soma o dos outros (site e apps). Os dados são locais, então quem não
 * entrou também chega aqui: pelo cartão "Hoje" dos treinos e pelo modal da conta.
 */
export function Estatisticas() {
  const t = useTranslations("estatisticas");
  const f = useFormatter();
  const d = useSyncExternalStore(diario.subscribe, diario.get, diario.getInitial);
  const outros = useSyncExternalStore(diariosOutros.subscribe, diariosOutros.get, diariosOutros.getInitial);
  // O registro está no navegador: no servidor (e na hidratação) a página mostra só a casca, sem um "nada ainda" que pisca.
  const noNavegador = useSyncExternalStore(vazio, sempre, nunca);
  const aba = abaDe(useSearchParams().get("aba"));
  if (!noNavegador) return <div className="stats" aria-busy="true" />;
  const hoje = hojeLocal();
  const e = estatisticas(comOutros(d.dias, outros), hoje, aba);
  const info = <Info label={t("info")} title={t("info")} close={t("fechar")} travado={t("infoTravado")} items={[t("infoO"), t("infoConta"), t("infoTempo")]} />;
  // Trocar de aba só troca a URL (sem nova entrada no histórico): recarregar ou mandar o link abre na mesma.
  const irPara = (a: Aba) => {
    const q = new URLSearchParams(window.location.search);
    if (a) q.set("aba", a); else q.delete("aba");
    const busca = q.toString();
    window.history.replaceState(null, "", `${window.location.pathname}${busca ? `?${busca}` : ""}`);
  };
  const abas = (
    <div className="stats-seg" role="radiogroup" aria-label={t("abas")} onKeyDown={onRadioKeyDown}>
      {ABAS.map((a) => (
        <button key={a || "tudo"} type="button" role="radio" aria-checked={aba === a} tabIndex={aba === a ? 0 : -1} onClick={() => irPara(a)}>
          {t(`aba.${a || "tudo"}` as "aba.tudo")}
        </button>
      ))}
    </div>
  );

  if (e.diasPraticados === 0) {
    const onde = aba ? [aba] : SECOES_DO_DIARIO;
    return (
      <div className="stats">
        {abas}
        <div className="stats-vazio">
          <p>{t(`vazio.${aba || "tudo"}` as "vazio.tudo")}</p>
          {info}
        </div>
        <div className="stats-ir">
          {onde.map((s) => <Link key={s} className="stats-btn" href={ONDE[s]}>{t(`ir.${s}` as "ir.ouvido")}</Link>)}
        </div>
      </div>
    );
  }

  const maior = Math.max(1, ...e.grade);
  // Quatro degraus de marfim (nenhuma das cores de sinal: verde, azul e laranja têm outro significado).
  const nivel = (m: number) => (m === 0 ? 0 : Math.min(4, Math.ceil((m / maior) * 4)));
  const semanas = Math.ceil(e.grade.length / 7);
  // O nome do mês em cima da primeira semana que começa nele.
  const meses = Array.from({ length: semanas }, (_, s) => {
    const n = e.inicioGrade + s * 7;
    const mes = dataDe(n).getUTCMonth();
    const antes = s === 0 ? -1 : dataDe(n - 7).getUTCMonth();
    return mes !== antes ? f.dateTime(dataDe(n), { month: "short", timeZone: "UTC" }).replace(".", "") : "";
  });
  const rotuloDia = (k: number, m: number) =>
    `${f.dateTime(dataDe(e.inicioGrade + k), { day: "numeric", month: "long", timeZone: "UTC" })}: ${m === 0 ? t("semTreino") : t("minutos", { n: m })}`;

  return (
    <div className="stats">
      {abas}
      <section className="stats-bloco" aria-labelledby="stats-cal">
        <div className="stats-cab">
          <h2 id="stats-cal">{t("calendario", { semanas })}</h2>
          {info}
        </div>
        <div className="stats-cal" style={{ "--semanas": semanas } as React.CSSProperties}>
          <div className="stats-meses" aria-hidden="true">{meses.map((m, s) => <span key={s}>{m}</span>)}</div>
          <ol className="stats-grade" aria-label={t("calendarioRotulo", { dias: e.diasPraticados, semanas })}>
            {e.grade.map((m, k) => (
              <li key={k} data-n={nivel(m)} className={k === e.grade.length - 1 ? "hoje" : undefined} title={rotuloDia(k, m)} aria-label={rotuloDia(k, m)} />
            ))}
          </ol>
        </div>
      </section>

      <dl className="stats-totais">
        <div><dt>{t("tempo")}</dt><dd>{t("minutos", { n: e.minutos })}</dd></div>
        <div><dt>{t("diasPraticados")}</dt><dd>{e.diasPraticados}</dd></div>
        <div><dt>{t("sequencia")}</dt><dd>{t("dias", { n: e.sequencia })}</dd></div>
        <div><dt>{t("melhor")}</dt><dd>{t("dias", { n: e.melhorSequencia })}</dd></div>
        {/* Acerto só numa seção com respostas: no "Tudo" misturaria ouvido e voz, e o metrônomo não tem. */}
        {aba && e.respostas > 0 && (
          <>
            <div><dt>{t("respostas")}</dt><dd>{e.respostas}</dd></div>
            <div>
              <dt>{t("acerto")}</dt>
              <dd className="stats-taxa">
                {f.number(e.acertos / e.respostas, { style: "percent" })}
                <span className="stats-barra" aria-hidden="true"><i style={{ width: `${Math.round((e.acertos / e.respostas) * 100)}%` }} /></span>
              </dd>
            </div>
          </>
        )}
      </dl>
    </div>
  );
}
