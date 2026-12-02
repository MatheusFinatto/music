import type { ReactNode } from "react";

/** O app Android (Marmota Tuner: afinador e metrônomo). O APK é anexado a um Release do GitHub com este nome exato. */
export const APK_URL = "https://github.com/MatheusFinatto/music/releases/latest/download/marmota-tuner.apk";

/**
 * O segundo app (Marmota Trainer: treino de ouvido e de voz). "latest" é do Tuner, então este link aponta para a
 * versão: ao publicar uma nova, o Release sai sem "Latest" e este link muda para a tag nova.
 */
export const EAR_APK_URL = "https://github.com/MatheusFinatto/music/releases/download/marmota-trainer-v1.11/marmota-trainer.apk";

/**
 * O topo das ferramentas que também estão no app: título à esquerda (no celular, a volta ao início é a casinha da barra do
 * app); à direita, as ações da página ([actions], ex.: o microfone do afinador). O APK só se baixa no celular, pela barra
 * do app (AppNav): no computador não há o que instalar.
 */
export function ToolHeader({ title, actions }: { title: string; actions?: ReactNode }) {
  return (
    <div className="tool-head">
      <h1>{title}</h1>
      {actions && <div className="tool-head-actions">{actions}</div>}
    </div>
  );
}
