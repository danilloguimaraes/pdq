// Campo nativo de arquivo de imagem (05-ux, Acessibilidade): JPG, PNG ou WebP. A prévia, se houver, fica só no
// navegador; nada é guardado fora do envio.
import { useId, type Ref } from "react";

interface Propriedades {
  rotulo: string;
  ajuda: string;
  erro?: string | null;
  aoEscolher: (arquivo: File | null) => void;
  refCampo?: Ref<HTMLInputElement>;
}

export function CampoDeArquivo({ rotulo, ajuda, erro, aoEscolher, refCampo }: Propriedades) {
  const id = useId();
  const idErro = `${id}-erro`;
  const idAjuda = `${id}-ajuda`;
  const temErro = erro !== null && erro !== undefined;
  return (
    <div className={temErro ? "campo erro" : "campo"}>
      <label htmlFor={id}>{rotulo}</label>
      <input
        ref={refCampo}
        id={id}
        type="file"
        accept="image/jpeg,image/png,image/webp"
        aria-invalid={temErro ? true : undefined}
        aria-describedby={temErro ? `${idErro} ${idAjuda}` : idAjuda}
        onChange={(evento) => {
          aoEscolher(evento.target.files?.[0] ?? null);
        }}
      />
      {temErro && (
        <span className="msg-campo" id={idErro}>
          {erro}
        </span>
      )}
      <span className="ajuda" id={idAjuda}>
        {ajuda}
      </span>
    </div>
  );
}
