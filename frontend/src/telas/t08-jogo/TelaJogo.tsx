// T-08 Jogo (UC-04 passos 5 e 7, A2, A3, A4; UC-14; protótipo t08-jogo.html). Dados do jogo, etiqueta "Partida
// avulsa" (RN-14), marcação "conta nas partidas" (RN-76), lista por seção e versões do texto. Jogo migrado é só
// consulta (RN-16).
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useState } from "react";
import { Link, useLocation, useNavigate, useParams } from "react-router";
import {
  CHAVE_JOGOS,
  chaveDoJogo,
  excluirJogo,
  marcarContaNasPartidas,
  verJogo,
  type JogoCompleto,
  type PresencaNoJogo,
} from "../../api/jogos.ts";
import { Dialogo } from "../../componentes/Dialogo.tsx";
import { dataComDiaDaSemana, dataCurta, dataDoMomento, mesDaData } from "../../util/datas.ts";
import { DialogoJogo } from "../d04-abrir-jogo/DialogoJogo.tsx";
import { TEXTOS_JOGOS as T } from "../d04-abrir-jogo/textos.ts";
import type { EstadoDeJogos } from "../t06-jogos/TelaJogos.tsx";

interface Mensagem {
  erro: boolean;
  texto: string;
  verPendencias?: boolean;
}

const SECOES = [
  { secao: "goleiro_fixo", titulo: T.t08GoleiroFixo, vazio: T.t08NenhumGoleiro },
  { secao: "linha", titulo: T.t08Linha, vazio: T.t08NenhumNaLinha },
  { secao: "reserva", titulo: T.t08Reserva, vazio: T.t08NenhumReserva },
] as const;

function EtiquetaDaSituacao({ situacao }: { situacao: PresencaNoJogo["situacao"] }) {
  if (situacao === "presente") return <span className="etq sucesso">{T.t08Presente}</span>;
  if (situacao === "falta") return <span className="etq erro">{T.t08Falta}</span>;
  return <span className="etq">{T.t08Reserva}</span>;
}

function LinkDoJogador({ presenca }: { presenca: PresencaNoJogo }) {
  return <Link to={`/jogadores/${String(presenca.jogador.id)}`}>{presenca.jogador.nome}</Link>;
}

function Totais({ jogo }: { jogo: JogoCompleto }) {
  return (
    <div className="grade-4" style={{ marginBottom: "16px" }}>
      <div className="cartao">
        <span className="fraco">{T.t08Presentes}</span>
        <div className="numero-grande">{jogo.totais.presentes}</div>
      </div>
      <div className="cartao">
        <span className="fraco">{T.t08Faltas}</span>
        <div className="numero-grande">{jogo.totais.faltas}</div>
      </div>
      <div className="cartao">
        <span className="fraco">{T.t08Reservas}</span>
        <div className="numero-grande">{jogo.totais.reservas}</div>
      </div>
    </div>
  );
}

function ListaDoSistema({ presencas }: { presencas: PresencaNoJogo[] }) {
  return (
    <div className="tabela-moldura">
      <table>
        <thead>
          <tr>
            <th scope="col">{T.t08ColunaNumero}</th>
            <th scope="col">{T.t08ColunaJogador}</th>
            <th scope="col">{T.t08ColunaComoEscrito}</th>
            <th scope="col">{T.t08ColunaSituacao}</th>
            <th scope="col">{T.t08ColunaAnotacao}</th>
          </tr>
        </thead>
        <tbody>
          {SECOES.map(({ secao, titulo, vazio }) => {
            const daSecao = presencas.filter((p) => p.secao === secao);
            return [
              <tr className="grupo" key={secao}>
                <th colSpan={5} scope="colgroup">
                  {titulo}
                </th>
              </tr>,
              daSecao.length === 0 ? (
                <tr key={`${secao}-vazio`}>
                  <td colSpan={5} className="fraco">
                    {vazio}
                  </td>
                </tr>
              ) : (
                daSecao.map((presenca) => (
                  <tr key={`${secao}-${String(presenca.jogador.id)}`}>
                    <td>{presenca.numero ?? "—"}</td>
                    <td>
                      <LinkDoJogador presenca={presenca} />
                    </td>
                    <td className="mono">{presenca.nomeComoEscrito}</td>
                    <td>
                      <EtiquetaDaSituacao situacao={presenca.situacao} />
                    </td>
                    <td className="fraco">{presenca.anotacao}</td>
                  </tr>
                ))
              ),
            ];
          })}
        </tbody>
      </table>
    </div>
  );
}

function ListaMigrada({ presencas }: { presencas: PresencaNoJogo[] }) {
  return (
    <div className="tabela-moldura">
      <table>
        <thead>
          <tr>
            <th scope="col">{T.t08ColunaJogador}</th>
            <th scope="col">{T.t08ColunaComoEscrito}</th>
            <th scope="col">{T.t08ColunaSituacao}</th>
          </tr>
        </thead>
        <tbody>
          <tr className="grupo">
            <th colSpan={3} scope="colgroup">
              {T.t08GrupoMigrado}
            </th>
          </tr>
          {presencas.map((presenca) => (
            <tr key={presenca.jogador.id}>
              <td>
                <LinkDoJogador presenca={presenca} />
              </td>
              <td></td>
              <td>
                <EtiquetaDaSituacao situacao={presenca.situacao} />
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}

function TextosDaLista({ jogo }: { jogo: JogoCompleto }) {
  return (
    <>
      {jogo.versaoAtual !== null && (
        <details className="grupo-recolhivel">
          <summary>{T.t08TextoAtual(dataDoMomento(jogo.versaoAtual.confirmadaEm))}</summary>
          <div className="conteudo">
            <pre className="folha">{jogo.versaoAtual.texto}</pre>
          </div>
        </details>
      )}
      {jogo.versoesAnteriores.length > 0 && (
        <details className="grupo-recolhivel">
          <summary>{T.t08VersoesAnteriores(jogo.versoesAnteriores.length)}</summary>
          <div className="conteudo">
            {jogo.versoesAnteriores.map((versao) => (
              <div key={versao.id}>
                <p className="fraco pequeno">
                  {T.t08VersaoAnterior(
                    dataDoMomento(versao.confirmadaEm),
                    dataDoMomento(versao.substituidaEm),
                  )}
                </p>
                <pre className="folha">{versao.texto}</pre>
              </div>
            ))}
          </div>
        </details>
      )}
    </>
  );
}

function Marcacao({
  jogo,
  aoMensagem,
}: {
  jogo: JogoCompleto;
  aoMensagem: (mensagem: Mensagem | null) => void;
}) {
  const clienteDeConsultas = useQueryClient();
  const mes = mesDaData(jogo.data);
  const mudanca = useMutation({
    mutationFn: (conta: boolean) => marcarContaNasPartidas(jogo.id, conta),
  });

  if (jogo.origem === "migracao") {
    return (
      <div className="marcacao">
        <span className="texto">{T.t08MarcacaoMigrado}</span>
      </div>
    );
  }

  const conta = jogo.contaNasPartidas === true;

  async function mudar(): Promise<void> {
    aoMensagem(null);
    try {
      const salvo = await mudanca.mutateAsync(!conta);
      clienteDeConsultas.setQueryData<JogoCompleto>(chaveDoJogo(jogo.id), (atual) =>
        atual === undefined ? atual : { ...atual, contaNasPartidas: salvo.contaNasPartidas },
      );
      void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_JOGOS });
      aoMensagem({
        erro: false,
        texto: salvo.contaNasPartidas === true ? T.t08PassouAContar(mes) : T.t08DeixouDeContar(mes),
      });
    } catch {
      aoMensagem({ erro: true, texto: T.t08MarcacaoErro });
      void clienteDeConsultas.invalidateQueries({ queryKey: chaveDoJogo(jogo.id) });
    }
  }

  return (
    <div className="marcacao">
      <span className="texto">{conta ? T.t08MarcacaoConta(mes) : T.t08MarcacaoNaoConta(mes)}</span>
      <button
        className="btn sec peq"
        type="button"
        disabled={mudanca.isPending}
        onClick={() => {
          void mudar();
        }}
      >
        {conta ? T.t08NaoContarNasPartidas : T.t08ContarNasPartidas}
      </button>
      <span className="pequeno fraco">{T.t08MarcacaoNota}</span>
    </div>
  );
}

function ConteudoDoJogo({ jogo }: { jogo: JogoCompleto }) {
  const navegar = useNavigate();
  const local = useLocation();
  const clienteDeConsultas = useQueryClient();
  const estado = local.state as EstadoDeJogos | null;
  const [mensagem, setMensagem] = useState<Mensagem | null>(
    estado?.mensagem === undefined
      ? null
      : { erro: false, texto: estado.mensagem, verPendencias: estado.verPendencias === true },
  );
  const [editando, setEditando] = useState(false);
  const [excluindo, setExcluindo] = useState(false);
  const exclusao = useMutation({ mutationFn: () => excluirJogo(jogo.id) });

  const aberto = jogo.situacao === "aberto";
  const doSistema = jogo.origem === "sistema";
  const semLista = jogo.versaoAtual === null && jogo.presencas.length === 0;

  async function excluir(): Promise<void> {
    setMensagem(null);
    try {
      await exclusao.mutateAsync();
      clienteDeConsultas.removeQueries({ queryKey: chaveDoJogo(jogo.id) });
      await clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_JOGOS });
      const estadoDeJogos: EstadoDeJogos = {
        mensagem: T.t06Excluido(dataCurta(jogo.data), jogo.local.nome),
      };
      await navegar("/jogos", { state: estadoDeJogos });
    } catch {
      setExcluindo(false);
      setMensagem({ erro: true, texto: T.t08ErroAoExcluir });
      void clienteDeConsultas.invalidateQueries({ queryKey: chaveDoJogo(jogo.id) });
    }
  }

  return (
    <>
      {mensagem !== null &&
        (mensagem.erro ? (
          <div className="msg erro" role="alert">
            {mensagem.texto}
          </div>
        ) : (
          <div className="msg sucesso" role="status">
            {mensagem.texto}
            {mensagem.verPendencias === true && (
              <>
                {" "}
                <Link to="/pendencias">{T.t08VerPendencias}</Link>
              </>
            )}
          </div>
        ))}
      <div className="cabecalho">
        <div>
          <h1>
            {T.t08Titulo(dataComDiaDaSemana(jogo.data))}
            <Link to={`/configuracoes/locais/${String(jogo.local.id)}`}>{jogo.local.nome}</Link>
          </h1>
          <p className="sub">
            {T.t08Origem(doSistema ? "sistema" : "migração")} ·{" "}
            <span className={aberto ? "etq aviso" : "etq sucesso"}>
              {aberto ? T.aberto : T.conferido}
            </span>
            {jogo.partidaAvulsa && (
              <>
                {" · "}
                <span className="etq aviso">{T.etiquetaPartidaAvulsa}</span>
              </>
            )}
          </p>
        </div>
        {aberto && (
          <div className="acoes">
            <button
              className="btn sec"
              type="button"
              onClick={() => {
                setMensagem(null);
                setEditando(true);
              }}
            >
              {T.t08Editar}
            </button>
            <button
              className="btn perigo-sec"
              type="button"
              onClick={() => {
                setExcluindo(true);
              }}
            >
              {T.t08Excluir}
            </button>
          </div>
        )}
        {!aberto && doSistema && (
          <Link className="btn sec" to={`/jogos/${String(jogo.id)}/lista`}>
            {T.t08ColarDeNovo}
          </Link>
        )}
      </div>
      {!doSistema && <div className="msg info">{T.t08Migrado}</div>}
      <Marcacao jogo={jogo} aoMensagem={setMensagem} />
      {semLista && aberto ? (
        <div className="vazio">
          <p>{T.t08SemLista}</p>
          <Link className="btn" to={`/jogos/${String(jogo.id)}/lista`}>
            {T.t08ColarLista}
          </Link>
        </div>
      ) : (
        <>
          <Totais jogo={jogo} />
          {doSistema ? (
            <ListaDoSistema presencas={jogo.presencas} />
          ) : (
            <ListaMigrada presencas={jogo.presencas} />
          )}
          {doSistema && <TextosDaLista jogo={jogo} />}
        </>
      )}
      {editando && (
        <DialogoJogo
          jogo={jogo}
          aoFechar={() => {
            setEditando(false);
          }}
          aoSalvar={() => {
            setEditando(false);
          }}
        />
      )}
      {excluindo && (
        <Dialogo
          titulo={T.t08Excluir}
          texto={T.t08ConfirmarExclusao(dataCurta(jogo.data), jogo.local.nome)}
          confirmar={T.t08ExcluirBotao}
          cancelar={T.cancelar}
          textoOcupado={T.t08Excluindo}
          ocupado={exclusao.isPending}
          perigo
          aoConfirmar={() => {
            void excluir();
          }}
          aoCancelar={() => {
            setExcluindo(false);
          }}
        />
      )}
    </>
  );
}

export function TelaJogo() {
  const { id } = useParams();
  const idDoJogo = Number(id);
  const consulta = useQuery({
    queryKey: chaveDoJogo(idDoJogo),
    queryFn: () => verJogo(idDoJogo),
    enabled: Number.isInteger(idDoJogo),
  });

  let conteudo;
  if (consulta.isPending) {
    conteudo = (
      <div className="cartao" aria-busy="true">
        <span className="esqueleto" style={{ width: "40%", height: "28px" }}></span>
        <span className="esqueleto" style={{ width: "30%" }}></span>
        <span className="esqueleto" style={{ width: "90%" }}></span>
      </div>
    );
  } else if (consulta.isError) {
    conteudo = (
      <div className="msg erro" role="alert">
        <p>{T.t08Erro}</p>
        <button
          className="btn sec peq"
          type="button"
          onClick={() => {
            void consulta.refetch();
          }}
        >
          {T.tentarDeNovo}
        </button>
      </div>
    );
  } else {
    conteudo = <ConteudoDoJogo key={consulta.data.id} jogo={consulta.data} />;
  }

  return (
    <>
      <p className="pequeno">
        <Link to="/jogos">{T.t08Jogos}</Link> ›
      </p>
      {conteudo}
    </>
  );
}
