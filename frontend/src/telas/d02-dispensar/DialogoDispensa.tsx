// D-02 Dispensar cobrança (UC-12; protótipo d02-dispensar.html). Abre sobre T-13 ou T-15 numa cobrança aberta.
// Mostra jogador, cobrança, valor (com o benefício aplicado), pago e saldo, o aviso de pagamento parcial (A1) e o
// aviso de que a dispensa não se desfaz (RN-58). O motivo é obrigatório (E1, CA-87).
import { useQueryClient } from "@tanstack/react-query";
import { useEffect, useId, useRef, useState, type KeyboardEvent } from "react";
import { ErroDaApi } from "../../api/cliente.ts";
import { CHAVE_COBRANCAS, type CobrancaEmAberto } from "../../api/cobrancas.ts";
import { dispensarCobranca } from "../../api/dispensa.ts";
import { reais } from "../../util/dinheiro.ts";
import { porPartidas } from "../../util/partidas.ts";
import { TEXTOS_COBRANCAS as TC } from "../t13-cobrancas/textos.ts";
import { mesDaReferencia, textoDoJogo } from "../t13-cobrancas/referencia.ts";
import { TEXTOS_DISPENSA as T } from "./textos.ts";

/** Dados da cobrança que D-02 mostra; T-13 e T-15 têm todos eles. */
export type CobrancaADispensar = Pick<
  CobrancaEmAberto,
  | "id"
  | "tipo"
  | "referencia"
  | "valorCheioCentavos"
  | "beneficio"
  | "valorCentavos"
  | "pagoCentavos"
  | "saldoCentavos"
  | "partidas"
>;

interface Propriedades {
  cobranca: CobrancaADispensar;
  jogador: string;
  aoFechar: () => void;
  aoDispensar: () => void;
}

/** "Avulso · qui, 10/12/2026 · Fair Play" ou "Mensalidade · 12/2026 · R$ 40,00 por 6 partidas". */
function descricao(cobranca: CobrancaADispensar): string {
  const { referencia } = cobranca;
  if (referencia.jogo !== undefined) {
    return `${TC.tipos[cobranca.tipo]} · ${textoDoJogo(referencia.jogo)}`;
  }
  const mes = mesDaReferencia(referencia);
  const partes = [TC.tipos[cobranca.tipo], mes];
  if (cobranca.partidas !== null) {
    partes.push(porPartidas(cobranca.valorCentavos, cobranca.partidas.n, mes));
  }
  return partes.join(" · ");
}

function valor(cobranca: CobrancaADispensar): string {
  const texto = reais(cobranca.valorCentavos);
  return cobranca.beneficio === null
    ? texto
    : T.valorComAbatimento(
        texto,
        reais(cobranca.valorCheioCentavos),
        cobranca.beneficio.percentual,
      );
}

export function DialogoDispensa({ cobranca, jogador, aoFechar, aoDispensar }: Propriedades) {
  const id = useId();
  const clienteDeConsultas = useQueryClient();
  const [motivo, setMotivo] = useState("");
  const [erroDoMotivo, setErroDoMotivo] = useState<string | null>(null);
  const [falha, setFalha] = useState(false);
  const [ocupado, setOcupado] = useState(false);
  const caixa = useRef<HTMLFormElement>(null);
  const campo = useRef<HTMLInputElement>(null);

  useEffect(() => {
    const anterior = document.activeElement instanceof HTMLElement ? document.activeElement : null;
    campo.current?.focus();
    return () => {
      if (anterior?.isConnected === true) anterior.focus();
    };
  }, []);

  async function dispensar(): Promise<void> {
    setFalha(false);
    if (motivo.trim() === "") {
      setErroDoMotivo(T.semMotivo);
      campo.current?.focus();
      return;
    }
    setErroDoMotivo(null);
    setOcupado(true);
    try {
      await dispensarCobranca(cobranca.id, motivo.trim());
    } catch (erro) {
      setOcupado(false);
      if (erro instanceof ErroDaApi && erro.problema.codigo === "motivo_vazio") {
        setErroDoMotivo(T.semMotivo);
        campo.current?.focus();
        return;
      }
      setFalha(true);
      if (erro instanceof ErroDaApi && erro.problema.status !== 422) {
        // A cobrança mudou ou sumiu (409 ou 404): as listas abertas passam a mostrar o estado atual.
        void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_COBRANCAS });
      }
      return;
    }
    await clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_COBRANCAS });
    aoDispensar();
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

  const idMotivo = `${id}-motivo`;
  const idErro = `${id}-erro`;
  const parcial = cobranca.pagoCentavos > 0;

  return (
    <div className="fundo-dialogo">
      <form
        ref={caixa}
        className="dialogo"
        role="dialog"
        aria-modal="true"
        aria-labelledby={`${id}-titulo`}
        aria-busy={ocupado || undefined}
        noValidate
        onKeyDown={teclas}
        onSubmit={(evento) => {
          evento.preventDefault();
          if (!ocupado) void dispensar();
        }}
      >
        <header>
          <h2 id={`${id}-titulo`}>{T.titulo}</h2>
        </header>
        <div className="corpo">
          {falha && (
            <div className="msg erro" role="alert">
              {T.erro}
            </div>
          )}
          <dl className="dados">
            <dt>{T.jogador}</dt>
            <dd>{jogador}</dd>
            <dt>{T.cobranca}</dt>
            <dd>{descricao(cobranca)}</dd>
            <dt>{T.valor}</dt>
            <dd className="num">{valor(cobranca)}</dd>
            <dt>{T.pago}</dt>
            <dd className="num">{reais(cobranca.pagoCentavos)}</dd>
            <dt>{T.saldo}</dt>
            <dd className="num">{reais(cobranca.saldoCentavos)}</dd>
          </dl>
          {parcial && (
            <div className="msg info">
              {T.avisoParcial(reais(cobranca.pagoCentavos), reais(cobranca.saldoCentavos))}
            </div>
          )}
          <div className={erroDoMotivo === null ? "campo" : "campo erro"}>
            <label htmlFor={idMotivo}>{T.motivo}</label>
            <input
              ref={campo}
              id={idMotivo}
              value={motivo}
              readOnly={ocupado}
              aria-required="true"
              aria-invalid={erroDoMotivo === null ? undefined : true}
              aria-describedby={erroDoMotivo === null ? undefined : idErro}
              onChange={(evento) => {
                setMotivo(evento.target.value);
              }}
            />
            {erroDoMotivo !== null && (
              <span className="msg-campo" id={idErro}>
                {erroDoMotivo}
              </span>
            )}
          </div>
          <div className="msg aviso">{T.avisoPermanente}</div>
        </div>
        <footer>
          <button className="btn sec" type="button" disabled={ocupado} onClick={aoFechar}>
            {T.cancelar}
          </button>
          <button className={ocupado ? "btn" : "btn perigo"} type="submit" disabled={ocupado}>
            {ocupado ? (
              <>
                <span className="giro" aria-hidden="true"></span> {T.dispensando}
              </>
            ) : (
              T.dispensar
            )}
          </button>
        </footer>
      </form>
    </div>
  );
}
