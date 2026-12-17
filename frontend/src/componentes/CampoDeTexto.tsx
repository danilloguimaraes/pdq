// Campo de formulário com rótulo visível, ajuda e erro ligados por aria-describedby (05-ux, Acessibilidade).
import { useId, type Ref } from "react";

interface Propriedades {
  rotulo: string;
  valor: string;
  aoMudar: (valor: string) => void;
  tipo?: "text" | "tel" | "email" | "search" | "url";
  ajuda?: string | undefined;
  erro?: string | null | undefined;
  autoComplete?: string;
  autoFocus?: boolean;
  refCampo?: Ref<HTMLInputElement>;
}

export function CampoDeTexto({
  rotulo,
  valor,
  aoMudar,
  tipo = "text",
  ajuda,
  erro,
  autoComplete,
  autoFocus,
  refCampo,
}: Propriedades) {
  const id = useId();
  const idErro = `${id}-erro`;
  const idAjuda = `${id}-ajuda`;
  const temErro = erro !== null && erro !== undefined;
  const descricao = [temErro ? idErro : null, ajuda !== undefined ? idAjuda : null]
    .filter((parte) => parte !== null)
    .join(" ");
  return (
    <div className={temErro ? "campo erro" : "campo"}>
      <label htmlFor={id}>{rotulo}</label>
      <input
        ref={refCampo}
        id={id}
        type={tipo}
        value={valor}
        autoComplete={autoComplete}
        autoFocus={autoFocus}
        aria-invalid={temErro ? true : undefined}
        aria-describedby={descricao === "" ? undefined : descricao}
        onChange={(evento) => {
          aoMudar(evento.target.value);
        }}
      />
      {temErro && (
        <span className="msg-campo" id={idErro}>
          {erro}
        </span>
      )}
      {ajuda !== undefined && (
        <span className="ajuda" id={idAjuda}>
          {ajuda}
        </span>
      )}
    </div>
  );
}
