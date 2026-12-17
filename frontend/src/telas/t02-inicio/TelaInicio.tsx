// T-02 Início (UC-01 passo 4, UC-04, UC-11; protótipo t02-inicio.html). Abrir jogo (D-04), aviso sem dias de jogo e
// os blocos de jogos abertos e de cobranças em aberto (CT-API-26), cada bloco com a sua chamada, para que a falha de
// um não derrube o outro. O bloco de pendências vem de UC-13; o de extratos entra com a fatia do UC-10.
import { useQuery } from "@tanstack/react-query";
import { useState } from "react";
import { Link } from "react-router";
import { buscarResumo, CHAVE_RESUMO } from "../../api/cobrancas.ts";
import { CHAVE_DIAS_DE_JOGO, CHAVE_JOGOS, listarDiasDeJogo, listarJogos } from "../../api/jogos.ts";
import { useSessao } from "../../app/sessao.ts";
import { dataComDiaDaSemana } from "../../util/datas.ts";
import { reais } from "../../util/dinheiro.ts";
import { DialogoJogo } from "../d04-abrir-jogo/DialogoJogo.tsx";
import { TEXTOS_JOGOS as TJ } from "../d04-abrir-jogo/textos.ts";
import { TEXTOS_COBRANCAS_NO_INICIO as TC } from "../t13-cobrancas/textos.ts";
import { BlocoDePendencias } from "../t19-pendencias/BlocoDePendencias.tsx";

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

function CobrancasEmAberto() {
  const consulta = useQuery({ queryKey: CHAVE_RESUMO, queryFn: buscarResumo, gcTime: 0 });

  let conteudo;
  if (consulta.isPending) {
    conteudo = (
      <>
        <span
          className="esqueleto"
          style={{ width: "40%", height: "28px" }}
          aria-busy="true"
        ></span>
        <span className="esqueleto" style={{ width: "55%" }}></span>
      </>
    );
  } else if (consulta.isError) {
    conteudo = (
      <>
        <p className="msg-campo" role="alert">
          {TC.erro}
        </p>
        <button
          className="btn sec peq"
          type="button"
          onClick={() => {
            void consulta.refetch();
          }}
        >
          {TC.tentarDeNovo}
        </button>
      </>
    );
  } else if (consulta.data.quantidade === 0) {
    conteudo = <p className="fraco">{TC.vazio}</p>;
  } else {
    const { totalCentavos, quantidade, vencidas } = consulta.data;
    conteudo = (
      <>
        <p className="numero-grande">{reais(totalCentavos)}</p>
        <p className="fraco">
          {TC.quantidade(quantidade)}
          {vencidas > 0 && (
            <>
              {" · "}
              <span className="etq erro">{TC.vencidas(vencidas)}</span>
            </>
          )}
        </p>
      </>
    );
  }

  return (
    <section
      className={consulta.isError ? "cartao erro" : "cartao"}
      aria-labelledby="inicio-cobrancas"
    >
      <h2 id="inicio-cobrancas">
        {TC.titulo}{" "}
        <Link className="btn link" to="/cobrancas">
          {TC.verTodas}
        </Link>
      </h2>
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
        <CobrancasEmAberto />
        <BlocoDePendencias />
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
