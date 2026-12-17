// Cartão Benefício de T-04 (UC-17 passo 1, A1 a A3, E3; protótipo t04-jogador.html, estados de benefício).
// Sem benefício: "Conceder benefício". Com benefício: descrição, contribuição, data, "Alterar" e "Revogar".
// Conceder e alterar abrem D-05; revogar pede confirmação. Nenhuma ação muda cobrança já gerada (RN-85).
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useId, useState } from "react";
import { revogarBeneficio, type BeneficioGravado } from "../../api/beneficio.ts";
import { CHAVE_JOGADORES, chaveDoJogador, type Jogador } from "../../api/jogadores.ts";
import { Dialogo } from "../../componentes/Dialogo.tsx";
import { dataCurta } from "../../util/datas.ts";
import { DialogoBeneficio } from "../d05-beneficio/DialogoBeneficio.tsx";
import {
  TEXTOS_BENEFICIO as T,
  descricaoDoBeneficio,
  descricaoNaFrase,
} from "../d05-beneficio/textos.ts";

interface Mensagem {
  erro: boolean;
  texto: string;
}

type Aberto = "nenhum" | "formulario" | "revogar";

export function CartaoBeneficio({
  jogador,
  aoMensagem,
}: {
  jogador: Jogador;
  aoMensagem: (mensagem: Mensagem | null) => void;
}) {
  const clienteDeConsultas = useQueryClient();
  const idTitulo = useId();
  const [aberto, setAberto] = useState<Aberto>("nenhum");
  // O contrato só traz "desde"; o rótulo "Alterado em" vale depois de uma alteração feita nesta tela.
  const [alterado, setAlterado] = useState(false);
  const beneficio = jogador.beneficio;

  const revogacao = useMutation({ mutationFn: () => revogarBeneficio(jogador.id) });

  function atualizar(novo: Jogador["beneficio"]): void {
    clienteDeConsultas.setQueryData<Jogador>(chaveDoJogador(jogador.id), (atual) =>
      atual === undefined ? atual : { ...atual, beneficio: novo },
    );
    void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_JOGADORES });
  }

  function gravado(resposta: BeneficioGravado): void {
    atualizar(resposta.beneficio);
    setAlterado(!resposta.concedido);
    setAberto("nenhum");
    aoMensagem({ erro: false, texto: resposta.concedido ? T.concedido : T.alterado });
  }

  async function revogar(): Promise<void> {
    aoMensagem(null);
    try {
      await revogacao.mutateAsync();
      atualizar(null);
      setAlterado(false);
      aoMensagem({ erro: false, texto: T.revogado });
    } catch {
      aoMensagem({ erro: true, texto: T.erroAoRevogar });
    }
    setAberto("nenhum");
  }

  function abrir(qual: Aberto): void {
    aoMensagem(null);
    setAberto(qual);
  }

  return (
    <>
      <section className="cartao" aria-labelledby={idTitulo} style={{ maxWidth: "640px" }}>
        {beneficio === null ? (
          <>
            <h2 id={idTitulo}>{T.beneficio}</h2>
            <p className="fraco">{T.semBeneficio}</p>
            <button
              className="btn sec"
              type="button"
              onClick={() => {
                abrir("formulario");
              }}
            >
              {T.conceder}
            </button>
          </>
        ) : (
          <>
            <div className="cabecalho" style={{ marginBottom: "8px" }}>
              <h2 id={idTitulo} style={{ margin: 0 }}>
                {T.beneficio}
              </h2>
              <div className="acoes">
                <button
                  className="btn sec peq"
                  type="button"
                  onClick={() => {
                    abrir("formulario");
                  }}
                >
                  {T.alterar}
                </button>
                <button
                  className="btn perigo-sec peq"
                  type="button"
                  onClick={() => {
                    abrir("revogar");
                  }}
                >
                  {T.revogar}
                </button>
              </div>
            </div>
            <p
              className="numero-grande"
              style={{ fontSize: "var(--texto-xl)", marginBottom: "4px" }}
            >
              {descricaoDoBeneficio(beneficio.percentual)}
            </p>
            <dl className="dados">
              <dt>{T.contribuicao}</dt>
              <dd>{beneficio.contribuicao}</dd>
              <dt>{alterado ? T.alteradoEm : T.concedidoEm}</dt>
              <dd>{dataCurta(beneficio.desde)}</dd>
            </dl>
            <p className="pequeno fraco" style={{ margin: 0 }}>
              {T.nota}
            </p>
          </>
        )}
      </section>
      {aberto === "formulario" && (
        <DialogoBeneficio
          jogadorId={jogador.id}
          nome={jogador.nome}
          atual={beneficio}
          aoGravar={gravado}
          aoCancelar={() => {
            setAberto("nenhum");
          }}
        />
      )}
      {aberto === "revogar" && beneficio !== null && (
        <Dialogo
          perigo
          titulo={T.tituloRevogar}
          texto={T.confirmarRevogar(jogador.nome, descricaoNaFrase(beneficio.percentual))}
          cancelar={T.cancelar}
          confirmar={T.revogarBeneficio}
          ocupado={revogacao.isPending}
          textoOcupado={T.revogando}
          aoCancelar={() => {
            setAberto("nenhum");
          }}
          aoConfirmar={() => {
            void revogar();
          }}
        />
      )}
    </>
  );
}
