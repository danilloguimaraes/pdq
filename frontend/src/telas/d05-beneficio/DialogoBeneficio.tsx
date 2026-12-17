// D-05 Benefício (UC-17 passos 2 a 4, A2, E1 a E3; protótipo d05-beneficio.html).
// Conceder (vazio) ou alterar (preenchido). Foco começa no percentual e fica preso no diálogo; Enter grava,
// Esc cancela sem gravar e, ao fechar, o foco volta para o botão que abriu.
import { useMutation } from "@tanstack/react-query";
import { useEffect, useId, useRef, useState, type KeyboardEvent } from "react";
import { ErroDaApi } from "../../api/cliente.ts";
import { gravarBeneficio, type BeneficioGravado } from "../../api/beneficio.ts";
import type { Beneficio } from "../../api/jogadores.ts";
import { CONTRIBUICAO_MAXIMA, TEXTOS_BENEFICIO as T } from "./textos.ts";

interface Propriedades {
  jogadorId: number;
  nome: string;
  atual: Beneficio | null;
  aoGravar: (resposta: BeneficioGravado) => void;
  aoCancelar: () => void;
}

interface Erros {
  percentual: string | null;
  contribuicao: string | null;
}

const SEM_ERROS: Erros = { percentual: null, contribuicao: null };

/** Percentual digitado como inteiro de 1 a 100; nulo quando vazio, com casas decimais ou fora da faixa. */
function percentualValido(texto: string): number | null {
  const limpo = texto.trim();
  if (!/^\d{1,3}$/u.test(limpo)) return null;
  const numero = Number(limpo);
  return numero >= 1 && numero <= 100 ? numero : null;
}

function validar(percentual: string, contribuicao: string): Erros {
  return {
    percentual: percentualValido(percentual) === null ? T.percentualInvalido : null,
    contribuicao: contribuicao.trim() === "" ? T.semContribuicao : null,
  };
}

/** Erros de campo devolvidos pela API (422 de CT-API-50); nulo quando o erro não é de campo. */
function errosDaApi(erro: unknown): Erros | null {
  if (!(erro instanceof ErroDaApi) || erro.problema.status !== 422) return null;
  const erros: Erros = { ...SEM_ERROS };
  for (const { campo } of erro.problema.campos ?? []) {
    if (campo === "percentual") erros.percentual = T.percentualInvalido;
    if (campo === "contribuicao") erros.contribuicao = T.semContribuicao;
  }
  return erros.percentual === null && erros.contribuicao === null ? null : erros;
}

export function DialogoBeneficio({ jogadorId, nome, atual, aoGravar, aoCancelar }: Propriedades) {
  const idTitulo = useId();
  const idNota = useId();
  const idPercentual = useId();
  const idContribuicao = useId();
  const caixa = useRef<HTMLFormElement>(null);
  const campoPercentual = useRef<HTMLInputElement>(null);
  const refAlerta = useRef<HTMLDivElement>(null);
  const [percentual, setPercentual] = useState(atual === null ? "" : String(atual.percentual));
  const [contribuicao, setContribuicao] = useState(atual?.contribuicao ?? "");
  const [erros, setErros] = useState<Erros>(SEM_ERROS);
  const [alerta, setAlerta] = useState<string | null>(null);

  const gravacao = useMutation({
    mutationFn: () =>
      gravarBeneficio(jogadorId, {
        percentual: percentualValido(percentual),
        contribuicao: contribuicao.trim(),
      }),
  });
  const ocupado = gravacao.isPending;

  useEffect(() => {
    const anterior = document.activeElement instanceof HTMLElement ? document.activeElement : null;
    campoPercentual.current?.focus();
    return () => {
      anterior?.focus();
    };
  }, []);

  function mostrarAlerta(texto: string): void {
    setAlerta(texto);
    requestAnimationFrame(() => refAlerta.current?.focus());
  }

  async function gravar(): Promise<void> {
    const locais = validar(percentual, contribuicao);
    setErros(locais);
    if (locais.percentual !== null || locais.contribuicao !== null) {
      mostrarAlerta(T.camposInvalidos);
      return;
    }
    setAlerta(null);
    try {
      aoGravar(await gravacao.mutateAsync());
    } catch (erro) {
      const deCampo = errosDaApi(erro);
      setErros(deCampo ?? SEM_ERROS);
      mostrarAlerta(deCampo === null ? T.erro : T.camposInvalidos);
    }
  }

  function teclas(evento: KeyboardEvent<HTMLFormElement>): void {
    if (evento.key === "Escape") {
      evento.preventDefault();
      if (!ocupado) aoCancelar();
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

  const descricaoPercentual = [
    erros.percentual !== null ? `${idPercentual}-erro` : null,
    `${idPercentual}-ajuda`,
  ]
    .filter((parte) => parte !== null)
    .join(" ");
  const descricaoContribuicao = [
    erros.contribuicao !== null ? `${idContribuicao}-erro` : null,
    `${idContribuicao}-ajuda`,
  ]
    .filter((parte) => parte !== null)
    .join(" ");

  return (
    <div className="fundo-dialogo">
      <form
        ref={caixa}
        className="dialogo"
        role="dialog"
        aria-modal="true"
        aria-labelledby={idTitulo}
        aria-describedby={idNota}
        noValidate
        onKeyDown={teclas}
        onSubmit={(evento) => {
          evento.preventDefault();
          if (!ocupado) void gravar();
        }}
      >
        <header>
          <h2 id={idTitulo}>{atual === null ? T.tituloConceder : T.tituloAlterar}</h2>
          <p className="fraco pequeno" style={{ margin: 0 }}>
            {nome}
          </p>
        </header>
        <div className="corpo">
          {alerta !== null && (
            <div className="msg erro" role="alert" tabIndex={-1} ref={refAlerta}>
              {alerta}
            </div>
          )}
          <div className={erros.percentual !== null ? "campo erro" : "campo"}>
            <label htmlFor={idPercentual}>{T.percentual}</label>
            <span style={{ display: "flex", alignItems: "center", gap: "6px" }}>
              <input
                ref={campoPercentual}
                id={idPercentual}
                className="valor"
                inputMode="numeric"
                size={4}
                value={percentual}
                readOnly={ocupado}
                aria-invalid={erros.percentual !== null ? true : undefined}
                aria-describedby={descricaoPercentual}
                onChange={(evento) => {
                  setPercentual(evento.target.value);
                }}
              />{" "}
              %
            </span>
            {erros.percentual !== null && (
              <span className="msg-campo" id={`${idPercentual}-erro`}>
                {erros.percentual}
              </span>
            )}
            <span className="ajuda" id={`${idPercentual}-ajuda`}>
              {T.ajudaPercentual}
            </span>
          </div>
          <div className={erros.contribuicao !== null ? "campo erro" : "campo"}>
            <label htmlFor={idContribuicao}>{T.contribuicao}</label>
            <input
              id={idContribuicao}
              value={contribuicao}
              maxLength={CONTRIBUICAO_MAXIMA}
              readOnly={ocupado}
              aria-invalid={erros.contribuicao !== null ? true : undefined}
              aria-describedby={descricaoContribuicao}
              onChange={(evento) => {
                setContribuicao(evento.target.value);
              }}
            />
            {erros.contribuicao !== null && (
              <span className="msg-campo" id={`${idContribuicao}-erro`}>
                {erros.contribuicao}
              </span>
            )}
            <span className="ajuda" id={`${idContribuicao}-ajuda`}>
              {T.ajudaContribuicao}
            </span>
          </div>
          <p className="msg info" id={idNota} style={{ margin: 0 }}>
            {T.nota}
          </p>
        </div>
        <footer>
          <button className="btn sec" type="button" disabled={ocupado} onClick={aoCancelar}>
            {T.cancelar}
          </button>
          <button className="btn" type="submit" disabled={ocupado}>
            {ocupado ? (
              <>
                <span className="giro" aria-hidden="true"></span> {T.salvando}
              </>
            ) : atual === null ? (
              T.botaoConceder
            ) : (
              T.botaoSalvar
            )}
          </button>
        </footer>
      </form>
    </div>
  );
}
