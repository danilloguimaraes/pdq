// Campo de texto de várias linhas, com rótulo visível, ajuda e erro ligados por aria-describedby
// (05-ux, Acessibilidade). Usado no endereço e nas observações do local (T-05b).
import { useId } from "react";

interface Propriedades {
  rotulo: string;
  valor: string;
  aoMudar: (valor: string) => void;
  ajuda?: string | undefined;
  erro?: string | null | undefined;
  linhas?: number;
}

export function AreaDeTexto({ rotulo, valor, aoMudar, ajuda, erro, linhas = 3 }: Propriedades) {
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
      <textarea
        id={id}
        rows={linhas}
        value={valor}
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
