// T-06 Jogos (UC-04, UC-14 A1; protótipo t06-jogos.html). Lista os jogos da data mais recente para a mais antiga e,
// na mesma data, por local (RN-13), com a etiqueta "Partida avulsa" (RN-14) e a marcação (RN-76). Abre D-04.
import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { Link, useLocation } from "react-router";
import {
  CHAVE_JOGOS,
  listarJogos,
  type FiltroDeJogos,
  type JogoNaLista,
  type Origem,
} from "../../api/jogos.ts";
import { dataComDiaDaSemana } from "../../util/datas.ts";
import { DialogoJogo } from "../d04-abrir-jogo/DialogoJogo.tsx";
import { TEXTOS_JOGOS as T } from "../d04-abrir-jogo/textos.ts";

/** Estado de navegação vindo de T-08 depois de excluir (UC-04 A3). */
export interface EstadoDeJogos {
  mensagem?: string;
  /** Depois da substituição com pendência criada: a mensagem traz "Ver pendências" (UC-06 passo 5). */
  verPendencias?: boolean;
}

function emOrdemDaTela(jogos: readonly JogoNaLista[]): JogoNaLista[] {
  return [...jogos].sort((a, b) => {
    if (a.data !== b.data) return a.data < b.data ? 1 : -1;
    const local = a.local.nome.localeCompare(b.local.nome, "pt-BR");
    return local !== 0 ? local : a.id - b.id;
  });
}

function LinhaDoJogo({ jogo }: { jogo: JogoNaLista }) {
  const aberto = jogo.situacao === "aberto";
  const conta = jogo.contaNasPartidas !== false;
  return (
    <tr>
      <td>
        <Link to={`/jogos/${String(jogo.id)}`}>{dataComDiaDaSemana(jogo.data)}</Link>
        {jogo.partidaAvulsa && (
          <>
            {" "}
            <span className="etq aviso">{T.etiquetaPartidaAvulsa}</span>
          </>
        )}
      </td>
      <td>{jogo.local.nome}</td>
      <td>{jogo.origem === "sistema" ? T.sistema : T.migracao}</td>
      <td>
        <span className={aberto ? "etq aviso" : "etq sucesso"}>
          {aberto ? T.aberto : T.conferido}
        </span>
      </td>
      <td>{conta ? T.t06Conta : T.t06NaoConta}</td>
      <td className="valor">{aberto ? "—" : jogo.presentes}</td>
      <td className="valor">{aberto ? "—" : jogo.faltas}</td>
    </tr>
  );
}

export function TelaJogos() {
  const local = useLocation();
  const estado = local.state as EstadoDeJogos | null;
  const [abrindo, setAbrindo] = useState(false);
  const [de, setDe] = useState("");
  const [ate, setAte] = useState("");
  const [origem, setOrigem] = useState<"" | Origem>("");
  const [filtro, setFiltro] = useState<FiltroDeJogos>({});

  const consulta = useQuery({
    queryKey: [...CHAVE_JOGOS, filtro],
    queryFn: () => listarJogos(filtro),
  });
  const filtrado = Object.values(filtro).some((valor) => valor !== undefined && valor !== "");

  let conteudo;
  if (consulta.isPending) {
    conteudo = (
      <div className="cartao" aria-busy="true">
        <span className="esqueleto" style={{ width: "90%" }}></span>
        <span className="esqueleto" style={{ width: "90%" }}></span>
        <span className="esqueleto" style={{ width: "90%" }}></span>
      </div>
    );
  } else if (consulta.isError) {
    conteudo = (
      <div className="msg erro" role="alert">
        <p>{T.t06Erro}</p>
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
  } else if (consulta.data.length === 0) {
    conteudo = filtrado ? (
      <div className="vazio" role="status">
        <p>{T.t06VazioNoPeriodo}</p>
      </div>
    ) : (
      <div className="vazio">
        <p>{T.t06Vazio}</p>
      </div>
    );
  } else {
    conteudo = (
      <div className="tabela-moldura">
        <table>
          <thead>
            <tr>
              <th scope="col">{T.t06ColunaData}</th>
              <th scope="col">{T.t06ColunaLocal}</th>
              <th scope="col">{T.t06ColunaOrigem}</th>
              <th scope="col">{T.t06ColunaSituacao}</th>
              <th scope="col">{T.t06ColunaPartidas}</th>
              <th scope="col" className="valor">
                {T.t06ColunaPresentes}
              </th>
              <th scope="col" className="valor">
                {T.t06ColunaFaltas}
              </th>
            </tr>
          </thead>
          <tbody>
            {emOrdemDaTela(consulta.data).map((jogo) => (
              <LinhaDoJogo key={jogo.id} jogo={jogo} />
            ))}
          </tbody>
        </table>
      </div>
    );
  }

  return (
    <>
      <div className="cabecalho">
        <h1>{T.t06Titulo}</h1>
        <button
          className="btn"
          type="button"
          onClick={() => {
            setAbrindo(true);
          }}
        >
          {T.d04Titulo}
        </button>
      </div>
      {estado?.mensagem !== undefined && (
        <div className="msg sucesso" role="status">
          {estado.mensagem}
        </div>
      )}
      <form
        className="barra-filtros"
        noValidate
        onSubmit={(evento) => {
          evento.preventDefault();
          const novo: FiltroDeJogos = {};
          if (de !== "") novo.de = de;
          if (ate !== "") novo.ate = ate;
          if (origem !== "") novo.origem = origem;
          setFiltro(novo);
        }}
      >
        <div className="campo">
          <label htmlFor="jogos-de">{T.t06De}</label>
          <input
            id="jogos-de"
            type="date"
            value={de}
            onChange={(evento) => {
              setDe(evento.target.value);
            }}
          />
        </div>
        <div className="campo">
          <label htmlFor="jogos-ate">{T.t06Ate}</label>
          <input
            id="jogos-ate"
            type="date"
            value={ate}
            onChange={(evento) => {
              setAte(evento.target.value);
            }}
          />
        </div>
        <div className="campo">
          <label htmlFor="jogos-origem">{T.t06Origem}</label>
          <select
            id="jogos-origem"
            value={origem}
            onChange={(evento) => {
              setOrigem(evento.target.value as "" | Origem);
            }}
          >
            <option value="">{T.t06Todos}</option>
            <option value="sistema">{T.sistema}</option>
            <option value="migracao">{T.migracao}</option>
          </select>
        </div>
        <button className="btn sec" type="submit">
          {T.t06Filtrar}
        </button>
      </form>
      {conteudo}
      {abrindo && (
        <DialogoJogo
          aoFechar={() => {
            setAbrindo(false);
          }}
        />
      )}
    </>
  );
}
