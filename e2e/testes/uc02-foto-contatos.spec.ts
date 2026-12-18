// UC-02 Manter jogadores e apelidos: foto (A6, A7, A8, E5, E7) e contatos (A9, E6).
// CT-A163 a CT-A171 (08-plano-testes.md).
import { expect, test, type Page } from "@playwright/test";
import { contarTabelas, criarGatilhoDeFalha, removerGatilhosDeFalha } from "../apoio/banco.ts";
import { criarMassaBase } from "../apoio/massa-base.ts";
import {
  AZUL,
  VERDE,
  imagensDeTeste,
  type ArquivoDeTeste,
  type ImagemValida,
} from "../apoio/jogadores-imagens.ts";
import {
  CONTATOS_CT_A167,
  apelidosDe,
  contatosGravados,
  criarApelido,
  criarAvulsoAberto,
  criarFoto,
  criarJogador,
  criarJogoConferido,
  fotoGravada,
  jogadoresChamados,
  lerCobranca,
} from "../apoio/jogadores-massa.ts";
import {
  abrirCadastro,
  abrirJogador,
  abrirJogadores,
  acao,
  cartao,
  corDoCentro,
  dialogo,
  entrarComoOrganizador,
  esperarCampoMarcado,
  esperarCor,
  esperarFotoDoJogador,
  esperarIniciais,
  fotoDoPerfil,
  linhasDoJogador,
  mensagem,
  miniaturaDaLinha,
  salvarDados,
} from "../apoio/jogadores-tela.ts";
import { TEXTOS_JOGADORES as T } from "../apoio/jogadores-textos.ts";

const CARLOS = "Carlos Alberto";

test.beforeEach(async () => {
  await criarMassaBase();
});

test.afterEach(async () => {
  await removerGatilhosDeFalha();
});

/** Grava a imagem como foto atual do jogador, direto no banco (estado de partida). */
async function gravarFoto(jogadorId: number, imagem: ImagemValida): Promise<void> {
  await criarFoto(jogadorId, {
    bytes: imagem.arquivo.buffer,
    mime: imagem.mime,
    largura: imagem.largura,
    altura: imagem.altura,
  });
}

/** Estado final de CT-A164: Carlos Alberto com a foto azul. */
async function carlosComFotoAzul(page: Page): Promise<number> {
  const imagens = await imagensDeTeste(page);
  const id = await criarJogador({ nome: CARLOS, posicaoPadrao: "linha" });
  await gravarFoto(id, imagens.azul1mb);
  return id;
}

/** Abre o formulário de foto pelo link do topo de T-04 ("Adicionar foto" ou "Trocar foto"). */
async function abrirFormularioDeFoto(page: Page, link: string): Promise<void> {
  await acao(page, link).click();
  await expect(page.getByLabel(T.novaFoto, { exact: true })).toBeVisible();
}

/** Com o formulário de foto aberto, escolhe o arquivo e escolhe "Salvar foto". */
async function enviarFoto(page: Page, arquivo: ArquivoDeTeste): Promise<void> {
  await page.getByLabel(T.novaFoto, { exact: true }).setInputFiles(arquivo);
  await acao(page, T.salvarFoto).click();
}

/** Foto do topo de T-04 e da linha de T-03: confere a cor e devolve o parâmetro v de cada uma. */
async function conferirFotoNoPerfilENaLista(
  page: Page,
  jogadorId: number,
  nome: string,
  cor: typeof AZUL | typeof VERDE,
): Promise<{ perfil: string | null; lista: string | null }> {
  await abrirJogador(page, jogadorId, nome);
  const perfil = fotoDoPerfil(page, nome);
  const enderecoPerfil = await esperarFotoDoJogador(perfil, jogadorId);
  esperarCor(await corDoCentro(perfil), cor);

  await abrirJogadores(page);
  const miniatura = miniaturaDaLinha(linhasDoJogador(page, nome));
  const enderecoLista = await esperarFotoDoJogador(miniatura, jogadorId);
  esperarCor(await corDoCentro(miniatura), cor);
  return {
    perfil: enderecoPerfil.searchParams.get("v"),
    lista: enderecoLista.searchParams.get("v"),
  };
}

async function conferirIniciaisNoPerfilENaLista(
  page: Page,
  jogadorId: number,
  nome: string,
  iniciais: string,
): Promise<void> {
  await abrirJogador(page, jogadorId, nome);
  await esperarIniciais(fotoDoPerfil(page, nome), iniciais);
  await abrirJogadores(page);
  await esperarIniciais(miniaturaDaLinha(linhasDoJogador(page, nome)), iniciais);
}

/** Abre o formulário de contatos ("Adicionar contatos" ou "Editar contatos"). */
async function abrirFormularioDeContatos(page: Page, nomeDaAcao: string): Promise<void> {
  await acao(cartao(page, T.contatos), nomeDaAcao).click();
  await expect(page.getByLabel(T.telefone, { exact: true })).toBeVisible();
}

async function preencherContatos(
  page: Page,
  valores: Partial<
    Record<"telefone" | "email" | "whatsapp" | "instagram" | "linkedin" | "facebook", string>
  >,
): Promise<void> {
  const rotulos = {
    telefone: T.telefone,
    email: T.email,
    whatsapp: T.whatsapp,
    instagram: T.instagram,
    linkedin: T.linkedin,
    facebook: T.facebook,
  } as const;
  for (const [campo, valor] of Object.entries(valores) as [keyof typeof rotulos, string][]) {
    await page.getByLabel(rotulos[campo], { exact: true }).fill(valor);
  }
}

test("CT-A163 CA-122 cadastra Carlos Alberto sem foto e sem contatos e mostra as iniciais", async ({
  page,
}) => {
  await entrarComoOrganizador(page);
  await abrirCadastro(page);

  // RNF-17: só os campos de N-02 e N-33, mais a Origem pedida pelo organizador; Foto e contatos opcionais.
  const rotulos = await page.locator("main").evaluate((main) =>
    [...main.querySelectorAll("input:not([type=hidden]), select, textarea")]
      .map((campo) => {
        const rotulo = (campo as HTMLInputElement).labels?.[0]?.textContent ?? "";
        return rotulo.replace(/\s+/g, " ").trim();
      })
      .sort(),
  );
  expect(rotulos).toEqual(
    [
      "Nome",
      "Avulso",
      "Mensalista",
      "Posição padrão",
      "Convidado por",
      "Origem",
      "Foto",
      "Telefone",
      "E-mail",
      "WhatsApp",
      "Instagram",
      "LinkedIn",
      "Facebook",
      "Novo apelido",
    ].sort(),
  );
  await expect(page.getByLabel(T.foto, { exact: true })).toHaveAccessibleDescription(/Opcional/);
  await expect(page.getByRole("group", { name: T.contatos })).toContainText(/opciona/i);

  await page.getByLabel(T.nome, { exact: true }).fill(CARLOS);
  await salvarDados(page).click();

  await expect(mensagem(page, T.jogadorCadastrado)).toBeVisible();
  await esperarIniciais(miniaturaDaLinha(linhasDoJogador(page, CARLOS)), "CA");

  const [carlos] = await jogadoresChamados(CARLOS);
  expect(carlos).toBeDefined();
  const id = carlos?.id ?? 0;
  expect(await fotoGravada(id)).toBeNull();
  await abrirJogador(page, id, CARLOS);
  await esperarIniciais(fotoDoPerfil(page, CARLOS), "CA");
  const contatos = cartao(page, T.contatos);
  await expect(contatos.getByText(T.semContatos, { exact: true })).toBeVisible();
  await expect(acao(contatos, T.adicionarContatos)).toBeVisible();

  // Variante: nome de uma palavra mostra só a primeira letra.
  await abrirCadastro(page);
  await page.getByLabel(T.nome, { exact: true }).fill("Naaldi");
  await salvarDados(page).click();
  await expect(mensagem(page, T.jogadorCadastrado)).toBeVisible();
  await esperarIniciais(miniaturaDaLinha(linhasDoJogador(page, "Naaldi")), "N");
});

test("CT-A164 CA-123 adiciona foto JPG de 1 MB e ela aparece no perfil e na lista", async ({
  page,
  request,
}) => {
  const imagens = await imagensDeTeste(page);
  const id = await criarJogador({ nome: CARLOS, posicaoPadrao: "linha" });
  await entrarComoOrganizador(page);
  await abrirJogador(page, id, CARLOS);
  await esperarIniciais(fotoDoPerfil(page, CARLOS), "CA");

  // Segura o envio para que o estado "Enviando foto…" fique visível.
  let liberar: () => void = () => undefined;
  const envioLiberado = new Promise<void>((ok) => {
    liberar = ok;
  });
  await page.route(`**/api/jogadores/${String(id)}/foto`, async (rota) => {
    if (rota.request().method() === "PUT") await envioLiberado;
    await rota.continue();
  });

  await abrirFormularioDeFoto(page, T.adicionarFoto);
  await enviarFoto(page, imagens.azul1mb.arquivo);
  await expect(page.getByRole("button", { name: T.enviandoFoto })).toBeDisabled();
  liberar();
  await expect(mensagem(page, T.fotoSalva)).toBeVisible();
  await page.unroute(`**/api/jogadores/${String(id)}/foto`);

  const perfil = fotoDoPerfil(page, CARLOS);
  const endereco = await esperarFotoDoJogador(perfil, id);
  esperarCor(await corDoCentro(perfil), AZUL);
  expect(await fotoGravada(id)).not.toBeNull();

  await conferirFotoNoPerfilENaLista(page, id, CARLOS, AZUL);

  // A foto só é servida com sessão (RNF-20).
  const semSessao = await request.get(endereco.pathname + endereco.search);
  expect(semSessao.status()).toBe(401);
});

test("CT-A165 CA-124 troca a foto por PNG e remove com confirmação", async ({ page }) => {
  const imagens = await imagensDeTeste(page);
  const id = await carlosComFotoAzul(page);
  await entrarComoOrganizador(page);
  const azul = await conferirFotoNoPerfilENaLista(page, id, CARLOS, AZUL);

  await abrirJogador(page, id, CARLOS);
  await abrirFormularioDeFoto(page, T.trocarFoto);
  await enviarFoto(page, imagens.verdePng.arquivo);
  await expect(mensagem(page, T.fotoSalva)).toBeVisible();
  const verde = await conferirFotoNoPerfilENaLista(page, id, CARLOS, VERDE);
  expect(verde.perfil).not.toBe(azul.perfil);
  expect(verde.lista).not.toBe(azul.lista);

  await abrirJogador(page, id, CARLOS);
  await acao(page, T.removerFoto).click();
  await expect(dialogo(page)).toContainText(T.confirmarRemoverFoto(CARLOS));
  await acao(dialogo(page), T.cancelar).click();
  await expect(dialogo(page)).toHaveCount(0);
  esperarCor(await corDoCentro(fotoDoPerfil(page, CARLOS)), VERDE);
  expect(await fotoGravada(id)).not.toBeNull();

  await acao(page, T.removerFoto).click();
  await acao(dialogo(page), T.removerFoto).click();
  await expect(mensagem(page, T.fotoRemovida)).toBeVisible();
  expect(await fotoGravada(id)).toBeNull();
  await conferirIniciaisNoPerfilENaLista(page, id, CARLOS, "CA");
});

test("CT-A166 CA-125 recusa PDF, JPG de 6 MB e arquivos ilegíveis e a foto atual continua", async ({
  page,
}) => {
  const imagens = await imagensDeTeste(page);
  const id = await carlosComFotoAzul(page);
  const versaoGravada = await fotoGravada(id);
  await entrarComoOrganizador(page);
  const antes = await conferirFotoNoPerfilENaLista(page, id, CARLOS, AZUL);

  await abrirJogador(page, id, CARLOS);
  await abrirFormularioDeFoto(page, T.trocarFoto);
  const recusados = [
    imagens.contratoPdf,
    imagens.azul6mb,
    imagens.jpegCorrompido,
    imagens.png8000x7000,
    imagens.zipComoJpg,
  ];
  for (const arquivo of recusados) {
    await test.step(arquivo.name, async () => {
      await enviarFoto(page, arquivo);
      const campo = page.getByLabel(T.novaFoto, { exact: true });
      await esperarCampoMarcado(campo, T.fotoInvalida);
      await expect(campo).toHaveAccessibleDescription(/A foto atual continua\./);
      expect(await fotoGravada(id)).toBe(versaoGravada);
    });
  }

  const depois = await conferirFotoNoPerfilENaLista(page, id, CARLOS, AZUL);
  expect(depois).toEqual(antes);
});

test("CT-A167 CA-126 grava contatos e mostra cada um como link, sem LinkedIn", async ({ page }) => {
  const id = await criarJogador({ nome: CARLOS, posicaoPadrao: "linha" });
  await entrarComoOrganizador(page);
  await abrirJogador(page, id, CARLOS);

  await abrirFormularioDeContatos(page, T.adicionarContatos);
  await preencherContatos(page, {
    telefone: "(11) 3456-7890",
    whatsapp: "(11) 91234-5678",
    email: "carlos.alberto@exemplo.com",
    instagram: "@carlos.alberto.exemplo",
    facebook: "facebook.com/carlos.alberto.exemplo",
    linkedin: "",
  });
  await acao(page, T.salvarContatos).click();
  await expect(mensagem(page, T.contatosSalvos)).toBeVisible();

  const contatos = cartao(page, T.contatos);
  const esperados = [
    { href: "tel:+551134567890", texto: "(11) 3456-7890", externo: false },
    { href: "https://wa.me/5511912345678", texto: "(11) 91234-5678", externo: true },
    {
      href: "mailto:carlos.alberto@exemplo.com",
      texto: "carlos.alberto@exemplo.com",
      externo: false,
    },
    {
      href: "https://www.instagram.com/carlos.alberto.exemplo",
      texto: "@carlos.alberto.exemplo",
      externo: true,
    },
    {
      href: "https://www.facebook.com/carlos.alberto.exemplo",
      texto: "facebook.com/carlos.alberto.exemplo",
      externo: true,
    },
  ];
  for (const { href, texto, externo } of esperados) {
    const link = contatos.locator(`a[href="${href}"]`);
    await expect(link).toHaveCount(1);
    await expect(link).toContainText(texto);
    if (externo) {
      await expect(link).toHaveAttribute("target", "_blank");
      await expect(link).toHaveAttribute("rel", /\bnoopener\b/);
      await expect(link).toHaveAttribute("rel", /\bnoreferrer\b/);
    }
  }
  await expect(contatos.getByText(T.linkedin, { exact: true })).toHaveCount(0);
  await expect(contatos.locator('a[href*="linkedin.com"]')).toHaveCount(0);

  expect(await contatosGravados(id)).toEqual(CONTATOS_CT_A167);
});

test("CT-A168 CA-127 contatos inválidos marcam os três campos e nada é gravado", async ({
  page,
}) => {
  const id = await criarJogador({
    nome: CARLOS,
    posicaoPadrao: "linha",
    contatos: CONTATOS_CT_A167,
  });
  await entrarComoOrganizador(page);
  await abrirJogador(page, id, CARLOS);

  await abrirFormularioDeContatos(page, T.editarContatos);
  await preencherContatos(page, {
    telefone: "1234-56",
    email: "carlos.alberto@",
    whatsapp: "(11) 1234",
  });
  await acao(page, T.salvarContatos).click();

  await esperarCampoMarcado(
    page.getByLabel(T.telefone, { exact: true }),
    T.contatoInvalido.telefone,
  );
  await esperarCampoMarcado(page.getByLabel(T.email, { exact: true }), T.contatoInvalido.email);
  await esperarCampoMarcado(
    page.getByLabel(T.whatsapp, { exact: true }),
    T.contatoInvalido.whatsapp,
  );
  await expect(page.getByRole("alert").filter({ hasText: T.camposInvalidos })).toBeVisible();
  await expect(mensagem(page, T.contatosSalvos)).toHaveCount(0);
  expect(await contatosGravados(id)).toEqual(CONTATOS_CT_A167);

  await abrirJogador(page, id, CARLOS);
  const contatos = cartao(page, T.contatos);
  await expect(contatos.locator('a[href="tel:+551134567890"]')).toContainText("(11) 3456-7890");
  await expect(contatos.locator('a[href="https://wa.me/5511912345678"]')).toContainText(
    "(11) 91234-5678",
  );
  await expect(contatos.locator('a[href="mailto:carlos.alberto@exemplo.com"]')).toBeVisible();
  await expect(
    contatos.locator('a[href="https://www.instagram.com/carlos.alberto.exemplo"]'),
  ).toBeVisible();
  await expect(
    contatos.locator('a[href="https://www.facebook.com/carlos.alberto.exemplo"]'),
  ).toBeVisible();
});

test("CT-A169 CA-128 aceita Instagram por endereço e LinkedIn por usuário; recusa Instagram com espaço", async ({
  page,
}) => {
  const id = await criarJogador({ nome: CARLOS, posicaoPadrao: "linha" });
  await entrarComoOrganizador(page);
  await abrirJogador(page, id, CARLOS);

  await abrirFormularioDeContatos(page, T.adicionarContatos);
  await preencherContatos(page, {
    instagram: "https://www.instagram.com/carlos.alberto.exemplo/",
    linkedin: "carlos-alberto-exemplo",
  });
  await acao(page, T.salvarContatos).click();
  await expect(mensagem(page, T.contatosSalvos)).toBeVisible();

  const contatos = cartao(page, T.contatos);
  await expect(
    contatos.locator('a[href="https://www.instagram.com/carlos.alberto.exemplo"]'),
  ).toContainText("@carlos.alberto.exemplo");
  await expect(
    contatos.locator('a[href="https://www.linkedin.com/in/carlos-alberto-exemplo"]'),
  ).toContainText("linkedin.com/in/carlos-alberto-exemplo");

  await abrirFormularioDeContatos(page, T.editarContatos);
  await preencherContatos(page, { instagram: "carlos alberto" });
  await acao(page, T.salvarContatos).click();
  await esperarCampoMarcado(
    page.getByLabel(T.instagram, { exact: true }),
    T.contatoInvalido.instagram,
  );
  expect((await contatosGravados(id))?.instagram).toBe("carlos.alberto.exemplo");

  await abrirJogador(page, id, CARLOS);
  await expect(
    cartao(page, T.contatos).locator('a[href="https://www.instagram.com/carlos.alberto.exemplo"]'),
  ).toContainText("@carlos.alberto.exemplo");
});

test("CT-A170 E5 E7 RN-77 cadastro com foto recusada não grava; falhas ao trocar e remover mantêm a foto", async ({
  page,
}) => {
  const imagens = await imagensDeTeste(page);
  await entrarComoOrganizador(page);
  await abrirCadastro(page);
  const antes = await contarTabelas();

  await page.getByLabel(T.nome, { exact: true }).fill("Zé Foto");
  const campoFoto = page.getByLabel(T.foto, { exact: true });
  await campoFoto.setInputFiles(imagens.contratoPdf);
  await salvarDados(page).click();
  await esperarCampoMarcado(campoFoto, T.fotoInvalida);
  await expect(page.getByRole("alert").filter({ hasText: T.camposInvalidos })).toBeVisible();
  expect(await contarTabelas()).toEqual(antes);

  await campoFoto.setInputFiles(imagens.azul1mb.arquivo);
  await salvarDados(page).click();
  await expect(mensagem(page, T.jogadorCadastrado)).toBeVisible();
  const [ze] = await jogadoresChamados("Zé Foto");
  expect(ze).toBeDefined();
  const id = ze?.id ?? 0;
  const versao = await fotoGravada(id);
  expect(versao).not.toBeNull();
  const antesDaFalha = await conferirFotoNoPerfilENaLista(page, id, "Zé Foto", AZUL);

  // E7 ao trocar: falha forçada na gravação da nova foto.
  await criarGatilhoDeFalha({ tabela: "jogador_foto", evento: "insert" });
  await abrirJogador(page, id, "Zé Foto");
  await abrirFormularioDeFoto(page, T.trocarFoto);
  await enviarFoto(page, imagens.verdePng.arquivo);
  await expect(mensagem(page, T.falhaSalvarFoto)).toBeVisible();
  expect(await fotoGravada(id)).toBe(versao);
  expect(await conferirFotoNoPerfilENaLista(page, id, "Zé Foto", AZUL)).toEqual(antesDaFalha);
  await removerGatilhosDeFalha();

  // E7 ao remover: falha forçada na remoção.
  await criarGatilhoDeFalha({ tabela: "jogador_foto", evento: "delete" });
  await abrirJogador(page, id, "Zé Foto");
  await acao(page, T.removerFoto).click();
  await acao(dialogo(page), T.removerFoto).click();
  await expect(mensagem(page, T.falhaRemoverFoto)).toBeVisible();
  expect(await fotoGravada(id)).toBe(versao);
  expect(await conferirFotoNoPerfilENaLista(page, id, "Zé Foto", AZUL)).toEqual(antesDaFalha);
});

test("CT-A171 A8 A9 RNF-18 apagar contatos e remover foto não mexe em presença, cobrança e apelidos", async ({
  page,
}) => {
  const imagens = await imagensDeTeste(page);
  const id = await criarJogador({
    nome: CARLOS,
    posicaoPadrao: "linha",
    contatos: CONTATOS_CT_A167,
  });
  await gravarFoto(id, imagens.azul1mb);
  await criarApelido(id, "Carlão", "migracao");
  const jogo = await criarJogoConferido("2026-12-10", [id]);
  const cobranca = await criarAvulsoAberto(id, jogo, 2500, "2026-12-10");
  const contagensAntes = await contarTabelas();
  const cobrancaAntes = await lerCobranca(cobranca);
  const apelidosAntes = await apelidosDe(id);

  await entrarComoOrganizador(page);
  await abrirJogador(page, id, CARLOS);
  const enderecoAntigo = await esperarFotoDoJogador(fotoDoPerfil(page, CARLOS), id);

  await abrirFormularioDeContatos(page, T.editarContatos);
  await preencherContatos(page, {
    telefone: "",
    email: "",
    whatsapp: "",
    instagram: "",
    linkedin: "",
    facebook: "",
  });
  await acao(page, T.salvarContatos).click();
  await expect(mensagem(page, T.contatosSalvos)).toBeVisible();
  await expect(cartao(page, T.contatos).getByText(T.semContatos, { exact: true })).toBeVisible();

  await acao(page, T.removerFoto).click();
  await acao(dialogo(page), T.removerFoto).click();
  await expect(mensagem(page, T.fotoRemovida)).toBeVisible();

  await abrirJogador(page, id, CARLOS);
  await esperarIniciais(fotoDoPerfil(page, CARLOS), "CA");
  await expect(cartao(page, T.contatos).getByText(T.semContatos, { exact: true })).toBeVisible();
  const fotoAntiga = await page.request.get(enderecoAntigo.pathname + enderecoAntigo.search);
  expect(fotoAntiga.status()).toBe(404);

  expect(await contatosGravados(id)).toEqual({
    telefone: null,
    email: null,
    whatsapp: null,
    instagram: null,
    linkedin: null,
    facebook: null,
  });
  const contagensDepois = await contarTabelas();
  expect(contagensDepois.presenca).toBe(contagensAntes.presenca);
  expect(contagensDepois.cobranca).toBe(contagensAntes.cobranca);
  expect(contagensDepois.jogador_apelido).toBe(contagensAntes.jogador_apelido);
  expect(contagensDepois.jogador_foto).toBe((contagensAntes.jogador_foto ?? 0) - 1);
  expect(await lerCobranca(cobranca)).toEqual(cobrancaAntes);
  expect(await apelidosDe(id)).toEqual(apelidosAntes);
});
