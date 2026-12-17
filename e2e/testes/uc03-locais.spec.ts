// Aceitação do UC-03 Manter locais (08-plano-testes.md: CT-A017 a CT-A020, CT-A172 a CT-A179).
import { expect, test, type Page } from "@playwright/test";
import { contarTabelas, criarGatilhoDeFalha, removerGatilhosDeFalha } from "../apoio/banco.ts";
import {
  LEGENDA_VESTIARIO,
  PERFIL_CT_A172,
  SEIS_MB,
  UM_MB,
  abrirEscolhaDeLocalNoD04,
  adicionarFotosPelaApi,
  apagarTodosOsLocais,
  contarFotosDoLocal,
  criarJogoAbertoNoBanco,
  criarLocalNoBanco,
  criarLocalPelaApi,
  entrarComoOrganizador,
  escaparRegex,
  gravarPerfilDoCtA172,
  gravarPerfilPelaApi,
  idDoLocal,
  idsDasFotosDasMiniaturas,
  jpegSintetico,
  lerLocalNoBanco,
  linhaDoLocal,
  miniaturas,
  montarFairPlayCom4Fotos,
  pngValido,
  textosAlternativosDasMiniaturas,
  verLocalPelaApi,
  videoMp4,
} from "../apoio/locais.ts";
import { criarMassaBase } from "../apoio/massa-base.ts";

const T05 = "/configuracoes/locais";
const t05b = (id: number): string => `/configuracoes/locais/${String(id)}`;
const PREFIXO_MAPA = "https://www.google.com/maps/search/?api=1&query=";

test.beforeEach(async () => {
  await criarMassaBase();
});

test.afterEach(async () => {
  await removerGatilhosDeFalha();
});

/** Confere em T-05b o perfil gravado em CT-A172 (CA-129). */
async function conferirPerfilDoCtA172(page: Page): Promise<void> {
  await expect(page.getByText(PERFIL_CT_A172.endereco, { exact: true })).toBeVisible();
  await expect(page.getByText(PERFIL_CT_A172.observacoes, { exact: true })).toBeVisible();

  const contatos = [
    { texto: PERFIL_CT_A172.telefone, href: "tel:+551134567890", novaAba: false },
    { texto: PERFIL_CT_A172.whatsapp, href: "https://wa.me/5511987654321", novaAba: true },
    { texto: PERFIL_CT_A172.email, href: "mailto:reservas@fairplay.exemplo", novaAba: false },
    { texto: PERFIL_CT_A172.site, href: "https://fairplay.exemplo", novaAba: true },
    {
      texto: PERFIL_CT_A172.instagram,
      href: "https://www.instagram.com/fairplay.society.exemplo",
      novaAba: true,
    },
  ];
  for (const contato of contatos) {
    const link = page.getByRole("link", { name: new RegExp(`^${escaparRegex(contato.texto)}`) });
    await expect(link).toHaveCount(1);
    await expect(link).toHaveAttribute("href", contato.href);
    if (contato.novaAba) {
      await expect(link).toHaveAttribute("target", "_blank");
      await expect(link).toHaveAttribute("rel", /noopener/);
    }
  }

  const mapa = page.getByRole("link", { name: /^Abrir no mapa/ });
  await expect(mapa).toHaveCount(1);
  await expect(mapa).toHaveAttribute("target", "_blank");
  await expect(mapa).toHaveAttribute("rel", /noopener/);
  const href = (await mapa.getAttribute("href")) ?? "";
  expect(href.startsWith(PREFIXO_MAPA)).toBe(true);
  expect(new URL(href).searchParams.get("query")).toBe(PERFIL_CT_A172.endereco);
}

test.describe("UC-03 Manter locais", () => {
  test("CT-A017 CA-13: nome de local repetido pela comparação de nomes é recusado", async ({
    page,
  }) => {
    await criarLocalNoBanco("Bora Bola");
    await entrarComoOrganizador(page);
    await page.goto(T05);
    await expect(page.getByRole("heading", { name: "Locais", level: 1 })).toBeVisible();

    const novoLocal = page.getByLabel("Novo local", { exact: true });
    for (const tentativa of ["Bora bola", "  BÓRA   bola ", "*Bora Bola* ⚽"]) {
      await novoLocal.fill(tentativa);
      await page.getByRole("button", { name: "Adicionar", exact: true }).click();
      await expect(page.getByText("Já existe o local Bora Bola.", { exact: true })).toBeVisible();
      await expect(page.getByText("Local adicionado.", { exact: true })).toHaveCount(0);
    }

    await page.reload();
    await expect(page.getByRole("link", { name: "Bora Bola", exact: true })).toHaveCount(1);
    await expect(page.getByRole("link", { name: /bora/i })).toHaveCount(1);
    expect((await contarTabelas()).local).toBe(2);
  });

  test("CT-A018 CA-14: local com jogo não é excluído e continua na lista", async ({ page }) => {
    const fairPlay = await idDoLocal("Fair Play");
    await criarJogoAbertoNoBanco("2026-12-10", fairPlay);
    await entrarComoOrganizador(page);
    await page.goto(T05);

    const linha = linhaDoLocal(page, "Fair Play");
    await expect(linha).toHaveCount(1);
    await expect(linha.getByRole("cell", { name: "1", exact: true })).toBeVisible();
    const excluir = linha.getByRole("button", { name: "Excluir", exact: true });
    await expect(excluir).toBeDisabled();
    await expect(excluir).toHaveAccessibleDescription("Local com jogos não pode ser excluído.");
    await expect(linha.getByText("Local com jogos não pode ser excluído.")).toBeVisible();

    await excluir.click({ force: true });
    await expect(page.getByRole("alertdialog")).toHaveCount(0);
    await expect(page.getByText("Local excluído.", { exact: true })).toHaveCount(0);

    await page.reload();
    await expect(linhaDoLocal(page, "Fair Play")).toHaveCount(1);
    const contagens = await contarTabelas();
    expect(contagens.local).toBe(1);
    expect(contagens.jogo).toBe(1);
  });

  test("CT-A019 CA-15: local cadastrado aparece em T-05 e na escolha de local de D-04", async ({
    page,
  }) => {
    await apagarTodosOsLocais();
    await entrarComoOrganizador(page);
    await page.goto(T05);
    await expect(
      page.getByText("Nenhum local cadastrado. Cadastre o local antes de abrir um jogo."),
    ).toBeVisible();

    await page.getByLabel("Novo local", { exact: true }).fill("Fair Play");
    await page.getByRole("button", { name: "Adicionar", exact: true }).click();
    await expect(page.getByText("Local adicionado.", { exact: true })).toBeVisible();
    const linha = linhaDoLocal(page, "Fair Play");
    await expect(linha).toHaveCount(1);
    await expect(linha.getByRole("cell", { name: "0", exact: true })).toBeVisible();

    await page.reload();
    await expect(linhaDoLocal(page, "Fair Play")).toHaveCount(1);

    const local = await abrirEscolhaDeLocalNoD04(page);
    await expect(local.getByRole("option", { name: "Fair Play", exact: true })).toHaveCount(1);
  });

  test("CT-A020 UC-03 A1 e E1: renomear em T-05 muda o nome no jogo e recusa nome existente", async ({
    page,
  }) => {
    const fairPlay = await idDoLocal("Fair Play");
    const jogo = await criarJogoAbertoNoBanco("2026-12-10", fairPlay);
    await criarLocalNoBanco("Bora Bola");
    await entrarComoOrganizador(page);
    await page.goto(T05);

    const nomeNaLinha = page.getByRole("textbox", { name: "Nome do local", exact: true });
    const linhaEmEdicao = page.getByRole("row").filter({ has: nomeNaLinha });

    await linhaDoLocal(page, "Fair Play")
      .getByRole("button", { name: "Renomear", exact: true })
      .click();
    await nomeNaLinha.fill("Fair Play Arena");
    await linhaEmEdicao.getByRole("button", { name: "Salvar", exact: true }).click();
    await expect(page.getByText("Local renomeado.", { exact: true })).toBeVisible();
    await expect(linhaDoLocal(page, "Fair Play Arena")).toHaveCount(1);

    await page.goto(`/jogos/${String(jogo)}`);
    await expect(
      page.getByRole("heading", { name: "Jogo de qui, 10/12/2026 · Fair Play Arena", level: 1 }),
    ).toBeVisible();

    await page.goto(T05);
    await linhaDoLocal(page, "Fair Play Arena")
      .getByRole("button", { name: "Renomear", exact: true })
      .click();
    await nomeNaLinha.fill("bora bola");
    await linhaEmEdicao.getByRole("button", { name: "Salvar", exact: true }).click();
    await expect(page.getByText("Já existe o local Bora Bola.", { exact: true })).toBeVisible();

    await page.reload();
    await expect(linhaDoLocal(page, "Fair Play Arena")).toHaveCount(1);
    await expect(linhaDoLocal(page, "Bora Bola")).toHaveCount(1);
    expect((await lerLocalNoBanco(fairPlay)).nome).toBe("Fair Play Arena");
  });

  test("CT-A172 CA-129: perfil gravado mostra cada dado, os links de contato e o mapa", async ({
    page,
  }) => {
    const fairPlay = await idDoLocal("Fair Play");
    await entrarComoOrganizador(page);
    await page.goto(T05);
    await page.getByRole("link", { name: "Fair Play", exact: true }).click();
    await expect(page).toHaveURL(new RegExp(`${escaparRegex(t05b(fairPlay))}$`));
    await expect(page.getByRole("heading", { name: "Fair Play", level: 1 })).toBeVisible();

    await page.getByRole("button", { name: "Editar", exact: true }).click();
    await page
      .getByRole("textbox", { name: "Endereço", exact: true })
      .fill(PERFIL_CT_A172.endereco);
    await page
      .getByRole("textbox", { name: "Telefone", exact: true })
      .fill(PERFIL_CT_A172.telefone);
    await page
      .getByRole("textbox", { name: "WhatsApp", exact: true })
      .fill(PERFIL_CT_A172.whatsapp);
    await page.getByRole("textbox", { name: "E-mail", exact: true }).fill(PERFIL_CT_A172.email);
    await page.getByRole("textbox", { name: "Site", exact: true }).fill(PERFIL_CT_A172.site);
    await page
      .getByRole("textbox", { name: "Instagram", exact: true })
      .fill(PERFIL_CT_A172.instagram);
    await page
      .getByRole("textbox", { name: "Observações", exact: true })
      .fill(PERFIL_CT_A172.observacoes);
    await page.getByRole("button", { name: "Salvar", exact: true }).click();

    await expect(page.getByText("Alterações salvas.", { exact: true })).toBeVisible();
    await conferirPerfilDoCtA172(page);

    await page.reload();
    await conferirPerfilDoCtA172(page);
  });

  test("CT-A173 CA-130: perfil sem fotos, sem jogos e sem dados opcionais mostra os vazios", async ({
    page,
  }) => {
    await criarLocalNoBanco("Bora Bola");
    await entrarComoOrganizador(page);
    await page.goto(T05);
    await page.getByRole("link", { name: "Bora Bola", exact: true }).click();

    await expect(page.getByRole("heading", { name: "Bora Bola", level: 1 })).toBeVisible();
    await expect(page.getByText("Nenhum jogo neste local", { exact: true })).toBeVisible();
    for (const vazio of [
      "Nenhuma foto do local.",
      "Endereço não informado.",
      "Nenhum contato cadastrado.",
      "Sem observações.",
    ]) {
      await expect(page.getByText(vazio, { exact: true })).toBeVisible();
    }
    await expect(page.getByRole("link", { name: /^Abrir no mapa/ })).toHaveCount(0);
    await expect(
      page.locator(
        'a[href^="tel:"], a[href^="mailto:"], a[href*="wa.me"], a[href*="instagram.com"]',
      ),
    ).toHaveCount(0);
    await expect(miniaturas(page)).toHaveCount(0);
  });

  test("CT-A174 CA-131: duas fotos adicionadas entram no fim da galeria com os textos alternativos", async ({
    page,
  }) => {
    await entrarComoOrganizador(page);
    const { localId, fotoIds } = await montarFairPlayCom4Fotos(page);
    await page.goto(t05b(localId));
    await expect(page.getByRole("heading", { name: "Fotos (4)" })).toBeVisible();

    await page.getByRole("button", { name: "Adicionar fotos", exact: true }).click();
    const envio = page.getByRole("form", { name: "Adicionar fotos" });
    await envio
      .getByLabel("Fotos", { exact: true })
      .setInputFiles([
        jpegSintetico("fachada.jpg", UM_MB),
        jpegSintetico("quadra-noite.jpg", UM_MB),
      ]);
    await envio.getByLabel("Legenda da foto 1").fill("Fachada e entrada do Fair Play");
    await expect(envio.getByLabel("Legenda da foto 2")).toHaveValue("");
    await envio.getByRole("button", { name: "Enviar 2 fotos", exact: true }).click();

    await expect(page.getByText("2 fotos adicionadas.", { exact: true })).toBeVisible();
    await expect(page.getByRole("heading", { name: "Fotos (6)" })).toBeVisible();
    await expect(miniaturas(page).getByRole("listitem")).toHaveCount(6);
    expect(await textosAlternativosDasMiniaturas(page)).toEqual([
      "Foto 1 de Fair Play",
      "Foto 2 de Fair Play",
      LEGENDA_VESTIARIO,
      "Foto 4 de Fair Play",
      "Fachada e entrada do Fair Play",
      "Foto 6 de Fair Play",
    ]);
    expect((await idsDasFotosDasMiniaturas(page)).slice(0, 4)).toEqual(fotoIds);
    expect(await contarFotosDoLocal(localId)).toBe(6);
  });

  test("CT-A175 CA-132: envio com arquivo inválido é recusado inteiro e indica o arquivo", async ({
    page,
  }) => {
    await entrarComoOrganizador(page);
    const { localId, fotoIds } = await montarFairPlayCom4Fotos(page);
    await page.goto(t05b(localId));
    await expect(page.getByRole("heading", { name: "Fotos (4)" })).toBeVisible();

    const envio = page.getByRole("form", { name: "Adicionar fotos" });

    // PNG válido e vídeo no mesmo envio.
    await page.getByRole("button", { name: "Adicionar fotos", exact: true }).click();
    await envio.getByLabel("Fotos", { exact: true }).setInputFiles([pngValido(), videoMp4()]);
    await envio.getByRole("button", { name: "Enviar 2 fotos", exact: true }).click();
    await expect(
      page.getByText("quadra-video.mp4: use uma imagem JPG, PNG ou WebP de até 5 MB."),
    ).toBeVisible();
    await expect(
      page.getByText("Nenhuma foto foi enviada. Tire o arquivo inválido e tente de novo."),
    ).toBeVisible();
    expect(await contarFotosDoLocal(localId)).toBe(4);

    await page.reload();
    await expect(page.getByRole("heading", { name: "Fotos (4)" })).toBeVisible();
    await expect(miniaturas(page).getByRole("listitem")).toHaveCount(4);
    expect(await idsDasFotosDasMiniaturas(page)).toEqual(fotoIds);

    // JPG de 6 MB.
    await page.getByRole("button", { name: "Adicionar fotos", exact: true }).click();
    await envio
      .getByLabel("Fotos", { exact: true })
      .setInputFiles([jpegSintetico("quadra-grande.jpg", SEIS_MB)]);
    await envio.getByRole("button", { name: /^Enviar 1 fotos?$/ }).click();
    await expect(
      page.getByText("quadra-grande.jpg: use uma imagem JPG, PNG ou WebP de até 5 MB."),
    ).toBeVisible();
    await expect(
      page.getByText("Nenhuma foto foi enviada. Tire o arquivo inválido e tente de novo."),
    ).toBeVisible();
    expect(await contarFotosDoLocal(localId)).toBe(4);

    await page.reload();
    await expect(page.getByRole("heading", { name: "Fotos (4)" })).toBeVisible();
    expect(await idsDasFotosDasMiniaturas(page)).toEqual(fotoIds);
  });

  test("CT-A176 CA-133: remover foto pede confirmação; cancelar não muda, confirmar mantém a ordem", async ({
    page,
  }) => {
    await entrarComoOrganizador(page);
    const { localId, fotoIds } = await montarFairPlayCom4Fotos(page);
    await page.goto(t05b(localId));
    await expect(miniaturas(page).getByRole("listitem")).toHaveCount(4);

    const confirmacao = page.getByRole("alertdialog");
    const texto =
      'Remover a foto "Vestiário com bancos e cabides" de Fair Play? Esta ação não pode ser desfeita.';

    await page.getByRole("button", { name: "Remover foto 3", exact: true }).click();
    await expect(confirmacao).toBeVisible();
    await expect(confirmacao.getByText(texto, { exact: true })).toBeVisible();
    await confirmacao.getByRole("button", { name: "Cancelar", exact: true }).click();
    await expect(confirmacao).toHaveCount(0);
    await expect(miniaturas(page).getByRole("listitem")).toHaveCount(4);
    expect(await idsDasFotosDasMiniaturas(page)).toEqual(fotoIds);
    expect(await contarFotosDoLocal(localId)).toBe(4);

    await page.getByRole("button", { name: "Remover foto 3", exact: true }).click();
    await expect(confirmacao.getByText(texto, { exact: true })).toBeVisible();
    await confirmacao.getByRole("button", { name: "Remover foto", exact: true }).click();

    await expect(page.getByText("Foto removida.", { exact: true })).toBeVisible();
    await expect(page.getByRole("heading", { name: "Fotos (3)" })).toBeVisible();
    await expect(miniaturas(page).getByRole("listitem")).toHaveCount(3);
    expect(await textosAlternativosDasMiniaturas(page)).toEqual([
      "Foto 1 de Fair Play",
      "Foto 2 de Fair Play",
      "Foto 3 de Fair Play",
    ]);
    expect(await idsDasFotosDasMiniaturas(page)).toEqual([fotoIds[0], fotoIds[1], fotoIds[3]]);
    expect(await contarFotosDoLocal(localId)).toBe(3);
  });

  test("CT-A177 CA-134: formatos inválidos são marcados e nada do formulário é gravado", async ({
    page,
  }) => {
    const fairPlay = await idDoLocal("Fair Play");
    await entrarComoOrganizador(page);
    await gravarPerfilDoCtA172(page, fairPlay);
    const antes = await lerLocalNoBanco(fairPlay);

    await page.goto(t05b(fairPlay));
    await page.getByRole("button", { name: "Editar", exact: true }).click();
    const telefone = page.getByRole("textbox", { name: "Telefone", exact: true });
    const email = page.getByRole("textbox", { name: "E-mail", exact: true });
    const site = page.getByRole("textbox", { name: "Site", exact: true });
    await telefone.fill("3456-78");
    await email.fill("reservas.fairplay");
    await site.fill("fair play");
    await page.getByRole("button", { name: "Salvar", exact: true }).click();

    await expect(
      page.getByText("Corrija os campos marcados. Nada foi salvo.", { exact: true }),
    ).toBeVisible();
    const marcados = [
      { campo: telefone, mensagem: "Informe o telefone com DDD, como (11) 91234-5678." },
      { campo: email, mensagem: "Informe um e-mail válido, como nome@exemplo.com." },
      { campo: site, mensagem: "Informe um endereço válido, como https://site.com.br." },
    ];
    for (const { campo, mensagem } of marcados) {
      await expect(campo).toHaveAttribute("aria-invalid", "true");
      await expect(campo).toHaveAccessibleDescription(new RegExp(escaparRegex(mensagem)));
    }
    for (const nome of ["WhatsApp", "Instagram"]) {
      await expect(page.getByRole("textbox", { name: nome, exact: true })).not.toHaveAttribute(
        "aria-invalid",
        "true",
      );
    }
    await expect(page.getByText("Alterações salvas.", { exact: true })).toHaveCount(0);

    await page.reload();
    await conferirPerfilDoCtA172(page);
    expect(await lerLocalNoBanco(fairPlay)).toEqual(antes);
  });

  test("CT-A178 CA-135: excluir local sem jogo apaga o local, as fotos e tira da escolha de D-04", async ({
    page,
  }) => {
    await entrarComoOrganizador(page);
    const arena = await criarLocalPelaApi(page, "Arena Teste");
    await gravarPerfilPelaApi(page, arena, {
      nome: "Arena Teste",
      endereco: "Avenida Exemplo, 500 – Centro",
      contatos: { telefone: null, whatsapp: null, email: null, site: null, instagram: null },
      observacoes: null,
    });
    await adicionarFotosPelaApi(page, arena, [
      { arquivo: jpegSintetico("arena-1.jpg", 20_000) },
      { arquivo: jpegSintetico("arena-2.jpg", 20_000) },
    ]);
    const fotos = (await verLocalPelaApi(page, arena)).fotos;
    expect(fotos).toHaveLength(2);
    const enderecosDasFotos = fotos.flatMap((f) => [f.url, f.miniaturaUrl]);
    for (const endereco of enderecosDasFotos) {
      expect((await page.request.get(endereco)).status()).toBe(200);
    }

    await page.goto(T05);
    await linhaDoLocal(page, "Arena Teste")
      .getByRole("button", { name: "Excluir", exact: true })
      .click();
    const confirmacao = page.getByRole("alertdialog");
    await expect(
      confirmacao.getByText(
        "Excluir o local Arena Teste? Fotos, endereço, contatos e observações também são apagados.",
        { exact: true },
      ),
    ).toBeVisible();
    await confirmacao.getByRole("button", { name: "Excluir", exact: true }).click();

    await expect(page.getByText("Local excluído.", { exact: true })).toBeVisible();
    await expect(page.getByRole("link", { name: "Arena Teste", exact: true })).toHaveCount(0);
    await page.reload();
    await expect(page.getByRole("link", { name: "Arena Teste", exact: true })).toHaveCount(0);
    await expect(linhaDoLocal(page, "Fair Play")).toHaveCount(1);

    const local = await abrirEscolhaDeLocalNoD04(page);
    await expect(local.getByRole("option", { name: "Fair Play", exact: true })).toHaveCount(1);
    await expect(local.getByRole("option", { name: "Arena Teste", exact: true })).toHaveCount(0);

    for (const endereco of enderecosDasFotos) {
      expect((await page.request.get(endereco)).status()).toBe(404);
    }
    expect(await contarFotosDoLocal(arena)).toBe(0);
  });

  test("CT-A179 UC-03 E1, E5 e E6: recusas e falhas no perfil não gravam nem mostram dados parciais", async ({
    page,
  }) => {
    await criarLocalNoBanco("Bora Bola");
    await entrarComoOrganizador(page);
    const { localId, fotoIds } = await montarFairPlayCom4Fotos(page);
    await page.goto(t05b(localId));
    await expect(page.getByRole("heading", { name: "Fair Play", level: 1 })).toBeVisible();

    // E1: nome repetido e nome vazio no formulário de T-05b.
    await page.getByRole("button", { name: "Editar", exact: true }).click();
    const nome = page.getByRole("textbox", { name: "Nome", exact: true });
    const salvar = page.getByRole("button", { name: "Salvar", exact: true });
    await nome.fill("bora bola");
    await salvar.click();
    await expect(page.getByText("Já existe o local Bora Bola.", { exact: true })).toBeVisible();
    await nome.fill("");
    await salvar.click();
    await expect(page.getByText("Informe o nome do local.", { exact: true })).toBeVisible();
    expect((await lerLocalNoBanco(localId)).nome).toBe("Fair Play");

    // E5: falha forçada ao salvar o perfil.
    await criarGatilhoDeFalha({ tabela: "local", evento: "update" });
    await nome.fill("Fair Play");
    const endereco = page.getByRole("textbox", { name: "Endereço", exact: true });
    await endereco.fill("Rua das Acácias, 1200 – Jardim Exemplo");
    await salvar.click();
    await expect(
      page.getByText("Não foi possível salvar. Tente de novo.", { exact: true }),
    ).toBeVisible();
    await expect(nome).toHaveValue("Fair Play");
    await expect(endereco).toHaveValue("Rua das Acácias, 1200 – Jardim Exemplo");
    expect((await lerLocalNoBanco(localId)).endereco).toBeNull();
    await removerGatilhosDeFalha();

    // E5: falha forçada na segunda foto de um envio de duas.
    await page.goto(t05b(localId));
    await criarGatilhoDeFalha({ tabela: "local_foto", evento: "insert", aPartirDa: 2 });
    await page.getByRole("button", { name: "Adicionar fotos", exact: true }).click();
    const envio = page.getByRole("form", { name: "Adicionar fotos" });
    await envio
      .getByLabel("Fotos", { exact: true })
      .setInputFiles([
        jpegSintetico("entrada.jpg", 20_000),
        jpegSintetico("arquibancada.jpg", 20_000),
      ]);
    await envio.getByRole("button", { name: "Enviar 2 fotos", exact: true }).click();
    await expect(
      page.getByText("Não foi possível enviar as fotos. Nenhuma foto foi adicionada.", {
        exact: true,
      }),
    ).toBeVisible();
    expect(await contarFotosDoLocal(localId)).toBe(4);
    await removerGatilhosDeFalha();
    await page.reload();
    await expect(page.getByRole("heading", { name: "Fotos (4)" })).toBeVisible();
    expect(await idsDasFotosDasMiniaturas(page)).toEqual(fotoIds);

    // E6: consulta do local interrompida.
    const caminhoDoLocal = `/api/locais/${String(localId)}`;
    const consultaDoLocal = (url: URL): boolean => url.pathname === caminhoDoLocal;
    await page.route(consultaDoLocal, async (rota) => {
      if (rota.request().method() !== "GET") {
        await rota.continue();
        return;
      }
      await rota.fulfill({
        status: 500,
        contentType: "application/problem+json",
        body: JSON.stringify({ status: 500, codigo: "erro_inesperado" }),
      });
    });
    await page.reload();
    await expect(
      page.getByText("Não foi possível carregar o local. Tente de novo.", { exact: true }),
    ).toBeVisible();
    await expect(page.getByRole("heading", { name: "Fair Play", level: 1 })).toHaveCount(0);
    await expect(page.getByRole("heading", { name: /^Fotos/ })).toHaveCount(0);
    await expect(miniaturas(page)).toHaveCount(0);
    await expect(page.getByRole("link", { name: "Voltar para Locais", exact: true })).toBeVisible();

    await page.unroute(consultaDoLocal);
    await page.getByRole("button", { name: "Tentar de novo", exact: true }).click();
    await expect(page.getByRole("heading", { name: "Fair Play", level: 1 })).toBeVisible();
    await expect(page.getByRole("heading", { name: "Fotos (4)" })).toBeVisible();
    await expect(
      page.getByText("Não foi possível carregar o local. Tente de novo.", { exact: true }),
    ).toHaveCount(0);
  });
});
