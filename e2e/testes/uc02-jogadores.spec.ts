// UC-02 Manter jogadores e apelidos: cadastro, apelidos, convidante, tipo, exclusão e nome repetido.
// CT-A008 a CT-A016 (08-plano-testes.md).
import { expect, test } from "@playwright/test";
import { contarTabelas } from "../apoio/banco.ts";
import { criarMassaBase } from "../apoio/massa-base.ts";
import { imagensDeTeste } from "../apoio/jogadores-imagens.ts";
import {
  apelidosDe,
  contatosGravados,
  criarApelido,
  criarBeneficio,
  criarFoto,
  criarJogador,
  criarJogoConferido,
  criarMensalidadeAberta,
  fotoGravada,
  jogadoresChamados,
  lerCobranca,
} from "../apoio/jogadores-massa.ts";
import {
  abrirCadastro,
  acao,
  abrirJogador,
  abrirJogadores,
  cartao,
  celula,
  dialogo,
  entrarComoOrganizador,
  escolherConvidante,
  esperarCampoMarcado,
  filtrarSituacao,
  linhasDoJogador,
  mensagem,
  salvarDados,
} from "../apoio/jogadores-tela.ts";
import { TEXTOS_JOGADORES as T } from "../apoio/jogadores-textos.ts";

test.beforeEach(async () => {
  await criarMassaBase();
});

test("CT-A008 CA-06 cadastra Naaldi sem mexer no tipo e ele aparece avulso e ativo", async ({
  page,
}) => {
  await entrarComoOrganizador(page);
  await abrirCadastro(page);

  await expect(page.getByRole("radio", { name: T.avulso, exact: true })).toBeChecked();
  await page.getByLabel(T.nome, { exact: true }).fill("Naaldi");
  await salvarDados(page).click();

  await expect(mensagem(page, T.jogadorCadastrado)).toBeVisible();
  await expect(page).toHaveURL(/\/jogadores(\?.*)?$/);
  const linha = linhasDoJogador(page, "Naaldi");
  await expect(linha).toHaveCount(1);
  await expect(await celula(page, linha, T.tipo)).toHaveText(T.avulso);
  await expect(await celula(page, linha, T.situacao)).toHaveText(T.ativo);

  const gravados = await jogadoresChamados("Naaldi");
  expect(gravados).toHaveLength(1);
  expect(gravados[0]).toMatchObject({ tipo: "avulso", ativo: true });
});

test("CT-A009 CA-07 gravar sem nome marca o campo nome e não cadastra ninguém", async ({
  page,
}) => {
  await criarJogador({ nome: "Zico" });
  await entrarComoOrganizador(page);
  await abrirJogadores(page);
  const linhasAntes = await page.getByRole("row").count();
  const antes = await contarTabelas();

  await abrirCadastro(page);
  const nome = page.getByLabel(T.nome, { exact: true });
  for (const valor of ["", "   "]) {
    await nome.fill(valor);
    await salvarDados(page).click();
    await esperarCampoMarcado(nome, T.nomeVazio);
    expect(await contarTabelas()).toEqual(antes);
  }

  await abrirJogadores(page);
  await expect(page.getByRole("row")).toHaveCount(linhasAntes);
  await expect(linhasDoJogador(page, "Zico")).toHaveCount(1);
  expect(await contarTabelas()).toEqual(antes);
});

test("CT-A010 CA-08 recusa apelido repetido pela chave de nome no mesmo jogador", async ({
  page,
}) => {
  const joao = await criarJogador({ nome: "João" });
  await criarApelido(joao, "Joao Pedro", "cadastro");
  await entrarComoOrganizador(page);
  await abrirJogador(page, joao, "João");

  const apelidos = cartao(page, T.apelidos);
  const novo = apelidos.getByLabel(T.novoApelido, { exact: true });
  for (const texto of ["  JOÃO   pedro ", "*Joao* Pedro 🔥"]) {
    await novo.fill(texto);
    await acao(apelidos, T.adicionar).click();
    await esperarCampoMarcado(novo, T.apelidoRepetido);
  }

  await abrirJogador(page, joao, "João");
  await expect(
    cartao(page, T.apelidos).getByRole("row").filter({ hasText: "Joao Pedro" }),
  ).toHaveCount(1);
  expect(await apelidosDe(joao)).toEqual([{ texto: "Joao Pedro", origem: "cadastro" }]);
});

test("CT-A011 CA-09 apelido igual ao de outro jogador avisa a dúvida e é gravado", async ({
  page,
}) => {
  const silva = await criarJogador({ nome: "Bruno Silva" });
  await criarApelido(silva, "Bruno", "cadastro");
  const costa = await criarJogador({ nome: "Bruno Costa" });
  await entrarComoOrganizador(page);
  await abrirJogador(page, costa, "Bruno Costa");

  const apelidos = cartao(page, T.apelidos);
  await apelidos.getByLabel(T.novoApelido, { exact: true }).fill("Bruno");
  await acao(apelidos, T.adicionar).click();

  await expect(mensagem(page, T.apelidoDeOutro("Bruno", "Bruno Silva"))).toBeVisible();

  await abrirJogador(page, costa, "Bruno Costa");
  const linha = cartao(page, T.apelidos)
    .getByRole("row")
    .filter({ has: page.getByRole("cell", { name: "Bruno", exact: true }) });
  await expect(linha).toHaveCount(1);
  await expect(linha.getByRole("cell", { name: "cadastro", exact: true })).toBeVisible();
  expect(await apelidosDe(costa)).toEqual([{ texto: "Bruno", origem: "cadastro" }]);
});

test("CT-A012 CA-10 jogador com presença não é excluído e pode ser inativado", async ({ page }) => {
  const naaldi = await criarJogador({ nome: "Naaldi" });
  await criarJogoConferido("2026-12-03", [naaldi]);
  await entrarComoOrganizador(page);
  await abrirJogador(page, naaldi, "Naaldi");

  await acao(page, T.excluirJogador).click();
  await expect(dialogo(page)).toContainText(T.confirmarExclusao("Naaldi"));
  await acao(dialogo(page), T.excluir).click();

  await expect(dialogo(page)).toContainText(T.exclusaoBloqueada("Naaldi"));
  expect(await jogadoresChamados("Naaldi")).toHaveLength(1);
  await acao(dialogo(page), T.inativar).click();
  await expect(mensagem(page, T.jogadorInativado)).toBeVisible();

  await abrirJogadores(page);
  await filtrarSituacao(page, "Todos");
  const linha = linhasDoJogador(page, "Naaldi");
  await expect(linha).toHaveCount(1);
  await expect(await celula(page, linha, T.situacao)).toHaveText(T.inativo);
  expect((await jogadoresChamados("Naaldi"))[0]?.ativo).toBe(false);
});

test("CT-A013 CA-11 recusa o jogador como convidante de si mesmo", async ({ page }) => {
  const patrick = await criarJogador({ nome: "Patrick" });
  await entrarComoOrganizador(page);
  await abrirJogador(page, patrick, "Patrick");

  await escolherConvidante(page, "Patrick");
  await salvarDados(page).click();

  await esperarCampoMarcado(page.getByLabel(T.convidadoPor, { exact: true }), T.convidanteIgual);
  await expect(mensagem(page, T.alteracoesSalvas)).toHaveCount(0);
  expect((await jogadoresChamados("Patrick"))[0]?.convidante_id).toBeNull();

  await abrirJogador(page, patrick, "Patrick");
  await expect(page.getByLabel(T.convidadoPor, { exact: true })).toHaveValue("");
});

test("CT-A014 CA-12 mudar o tipo para avulso não muda a mensalidade já gerada", async ({
  page,
}) => {
  const marcos = await criarJogador({ nome: "Marcos", tipo: "mensalista" });
  const mensalidade = await criarMensalidadeAberta(marcos, "2026-12-01", 12000, "2026-12-10");
  const antes = await lerCobranca(mensalidade);
  expect(antes).toMatchObject({ tipo: "mensalidade", valor_centavos: "12000", situacao: "aberta" });

  await entrarComoOrganizador(page);
  await abrirJogador(page, marcos, "Marcos");
  await expect(page.getByRole("radio", { name: T.mensalista, exact: true })).toBeChecked();
  await page.getByRole("radio", { name: T.avulso, exact: true }).check();
  await expect(mensagem(page, T.mudancaDeTipo)).toBeVisible();
  await salvarDados(page).click();
  await expect(mensagem(page, T.alteracoesSalvas)).toBeVisible();

  expect((await jogadoresChamados("Marcos"))[0]?.tipo).toBe("avulso");
  expect(await lerCobranca(mensalidade)).toEqual(antes);
});

test("CT-A015 A4 E4 RN-10 exclui jogador sem registro com foto, contatos e benefício; convidante não é excluído", async ({
  page,
}) => {
  const imagens = await imagensDeTeste(page);
  const semRegistro = await criarJogador({
    nome: "Sem Registro",
    contatos: { telefone: "11912345678" },
  });
  await criarFoto(semRegistro, {
    bytes: imagens.azul1mb.arquivo.buffer,
    mime: "image/jpeg",
    largura: imagens.azul1mb.largura,
    altura: imagens.azul1mb.altura,
  });
  await criarBeneficio(semRegistro, 50, "organiza a lista");
  const andre = await criarJogador({ nome: "André" });
  await criarJogador({ nome: "Alexsandro", convidanteId: andre });
  expect(await contatosGravados(semRegistro)).toMatchObject({ telefone: "11912345678" });

  await entrarComoOrganizador(page);
  const fotoAntes = await page.request.get(`/api/jogadores/${String(semRegistro)}/foto`);
  expect(fotoAntes.status()).toBe(200);

  await abrirJogador(page, semRegistro, "Sem Registro");
  await acao(page, T.excluirJogador).click();
  await expect(dialogo(page)).toContainText(T.confirmarExclusao("Sem Registro"));
  await acao(dialogo(page), T.excluir).click();

  await expect(page).toHaveURL(/\/jogadores(\?.*)?$/);
  await filtrarSituacao(page, "Todos");
  await expect(linhasDoJogador(page, "André")).toHaveCount(1);
  await expect(linhasDoJogador(page, "Sem Registro")).toHaveCount(0);
  const fotoDepois = await page.request.get(`/api/jogadores/${String(semRegistro)}/foto`);
  expect(fotoDepois.status()).toBe(404);
  expect(await jogadoresChamados("Sem Registro")).toHaveLength(0);
  expect(await fotoGravada(semRegistro)).toBeNull();

  await abrirJogador(page, andre, "André");
  await acao(page, T.excluirJogador).click();
  await acao(dialogo(page), T.excluir).click();
  await expect(dialogo(page)).toContainText(T.exclusaoBloqueada("André"));
  await expect(acao(dialogo(page), T.inativar)).toBeVisible();
  expect(await jogadoresChamados("André")).toHaveLength(1);
});

test("CT-A016 A5 RN-04 nome repetido pede confirmação e só grava depois dela", async ({ page }) => {
  await criarJogador({ nome: "Bruno Silva" });
  await entrarComoOrganizador(page);
  await abrirCadastro(page);
  const antes = await contarTabelas();

  await page.getByLabel(T.nome, { exact: true }).fill("Bruno Silva");
  await salvarDados(page).click();

  await expect(dialogo(page)).toContainText(T.nomeRepetido("Bruno Silva"));
  expect(await contarTabelas()).toEqual(antes);
  await acao(dialogo(page), T.cadastrar).click();

  await expect(mensagem(page, T.jogadorCadastrado)).toBeVisible();
  expect(await jogadoresChamados("Bruno Silva")).toHaveLength(2);
  await abrirJogadores(page);
  await expect(linhasDoJogador(page, "Bruno Silva")).toHaveCount(2);
});
