// T-20 Presenças do jogador (UC-14 passos 1 a 3, A2, E1; protótipo t20-presencas.html). Jogos em que o jogador
// estava na lista, migrados e do sistema (RN-63), com os totais calculados pelo servidor (RN-62). Clicar na data
// abre T-08.
import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { Link, useParams } from "react-router";
import { listarJogadores } from "../../api/jogadores.ts";
import {
  chaveDasPresencas,
  presencasDoJogador,
  type JogoDoJogador,
  type Periodo,
  type PresencasDoJogador,
  type SituacaoDaPresenca,
} from "../../api/presencas.ts";
import { dataComDiaDaSemana } from "../../util/datas.ts";
import { TEXTOS_PRESENCAS as T } from "./textos.ts";

function EtiquetaDaSituacao({ situacao }: { situacao: SituacaoDaPresenca }) {
  if (situacao === "presente") return <span className="etq sucesso">{T.presente}</span>;
  if (situacao === "falta") return <span className="etq erro">{T.falta}</span>;
  return <span className="etq">{T.reserva}</span>;
}

function Esqueleto() {
  return (
    <div className="cartao" aria-busy="true">
      <span className="esqueleto" style={{ width: "95%" }}></span>
      <span className="esqueleto" style={{ width: "95%" }}></span>
      <span className="esqueleto" style={{ width: "95%" }}></span>
    </div>
  );
}

/** Campo "Jogador": busca por nome ou apelido e leva a `/jogadores/:id/presencas`. */
function BuscaDeJogador({ nomeAtual }: { nomeAtual: string }) {
  const [texto, setTexto] = useState<string | null>(null);
  const busca = (texto ?? "").trim();
  const consulta = useQuery({
    queryKey: ["jogadores", "busca-presencas", busca],
    queryFn: () => listarJogadores({ busca, situacao: "todos", comBeneficio: false }),
    enabled: busca !== "",
  });

  return (
    <div className="campo">
      <label htmlFor="presencas-jogador">{T.jogador}</label>
      <input
        id="presencas-jogador"
        type="search"
        autoComplete="off"
        placeholder={T.buscarJogador}
        value={texto ?? nomeAtual}
        onChange={(evento) => {
          setTexto(evento.target.value);
        }}
      />
      {busca !== "" && consulta.isSuccess && (
        <div className="cartao sugestoes">
          {consulta.data.length === 0 ? (
            <p className="fraco" role="status">
              {T.nenhumJogador(busca)}
            </p>
          ) : (
            <ul aria-label={T.jogadoresEncontrados}>
              {consulta.data.map((jogador) => (
                <li key={jogador.id}>
                  <Link
                    to={`/jogadores/${String(jogador.id)}/presencas`}
                    onClick={() => {
                      setTexto(null);
                    }}
                  >
                    {jogador.nome}
                  </Link>
                </li>
              ))}
            </ul>
          )}
        </div>
      )}
    </div>
  );
}

function Totais({ totais }: { totais: PresencasDoJogador["totais"] }) {
  return (
    <div className="grade-3" style={{ marginBottom: "16px" }}>
      <div className="cartao">
        <span className="fraco">{T.presencas}</span>
        <div className="numero-grande">{totais.presencas}</div>
      </div>
      <div className="cartao">
        <span className="fraco">{T.faltas}</span>
        <div className="numero-grande">{totais.faltas}</div>
      </div>
      <div className="cartao">
        <span className="fraco">{T.reservas}</span>
        <div className="numero-grande">{totais.reservas}</div>
      </div>
    </div>
  );
}

function LinhaDoJogo({ jogo }: { jogo: JogoDoJogador }) {
  return (
    <tr>
      <td>
        <Link to={`/jogos/${String(jogo.jogoId)}`}>{dataComDiaDaSemana(jogo.data)}</Link>
        {jogo.partidaAvulsa && (
          <>
            {" "}
            <span className="etq aviso">{T.partidaAvulsa}</span>
          </>
        )}
      </td>
      <td>{jogo.local.nome}</td>
      <td>{jogo.origem === "sistema" ? T.sistema : T.migracao}</td>
      <td>
        <EtiquetaDaSituacao situacao={jogo.situacao} />
      </td>
    </tr>
  );
}

function Resultado({ dados, filtrado }: { dados: PresencasDoJogador; filtrado: boolean }) {
  if (dados.jogos.length === 0) {
    return (
      <div className="vazio" role="status">
        <p>{filtrado ? T.semJogosNoPeriodo : T.semJogos}</p>
      </div>
    );
  }
  return (
    <>
      <Totais totais={dados.totais} />
      <div className="tabela-moldura">
        <table>
          <thead>
            <tr>
              <th scope="col">{T.colunaData}</th>
              <th scope="col">{T.colunaLocal}</th>
              <th scope="col">{T.colunaOrigem}</th>
              <th scope="col">{T.colunaSituacao}</th>
            </tr>
          </thead>
          <tbody>
            {dados.jogos.map((jogo) => (
              <LinhaDoJogo key={jogo.jogoId} jogo={jogo} />
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}

function PresencasDoJogadorEscolhido({ jogadorId }: { jogadorId: number }) {
  const [de, setDe] = useState("");
  const [ate, setAte] = useState("");
  const [periodo, setPeriodo] = useState<Periodo>({});
  const consulta = useQuery({
    queryKey: chaveDasPresencas(jogadorId, periodo),
    queryFn: () => presencasDoJogador(jogadorId, periodo),
  });
  const filtrado = periodo.de !== undefined || periodo.ate !== undefined;

  let conteudo;
  if (consulta.isPending) {
    conteudo = <Esqueleto />;
  } else if (consulta.isError) {
    conteudo = (
      <div className="msg erro" role="alert">
        <p>{T.erro}</p>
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
    conteudo = <Resultado dados={consulta.data} filtrado={filtrado} />;
  }

  return (
    <>
      <form
        className="barra-filtros"
        noValidate
        onSubmit={(evento) => {
          evento.preventDefault();
          const novo: Periodo = {};
          if (de !== "") novo.de = de;
          if (ate !== "") novo.ate = ate;
          setPeriodo(novo);
        }}
      >
        <BuscaDeJogador nomeAtual={consulta.data?.jogador.nome ?? ""} />
        <div className="campo">
          <label htmlFor="presencas-de">{T.de}</label>
          <input
            id="presencas-de"
            type="date"
            value={de}
            onChange={(evento) => {
              setDe(evento.target.value);
            }}
          />
        </div>
        <div className="campo">
          <label htmlFor="presencas-ate">{T.ate}</label>
          <input
            id="presencas-ate"
            type="date"
            value={ate}
            onChange={(evento) => {
              setAte(evento.target.value);
            }}
          />
        </div>
        <button className="btn sec" type="submit">
          {T.filtrar}
        </button>
      </form>
      {conteudo}
    </>
  );
}

export function TelaPresencas() {
  const { id } = useParams();
  const jogadorId = id === undefined ? null : Number(id);

  return (
    <>
      <div className="cabecalho">
        <h1>{T.titulo}</h1>
      </div>
      {jogadorId !== null && Number.isInteger(jogadorId) ? (
        <PresencasDoJogadorEscolhido key={jogadorId} jogadorId={jogadorId} />
      ) : (
        <>
          <form
            className="barra-filtros"
            onSubmit={(evento) => {
              evento.preventDefault();
            }}
          >
            <BuscaDeJogador nomeAtual="" />
          </form>
          <div className="vazio">
            <p>{T.semJogador}</p>
          </div>
        </>
      )}
    </>
  );
}
