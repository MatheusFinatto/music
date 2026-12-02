import { describe, expect, it } from "vitest";
import * as K from "../pitch/generated/tuner-core.mjs";
import { SECOES_DO_DIARIO, estatisticas, registrarTempo } from "./index";

// A lógica é do Kotlin (testada lá); aqui só se confere que o JS compilado chega ao site e combina com os tipos daqui.
describe("registro diário compilado do Kotlin", () => {
  it("as seções do site são as do núcleo", () => {
    expect([...SECOES_DO_DIARIO]).toEqual([...K.SECOES_DO_DIARIO.get()]);
  });
  it("o metrônomo conta tempo, por aba", () => {
    const dias = registrarTempo([], "2026-12-02", "metronomo", 90);
    const m = estatisticas(dias, "2026-12-02", "metronomo");
    expect(m.diasPraticados).toBe(1);
    expect(m.respostas).toBe(0);
    expect(estatisticas(dias, "2026-12-02", "ouvido").diasPraticados).toBe(0);
    expect(estatisticas(dias, "2026-12-02", "").minutos).toBe(2);
  });
});
