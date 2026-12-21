// T-21 Usuários e acessos (RBAC, issue #48): só o administrador. Cadastra quem pode entrar com Google, atribui e
// retira papéis, atribui jogos a organizadores e locais a administradores de locais, e ativa ou desativa usuários,
// jogos e locais.
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { ErroDaApi } from "../../api/cliente.ts";
import {
  atribuirJogo,
  atribuirLocal,
  atribuirPapel,
  buscarCatalogo,
  cadastrarUsuario,
  CHAVE_CATALOGO,
  CHAVE_USUARIOS,
  definirJogoAtivo,
  definirLocalAtivo,
  definirUsuarioAtivo,
  listarUsuarios,
  PAPEIS,
  retirarJogo,
  retirarLocal,
  retirarPapel,
  type Catalogo,
  type Papel,
  type Usuario,
} from "../../api/usuarios.ts";
import { CampoDeTexto } from "../../componentes/CampoDeTexto.tsx";

const T = {
  titulo: "Usuários e acessos",
  cadastrar: "Cadastrar usuário",
  email: "E-mail da conta Google",
  nome: "Nome",
  papeis: "Papéis",
  adicionar: "Cadastrar",
  usuario: "Usuário",
  situacao: "Situação",
  ativo: "Ativo",
  inativo: "Inativo",
  ativar: "Ativar",
  desativar: "Desativar",
  atribuicoes: "Jogos e locais atribuídos",
  jogosDoOrganizador: "Jogos que organiza",
  locaisDoAdministrador: "Locais que administra",
  nenhumUsuario: "Nenhum usuário cadastrado.",
  jogosELocais: "Jogos e locais",
  jogosELocaisAjuda: "Jogo ou local desativado não é alterado por quem o organiza ou administra.",
  jogo: "Jogo",
  local: "Local",
  carregando: "Carregando…",
  falhaAoCarregar: "Não foi possível carregar. Tente de novo.",
  falha: "Não foi possível concluir agora. Tente de novo.",
  salvo: "Alteração salva.",
  papel: {
    administrador: "Administrador",
    organizador: "Organizador",
    atleta: "Atleta",
    administrador_de_locais: "Administrador de locais",
  } satisfies Record<Papel, string>,
  erros: {
    email_invalido: "Informe um e-mail válido.",
    email_ja_existe: "Já existe usuário com este e-mail.",
    ultimo_administrador: "Precisa sobrar ao menos um administrador ativo.",
    acesso_negado: "Seu perfil não permite esta operação.",
  } as Record<string, string>,
} as const;

function textoDoErro(falha: unknown): string {
  if (falha instanceof ErroDaApi) {
    return T.erros[falha.problema.codigo] ?? T.falha;
  }
  return T.falha;
}

function dataCurta(iso: string): string {
  const [ano, mes, dia] = iso.split("-");
  return `${dia ?? ""}/${mes ?? ""}/${ano ?? ""}`;
}

function Cadastro({ aoMensagem }: { aoMensagem: (erro: boolean, texto: string) => void }) {
  const clienteDeConsultas = useQueryClient();
  const [email, setEmail] = useState("");
  const [nome, setNome] = useState("");
  const [papeis, setPapeis] = useState<Papel[]>([]);
  const cadastro = useMutation({ mutationFn: cadastrarUsuario });

  async function enviar(): Promise<void> {
    try {
      await cadastro.mutateAsync({ email, nome, papeis });
      await clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_USUARIOS });
      setEmail("");
      setNome("");
      setPapeis([]);
      aoMensagem(false, T.salvo);
    } catch (falha) {
      aoMensagem(true, textoDoErro(falha));
    }
  }

  return (
    <form
      className="cartao"
      style={{ maxWidth: "720px" }}
      onSubmit={(evento) => {
        evento.preventDefault();
        void enviar();
      }}
    >
      <h2>{T.cadastrar}</h2>
      <CampoDeTexto rotulo={T.email} tipo="email" valor={email} aoMudar={setEmail} />
      <CampoDeTexto rotulo={T.nome} valor={nome} aoMudar={setNome} />
      <fieldset>
        <legend>{T.papeis}</legend>
        {PAPEIS.map((papel) => (
          <label key={papel} style={{ display: "block" }}>
            <input
              type="checkbox"
              checked={papeis.includes(papel)}
              onChange={(evento) => {
                setPapeis(
                  evento.target.checked ? [...papeis, papel] : papeis.filter((p) => p !== papel),
                );
              }}
            />{" "}
            {T.papel[papel]}
          </label>
        ))}
      </fieldset>
      <button className="btn" type="submit" disabled={cadastro.isPending || email.trim() === ""}>
        {T.adicionar}
      </button>
    </form>
  );
}

function LinhaDoUsuario({
  usuario,
  catalogo,
  aoMensagem,
}: {
  usuario: Usuario;
  catalogo: Catalogo | undefined;
  aoMensagem: (erro: boolean, texto: string) => void;
}) {
  const clienteDeConsultas = useQueryClient();
  const alteracao = useMutation({ mutationFn: (acao: () => Promise<Usuario>) => acao() });

  async function alterar(acao: () => Promise<Usuario>): Promise<void> {
    try {
      await alteracao.mutateAsync(acao);
      await clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_USUARIOS });
      aoMensagem(false, T.salvo);
    } catch (falha) {
      aoMensagem(true, textoDoErro(falha));
    }
  }

  return (
    <tr>
      <td>
        <strong>{usuario.nome ?? usuario.email}</strong>
        {usuario.nome !== null && <div className="pequeno fraco">{usuario.email}</div>}
        <details>
          <summary>{T.atribuicoes}</summary>
          <fieldset>
            <legend>{T.jogosDoOrganizador}</legend>
            {(catalogo?.jogos ?? []).map((jogo) => (
              <label key={jogo.id} style={{ display: "block" }}>
                <input
                  type="checkbox"
                  checked={usuario.jogos.includes(jogo.id)}
                  onChange={(evento) => {
                    void alterar(() =>
                      evento.target.checked
                        ? atribuirJogo(usuario.id, jogo.id)
                        : retirarJogo(usuario.id, jogo.id),
                    );
                  }}
                />{" "}
                {dataCurta(jogo.data)} · {jogo.local}
              </label>
            ))}
          </fieldset>
          <fieldset>
            <legend>{T.locaisDoAdministrador}</legend>
            {(catalogo?.locais ?? []).map((local) => (
              <label key={local.id} style={{ display: "block" }}>
                <input
                  type="checkbox"
                  checked={usuario.locais.includes(local.id)}
                  onChange={(evento) => {
                    void alterar(() =>
                      evento.target.checked
                        ? atribuirLocal(usuario.id, local.id)
                        : retirarLocal(usuario.id, local.id),
                    );
                  }}
                />{" "}
                {local.nome}
              </label>
            ))}
          </fieldset>
        </details>
      </td>
      <td>
        {PAPEIS.map((papel) => (
          <label key={papel} style={{ display: "block" }}>
            <input
              type="checkbox"
              checked={usuario.papeis.includes(papel)}
              onChange={(evento) => {
                void alterar(() =>
                  evento.target.checked
                    ? atribuirPapel(usuario.id, papel)
                    : retirarPapel(usuario.id, papel),
                );
              }}
            />{" "}
            {T.papel[papel]}
          </label>
        ))}
      </td>
      <td>
        {usuario.ativo ? T.ativo : T.inativo}{" "}
        <button
          className="btn link peq"
          type="button"
          onClick={() => {
            void alterar(() => definirUsuarioAtivo(usuario.id, !usuario.ativo));
          }}
        >
          {usuario.ativo ? T.desativar : T.ativar}
        </button>
      </td>
    </tr>
  );
}

function JogosELocais({
  catalogo,
  aoMensagem,
}: {
  catalogo: Catalogo;
  aoMensagem: (erro: boolean, texto: string) => void;
}) {
  const clienteDeConsultas = useQueryClient();

  async function alterar(acao: () => Promise<void>): Promise<void> {
    try {
      await acao();
      await clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_CATALOGO });
      aoMensagem(false, T.salvo);
    } catch (falha) {
      aoMensagem(true, textoDoErro(falha));
    }
  }

  return (
    <section>
      <h2>{T.jogosELocais}</h2>
      <p className="fraco">{T.jogosELocaisAjuda}</p>
      <div className="tabela-moldura" style={{ maxWidth: "720px" }}>
        <table>
          <thead>
            <tr>
              <th scope="col">{T.jogo}</th>
              <th scope="col">{T.situacao}</th>
            </tr>
          </thead>
          <tbody>
            {catalogo.jogos.map((jogo) => (
              <tr key={`j${String(jogo.id)}`}>
                <td>
                  {dataCurta(jogo.data)} · {jogo.local}
                </td>
                <td>
                  {jogo.ativo ? T.ativo : T.inativo}{" "}
                  <button
                    className="btn link peq"
                    type="button"
                    onClick={() => {
                      void alterar(() => definirJogoAtivo(jogo.id, !jogo.ativo));
                    }}
                  >
                    {jogo.ativo ? T.desativar : T.ativar}
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
          <thead>
            <tr>
              <th scope="col">{T.local}</th>
              <th scope="col">{T.situacao}</th>
            </tr>
          </thead>
          <tbody>
            {catalogo.locais.map((local) => (
              <tr key={`l${String(local.id)}`}>
                <td>{local.nome}</td>
                <td>
                  {local.ativo ? T.ativo : T.inativo}{" "}
                  <button
                    className="btn link peq"
                    type="button"
                    onClick={() => {
                      void alterar(() => definirLocalAtivo(local.id, !local.ativo));
                    }}
                  >
                    {local.ativo ? T.desativar : T.ativar}
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  );
}

export function TelaUsuarios() {
  const [mensagem, setMensagem] = useState<{ erro: boolean; texto: string } | null>(null);
  const usuarios = useQuery({ queryKey: CHAVE_USUARIOS, queryFn: listarUsuarios });
  const catalogo = useQuery({ queryKey: CHAVE_CATALOGO, queryFn: buscarCatalogo });

  function aoMensagem(erro: boolean, texto: string): void {
    setMensagem({ erro, texto });
  }

  let lista;
  if (usuarios.isPending) {
    lista = <p aria-busy="true">{T.carregando}</p>;
  } else if (usuarios.isError) {
    lista = (
      <div className="msg erro" role="alert">
        {T.falhaAoCarregar}
      </div>
    );
  } else if (usuarios.data.length === 0) {
    lista = <p className="vazio">{T.nenhumUsuario}</p>;
  } else {
    lista = (
      <div className="tabela-moldura" style={{ maxWidth: "720px" }}>
        <table>
          <thead>
            <tr>
              <th scope="col">{T.usuario}</th>
              <th scope="col">{T.papeis}</th>
              <th scope="col">{T.situacao}</th>
            </tr>
          </thead>
          <tbody>
            {usuarios.data.map((usuario) => (
              <LinhaDoUsuario
                key={usuario.id}
                usuario={usuario}
                catalogo={catalogo.data}
                aoMensagem={aoMensagem}
              />
            ))}
          </tbody>
        </table>
      </div>
    );
  }

  return (
    <>
      <div className="cabecalho">
        <h1>{T.titulo}</h1>
      </div>
      {mensagem !== null && (
        <div
          className={mensagem.erro ? "msg erro" : "msg sucesso"}
          role={mensagem.erro ? "alert" : "status"}
        >
          {mensagem.texto}
        </div>
      )}
      <Cadastro aoMensagem={aoMensagem} />
      {lista}
      {catalogo.data !== undefined && (
        <JogosELocais catalogo={catalogo.data} aoMensagem={aoMensagem} />
      )}
    </>
  );
}
