// T-02 Início (UC-01 passo 4, UC-04; protótipo t02-inicio.html). Abrir jogo (D-04), aviso sem dias de jogo e o
// bloco de jogos abertos, cada bloco com a sua chamada. Os blocos de cobranças, pendências e extratos entram com as
// fatias dos seus casos de uso (UC-11, UC-13, UC-10).
import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { Link } from "react-router";
import { CHAVE_DIAS_DE_JOGO, CHAVE_JOGOS, listarDiasDeJogo, listarJogos } from "../../api/jogos.ts";
import { useSessao } from "../../app/sessao.ts";
import { dataComDiaDaSemana } from "../../util/datas.ts";
import { DialogoJogo } from "../d04-abrir-jogo/DialogoJogo.tsx";
import { TEXTOS_JOGOS as TJ } from "../d04-abrir-jogo/textos.ts";

const T = {
  titulo: "Início",
  jogosAbertos: "Jogos abertos",
  nenhumJogoAberto: "Nenhum jogo aberto.",
  erroNoBloco: "Não foi possível carregar.",
  semDiasDeJogo: "Nenhum dia de jogo configurado. Todo jogo aparece como partida avulsa.",
  configurarDias: "Configurar dias de jogo",
} as const;

function JogosAbertos() {
  const consulta = useQuery({
    queryKey: [...CHAVE_JOGOS, { situacao: "aberto" }],
    queryFn: () => listarJogos({ situacao: "aberto" }),
  });

  let conteudo;
  if (consulta.isPending) {
    conteudo = <span className="esqueleto" style={{ width: "70%" }} aria-busy="true"></span>;
  } else if (consulta.isError) {
    conteudo = <p className="fraco">{T.erroNoBloco}</p>;
  } else if (consulta.data.length === 0) {
    conteudo = <p className="fraco">{T.nenhumJogoAberto}</p>;
  } else {
    conteudo = (
      <ul className="lista-simples">
        {consulta.data.map((jogo) => (
          <li key={jogo.id}>
            <Link to={`/jogos/${String(jogo.id)}`}>
              {dataComDiaDaSemana(jogo.data)} · {jogo.local.nome}
            </Link>
            <span>
              {jogo.partidaAvulsa && (
                <>
                  <span className="etq aviso">{TJ.etiquetaPartidaAvulsa}</span>{" "}
                </>
              )}
              <span className="etq aviso">{TJ.aberto}</span>
            </span>
          </li>
        ))}
      </ul>
    );
  }

  return (
    <section className="cartao" aria-labelledby="inicio-jogos-abertos">
      <h2 id="inicio-jogos-abertos">{T.jogosAbertos}</h2>
      {conteudo}
    </section>
  );
}

export function TelaInicio() {
  const { data: sessao } = useSessao();
  const [abrindo, setAbrindo] = useState(false);
  const dias = useQuery({ queryKey: CHAVE_DIAS_DE_JOGO, queryFn: listarDiasDeJogo });
  const semDiasHoje = dias.data !== undefined && !dias.data.some((c) => c.vigente);

  return (
    <>
      <div className="cabecalho">
        <div>
          <h1>{T.titulo}</h1>
          {sessao !== undefined && <p className="sub">{dataComDiaDaSemana(sessao.hoje)}</p>}
        </div>
        <button
          className="btn"
          type="button"
          onClick={() => {
            setAbrindo(true);
          }}
        >
          {TJ.d04Titulo}
        </button>
      </div>
      {semDiasHoje && (
        <div className="msg aviso" role="status">
          {T.semDiasDeJogo} <Link to="/configuracoes/valores">{T.configurarDias}</Link>
        </div>
      )}
      <div className="grade-2">
        <JogosAbertos />
      </div>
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
