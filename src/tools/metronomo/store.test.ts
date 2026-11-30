import { afterAll, beforeAll, describe, expect, it, vi } from "vitest";
import { ACCENT, BEAT, MAX_BEATS } from "@/core/rhythm";
import { MAX_TIMER, NONE, addFavorite, clock, deleteFavorite, favoriteOf, favorites, leaveFavorite, loadFavorite, loaded, loadedIndex, moveFavorite, removeFavorite, savedFrom, saveEdits, saveFromEditor, store, timerFrom, updateFavorite, type Favorites } from "./store";

const accents = Array.from({ length: MAX_BEATS }, (_, i) => (i === 0 ? ACCENT : BEAT));
const at = (bpm: number) => ({ bpm, beatsPerBar: 4, subdivision: 1, accents: [...accents] });
const empty: Favorites = { version: 1, items: [], active: NONE };
const add = (f: Favorites, bpm: number, name: string) => addFavorite(f, favoriteOf(at(bpm), name));
const names = (f: Favorites) => f.items.map((x) => x.name);

describe("favoritos", () => {
  it("salvar cria um novo, no topo; nome e padrão podem repetir; nunca fica ativo", () => {
    const f = add(add(add(empty, 80, "A"), 90, "B"), 80, "A");
    expect(f.items.map((x) => [x.name, x.bpm])).toEqual([["A", 80], ["B", 90], ["A", 80]]);
    expect(f.active).toBe(NONE);
  });

  it("o nome é aparado e vai até 40 letras; o andamento fora da faixa é ajustado", () => {
    expect(favoriteOf(at(80), "  Estudo  ").name).toBe("Estudo");
    expect(favoriteOf(at(80), "x".repeat(50)).name).toHaveLength(40);
    expect(favoriteOf(at(9999), "").bpm).toBeLessThan(9999);
  });

  it("editar troca só aquele favorito", () => {
    const f = add(add(empty, 80, "A"), 90, "B"); // B, A
    const g = updateFavorite(f, 1, favoriteOf({ ...at(120), beatsPerBar: 3, subdivision: 2 }, "Valsa"));
    expect(g.items.map((x) => [x.name, x.bpm, x.beatsPerBar, x.subdivision])).toEqual([["B", 90, 4, 1], ["Valsa", 120, 3, 2]]);
  });

  it("excluir tira só aquele", () => {
    const f = add(add(add(empty, 80, "A"), 90, "B"), 100, "C"); // C, B, A
    expect(names(removeFavorite(f, 1))).toEqual(["C", "A"]);
  });

  it("reordenar leva um favorito para outra posição; fora da lista não muda nada", () => {
    const f = add(add(add(empty, 80, "A"), 90, "B"), 100, "C"); // C, B, A
    expect(names(moveFavorite(f, 0, 2))).toEqual(["B", "A", "C"]);
    expect(names(moveFavorite(f, 2, 0))).toEqual(["A", "C", "B"]);
    expect(moveFavorite(f, 0, 3)).toBe(f);
    expect(moveFavorite(f, 1, 1)).toBe(f);
  });
});

describe("favorito em uso", () => {
  // Gravar avisa a página; aqui não há página nem armazenamento (fica só em memória).
  beforeAll(() => { vi.stubGlobal("window", { dispatchEvent: () => true }); });
  afterAll(() => { vi.unstubAllGlobals(); });
  const start = () => { favorites.set(add(add(empty, 80, "A"), 90, "B")); loadFavorite(1); }; // B, A; em uso: A
  const bpm = (n: number) => store.set({ ...store.get(), bpm: n });
  const index = () => loadedIndex(favorites.get(), loaded.get().fav);
  const bpms = () => favorites.get().items.map((x) => x.bpm);

  it("mexer não grava nem sai do favorito; Salvar edições grava só nele", () => {
    start(); bpm(84);
    expect([index(), bpms()]).toEqual([1, [90, 80]]);
    saveEdits();
    expect([index(), bpms()]).toEqual([1, [90, 84]]);
  });

  it("segue o favorito ao reordenar; mudado por outro aparelho, deixa de estar em uso e nada é gravado", () => {
    start();
    favorites.set(moveFavorite(favorites.get(), 1, 0));
    expect(index()).toBe(0);
    favorites.set(updateFavorite(favorites.get(), 0, favoriteOf(at(200), "A")));
    bpm(84); saveEdits();
    expect([index(), bpms()]).toEqual([NONE, [200, 90]]);
  });

  it("sair e excluir deixam sem favorito em uso", () => {
    start(); leaveFavorite(); bpm(84); saveEdits();
    expect([index(), bpms()]).toEqual([NONE, [90, 80]]);
    start(); deleteFavorite(1);
    expect([index(), loaded.get().fav]).toEqual([NONE, null]);
  });

  it("o modal leva o metrônomo junto, mas não por cima de edições não salvas", () => {
    start(); saveFromEditor(1, favoriteOf(at(100), "A"));
    expect([index(), store.get().bpm]).toEqual([1, 100]);
    bpm(84); saveFromEditor(1, favoriteOf(at(110), "A"));
    expect([index(), store.get().bpm, bpms()[1]]).toEqual([1, 84, 110]);
  });
});

describe("timer", () => {
  it("minutos e segundos digitados: segundos até 59, minutos até 99, vazio conta 0", () => {
    expect(timerFrom("1", "30")).toBe(90);
    expect(timerFrom("99", "99")).toBe(MAX_TIMER);
    expect(timerFrom("", "45")).toBe(45);
    expect(timerFrom("7", "")).toBe(420);
    expect(timerFrom("", "")).toBe(0);
  });

  it("o relógio mostra m:ss até 99:59", () => {
    expect(clock(MAX_TIMER * 1000)).toBe("99:59");
    expect(clock(1)).toBe("0:01");
  });

  it("o timer antigo, em minutos, vira segundos; fora da lista ou do limite, sem timer", () => {
    const load = (v: object) => savedFrom(v)!;
    expect(load({ version: 2, minutes: 5 }).seconds).toBe(300);
    expect(load({ version: 2, minutes: 7 }).seconds).toBe(0);
    expect(load({ version: 2, seconds: 95 }).seconds).toBe(95);
    expect(load({ version: 2, seconds: MAX_TIMER + 1 }).seconds).toBe(0);
  });
});
