import { Suspense } from "react";
import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { hasLocale, NextIntlClientProvider } from "next-intl";
import { getMessages, getTranslations, setRequestLocale } from "next-intl/server";
import { routing } from "@/i18n/routing";
import { AppNav } from "@/components/AppNav";
import { ToolHeader } from "@/components/ToolHeader";
import { Estatisticas } from "@/components/Estatisticas";

type Props = { params: Promise<{ locale: string }> };

export async function generateMetadata({ params }: Props): Promise<Metadata> {
  const { locale } = await params;
  if (!hasLocale(routing.locales, locale)) return {};
  const t = await getTranslations({ locale, namespace: "estatisticas" });
  return { title: t("title"), description: t("description") };
}

/** Estatísticas do treino: não é uma ferramenta (fica fora do registro); lê o registro diário do metrônomo, do ouvido e da voz. */
export default async function EstatisticasRoute({ params }: Props) {
  const { locale } = await params;
  if (!hasLocale(routing.locales, locale)) notFound();
  setRequestLocale(locale);
  const messages = await getMessages();
  const t = await getTranslations("estatisticas");
  return (
    <main className="wrap" id="conteudo">
      <section className="section mx-auto max-w-[640px]">
        <ToolHeader title={t("title")} />
        <NextIntlClientProvider messages={{ estatisticas: messages.estatisticas }}>
          {/* A aba vem da URL (useSearchParams): no build estático, a casca sai sem ela. */}
          <Suspense fallback={<div className="stats" aria-busy="true" />}>
            <Estatisticas />
          </Suspense>
        </NextIntlClientProvider>
      </section>
      <AppNav current="estatisticas" />
    </main>
  );
}
