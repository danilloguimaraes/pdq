// D-01 Pagamento em dinheiro (UC-09 passos 2 a 4, A1, E1, E2; protótipo d01-pagamento.html). Valor sugerido igual
// ao saldo e data de hoje (do servidor). O servidor confere saldo, data e situação (CT-API-28) e diz o resultado.
import { useQueryClient } from "@tanstack/react-query";
import { useId, useRef, useState, type KeyboardEvent } from "react";
import { ErroDaApi } from "../../api/cliente.ts";
import { CHAVE_COBRANCAS } from "../../api/cobrancas.ts";
import { pagarEmDinheiro } from "../../api/pagamentos.ts";
import { reais } from "../../util/dinheiro.ts";
import { porPartidas } from "../../util/partidas.ts";
import { mesDaReferencia, textoDoJogo } from "../t13-cobrancas/referencia.ts";
import { TEXTOS_COBRANCAS as TC } from "../t13-cobrancas/textos.ts";
import { centavosDoTexto, textoDoValor } from "../t11-valores/valor.ts";
import type { CobrancaParaPagar } from "./cobrancaParaPagar.ts";
import { TEXTOS_PAGAMENTO as T } from "./textos.ts";

interface Propriedades {
  cobranca: CobrancaParaPagar;
  jogador: string;
  hoje: string;
  aoFechar: () => void;
  /** Chamado depois de gravar e atualizar as consultas, com a mensagem de sucesso. */
  aoRegistrar: (mensagem: string) => void;
}

/** "Avulso · qui, 10/12/2026 · Fair Play" ou "Mensalidade · 12/2026 · R$ 40,00 por 6 partidas". */
function descricao(cobranca: CobrancaParaPagar): string {
  const { referencia } = cobranca;
  if (referencia.jogo !== undefined) {
    return `${TC.tipos[cobranca.tipo]} · ${textoDoJogo(referencia.jogo)}`;
  }
  const mes = mesDaReferencia(referencia);
  const partidas =
    cobranca.partidas === null
      ? ""
      : ` · ${porPartidas(cobranca.valorCentavos, cobranca.partidas.n, mes)}`;
  return `${TC.tipos[cobranca.tipo]} · ${mes}${partidas}`;
}

function valorDaCobranca(cobranca: CobrancaParaPagar): string {
  const valor = reais(cobranca.valorCentavos);
  return cobranca.beneficio === null
    ? valor
    : T.valorComBeneficio(valor, reais(cobranca.valorCheioCentavos), cobranca.beneficio.percentual);
}

export function DialogoPagamento({ cobranca, jogador, hoje, aoFechar, aoRegistrar }: Propriedades) {
  const clienteDeConsultas = useQueryClient();
  const id = useId();
  const [data, setData] = useState(hoje);
  const [valor, setValor] = useState(textoDoValor(cobranca.saldoCentavos));
  const [observacao, setObservacao] = useState("");
  const [erroDaData, setErroDaData] = useState<string | null>(null);
  const [erroDoValor, setErroDoValor] = useState<string | null>(null);
  const [falha, setFalha] = useState(false);
  const [ocupado, setOcupado] = useState(false);
  const caixa = useRef<HTMLFormElement>(null);
  const campoData = useRef<HTMLInputElement>(null);
  const campoValor = useRef<HTMLInputElement>(null);

  function mostrarErros(novoErroDaData: string | null, novoErroDoValor: string | null): void {
    setErroDaData(novoErroDaData);
    setErroDoValor(novoErroDoValor);
    if (novoErroDaData !== null) campoData.current?.focus();
    else if (novoErroDoValor !== null) campoValor.current?.focus();
  }

  async function registrar(): Promise<void> {
    if (ocupado) return;
    setFalha(false);
    const centavos = centavosDoTexto(valor);
    const semData = data === "" ? T.dataVazia : null;
    const valorInvalido = centavos === null ? T.valorInvalido : null;
    if (semData !== null || valorInvalido !== null || centavos === null) {
      mostrarErros(semData, valorInvalido);
      return;
    }

    setOcupado(true);
    try {
      const resposta = await pagarEmDinheiro(cobranca.id, {
        data,
        valorCentavos: centavos,
        observacao: observacao.trim() === "" ? null : observacao.trim(),
      });
      await clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_COBRANCAS });
      aoRegistrar(
        resposta.cobranca.situacao === "paga"
          ? T.sucessoPaga
          : T.sucessoSaldo(reais(resposta.cobranca.saldoCentavos)),
      );
    } catch (erro) {
      setOcupado(false);
      const problema = erro instanceof ErroDaApi ? erro.problema : null;
      if (problema?.status === 422 && problema.campos !== undefined) {
        let novoErroDaData: string | null = null;
        let novoErroDoValor: string | null = null;
        for (const campo of problema.campos) {
          if (campo.codigo === "data_vazia") novoErroDaData = T.dataVazia;
          if (campo.codigo === "data_futura") novoErroDaData = T.dataFutura;
          if (campo.codigo === "valor_invalido") novoErroDoValor = T.valorInvalido;
          if (campo.codigo === "valor_acima_do_saldo") {
            const saldo =
              typeof problema.saldoCentavos === "number"
                ? problema.saldoCentavos
                : cobranca.saldoCentavos;
            novoErroDoValor = T.valorAcima(reais(saldo));
          }
        }
        if (novoErroDaData !== null || novoErroDoValor !== null) {
          mostrarErros(novoErroDaData, novoErroDoValor);
          return;
        }
      }
      setFalha(true);
      if (problema?.codigo === "cobranca_nao_aberta") {
        void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_COBRANCAS });
      }
    }
  }

  function teclas(evento: KeyboardEvent<HTMLFormElement>): void {
    if (evento.key === "Escape") {
      evento.preventDefault();
      if (!ocupado) aoFechar();
      return;
    }
    if (evento.key === "Tab") {
      const focaveis = caixa.current?.querySelectorAll<HTMLElement>(
        "input:not([disabled]), button:not([disabled])",
      );
      if (focaveis === undefined || focaveis.length === 0) return;
      const primeiro = focaveis[0];
      const ultimo = focaveis[focaveis.length - 1];
      if (evento.shiftKey && document.activeElement === primeiro) {
        evento.preventDefault();
        ultimo?.focus();
      } else if (!evento.shiftKey && document.activeElement === ultimo) {
        evento.preventDefault();
        primeiro?.focus();
      }
    }
  }

  const idTitulo = `${id}-titulo`;
  const idData = `${id}-data`;
  const idValor = `${id}-valor`;
  const idObservacao = `${id}-observacao`;
  return (
    <div className="fundo-dialogo">
      <form
        ref={caixa}
        className="dialogo"
        role="dialog"
        aria-modal="true"
        aria-labelledby={idTitulo}
        aria-busy={ocupado ? true : undefined}
        noValidate
        onKeyDown={teclas}
        onSubmit={(evento) => {
          evento.preventDefault();
          void registrar();
        }}
      >
        <header>
          <h2 id={idTitulo}>{T.titulo}</h2>
        </header>
        <div className="corpo">
          {falha && (
            <div className="msg erro" role="alert">
              {T.falha}
            </div>
          )}
          <dl className="dados">
            <dt>{T.jogador}</dt>
            <dd>{jogador}</dd>
            <dt>{T.cobranca}</dt>
            <dd>{descricao(cobranca)}</dd>
            <dt>{T.valor}</dt>
            <dd className="num">{valorDaCobranca(cobranca)}</dd>
            <dt>{T.pago}</dt>
            <dd className="num">{reais(cobranca.pagoCentavos)}</dd>
            <dt>{T.saldo}</dt>
            <dd className="num">{reais(cobranca.saldoCentavos)}</dd>
          </dl>
          <div className="linha-campos">
            <div className={erroDaData === null ? "campo" : "campo erro"}>
              <label htmlFor={idData}>{T.campoData}</label>
              <input
                ref={campoData}
                id={idData}
                type="date"
                value={data}
                readOnly={ocupado}
                aria-invalid={erroDaData === null ? undefined : true}
                aria-describedby={erroDaData === null ? undefined : `${idData}-erro`}
                onChange={(evento) => {
                  setData(evento.target.value);
                }}
              />
              {erroDaData !== null && (
                <span className="msg-campo" id={`${idData}-erro`}>
                  {erroDaData}
                </span>
              )}
            </div>
            <div className={erroDoValor === null ? "campo" : "campo erro"}>
              <label htmlFor={idValor}>{T.campoValor}</label>
              <input
                ref={campoValor}
                id={idValor}
                className="valor"
                inputMode="decimal"
                size={10}
                autoFocus
                value={valor}
                readOnly={ocupado}
                aria-invalid={erroDoValor === null ? undefined : true}
                aria-describedby={erroDoValor === null ? undefined : `${idValor}-erro`}
                onChange={(evento) => {
                  setValor(evento.target.value);
                }}
              />
              {erroDoValor !== null && (
                <span className="msg-campo" id={`${idValor}-erro`}>
                  {erroDoValor}
                </span>
              )}
            </div>
          </div>
          <div className="campo">
            <label htmlFor={idObservacao}>{T.campoObservacao}</label>
            <input
              id={idObservacao}
              value={observacao}
              maxLength={2000}
              readOnly={ocupado}
              onChange={(evento) => {
                setObservacao(evento.target.value);
              }}
            />
          </div>
        </div>
        <footer>
          <button className="btn sec" type="button" onClick={aoFechar} disabled={ocupado}>
            {T.cancelar}
          </button>
          <button className="btn" type="submit" disabled={ocupado}>
            {ocupado ? (
              <>
                <span className="giro" aria-hidden="true"></span> {T.registrando}
              </>
            ) : (
              T.registrar
            )}
          </button>
        </footer>
      </form>
    </div>
  );
}
