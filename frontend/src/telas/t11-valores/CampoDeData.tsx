// Campo "Vigente desde" de T-11: data nativa, com erro ligado por aria-describedby. Pode ficar marcado sem
// mensagem própria quando o erro aparece no alerta do formulário (vigência repetida, E2).
import { useId } from "react";

interface Propriedades {
  rotulo: string;
  valor: string;
  aoMudar: (valor: string) => void;
  erro: string | null;
  invalido: boolean;
  desabilitado: boolean;
}

export function CampoDeData({
  rotulo,
  valor,
  aoMudar,
  erro,
  invalido,
  desabilitado,
}: Propriedades) {
  const id = useId();
  const idErro = `${id}-erro`;
  const marcado = invalido || erro !== null;
  return (
    <div className={marcado ? "campo erro" : "campo"}>
      <label htmlFor={id}>{rotulo}</label>
      <input
        id={id}
        type="date"
        value={valor}
        autoFocus
        disabled={desabilitado}
        aria-invalid={marcado ? true : undefined}
        aria-describedby={erro === null ? undefined : idErro}
        onChange={(evento) => {
          aoMudar(evento.target.value);
        }}
      />
      {erro !== null && (
        <span className="msg-campo" id={idErro}>
          {erro}
        </span>
      )}
    </div>
  );
}
