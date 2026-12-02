"use client";
import { useSyncExternalStore } from "react";
import { useFormatter, useTranslations } from "next-intl";
import { estatisticas, hojeLocal } from "@/core/treino";
import { diario } from "@/core/treino/diario";
import { comOutros, diariosOutros } from "@/core/conta";
import { Link } from "@/i18n/navigation";
import { Info } from "./Info";

const DIA_MS = 86_400_000;
/** Data (UTC, só para nomear) de um número de dia. */
const dataDe = (n: number) => new Date(n * DIA_MS);
const vazio = () => () => {};
const sempre = () => true;
const nunca = () => false;

/**
 * Estatísticas do treino (ouvido e voz): os dias guardados num calendário de semanas em pixel, os totais e cada seção.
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
  if (!noNavegador) return <div className="stats" aria-busy="true" />;
  const hoje = hojeLocal();
  const e = estatisticas(comOutros(d.dias, outros), hoje);
  const info = <Info label={t("info")} title={t("info")} close={t("fechar")} travado={t("infoTravado")} items={[t("infoO"), t("infoConta"), t("infoTempo")]} />;

  if (e.diasPraticados === 0) {
    return (
      <div className="stats">
        <div className="stats-vazio">
          <p>{t("vazio")}</p>
          {info}
        </div>
        <div className="stats-ir">
          <Link className="stats-btn" href="/treino-de-ouvido">{t("irOuvido")}</Link>
          <Link className="stats-btn" href="/treino-de-voz">{t("irVoz")}</Link>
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
      </dl>

      <section className="stats-bloco" aria-labelledby="stats-sec">
        <h2 id="stats-sec">{t("porTreino")}</h2>
        <table className="stats-tabela">
          <thead>
            <tr><th scope="col">{t("treino")}</th><th scope="col">{t("tempo")}</th><th scope="col" className="stats-resp">{t("respostas")}</th><th scope="col">{t("acerto")}</th></tr>
          </thead>
          <tbody>
            {e.secoes.map((s) => {
              const taxa = s.respostas ? s.acertos / s.respostas : 0;
              return (
                <tr key={s.secao}>
                  <th scope="row"><Link href={s.secao === "voz" ? "/treino-de-voz" : "/treino-de-ouvido"}>{t(`secoes.${s.secao}` as "secoes.ouvido")}</Link></th>
                  <td>{t("minutos", { n: s.minutos })}</td>
                  <td className="stats-resp">{s.respostas}</td>
                  <td>
                    <span className="stats-taxa">
                      {f.number(taxa, { style: "percent" })}
                      <span className="stats-barra" aria-hidden="true"><i style={{ width: `${Math.round(taxa * 100)}%` }} /></span>
                    </span>
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </section>
    </div>
  );
}
