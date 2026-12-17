// Diálogo de confirmação ou alerta (06-ui, "Diálogo"; 05-ux, Acessibilidade): foco no botão de confirmar,
// preso no diálogo; Enter confirma e Esc cancela, sem gravar.
import { useEffect, useId, useRef, type KeyboardEvent, type ReactNode } from "react";

interface Propriedades {
  titulo: string;
  texto: ReactNode;
  confirmar: string;
  cancelar: string;
  aoConfirmar: () => void;
  aoCancelar: () => void;
  ocupado?: boolean;
  textoOcupado?: string;
  perigo?: boolean;
  alerta?: boolean;
}

export function Dialogo({
  titulo,
  texto,
  confirmar,
  cancelar,
  aoConfirmar,
  aoCancelar,
  ocupado = false,
  textoOcupado,
  perigo = false,
  alerta = true,
}: Propriedades) {
  const idTitulo = useId();
  const idTexto = useId();
  const caixa = useRef<HTMLDivElement>(null);
  const botaoConfirmar = useRef<HTMLButtonElement>(null);

  useEffect(() => {
    const anterior = document.activeElement instanceof HTMLElement ? document.activeElement : null;
    botaoConfirmar.current?.focus();
    return () => {
      anterior?.focus();
    };
  }, []);

  function teclas(evento: KeyboardEvent<HTMLDivElement>): void {
    if (evento.key === "Escape") {
      evento.preventDefault();
      if (!ocupado) aoCancelar();
      return;
    }
    if (evento.key === "Tab") {
      const focaveis = caixa.current?.querySelectorAll<HTMLElement>("button:not([disabled])");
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

  return (
    <div className="fundo-dialogo">
      <div
        ref={caixa}
        className="dialogo"
        role={alerta ? "alertdialog" : "dialog"}
        aria-modal="true"
        aria-labelledby={idTitulo}
        aria-describedby={idTexto}
        onKeyDown={teclas}
      >
        <header>
          <h2 id={idTitulo}>{titulo}</h2>
        </header>
        <div className="corpo">
          <p id={idTexto}>{texto}</p>
        </div>
        <footer>
          <button className="btn sec" type="button" onClick={aoCancelar} disabled={ocupado}>
            {cancelar}
          </button>
          <button
            ref={botaoConfirmar}
            className={perigo ? "btn perigo" : "btn"}
            type="button"
            onClick={aoConfirmar}
            disabled={ocupado}
          >
            {ocupado && textoOcupado !== undefined ? textoOcupado : confirmar}
          </button>
        </footer>
      </div>
    </div>
  );
}
