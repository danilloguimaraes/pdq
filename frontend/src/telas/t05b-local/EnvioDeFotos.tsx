// Adicionar fotos em T-05b (UC-03 A5, E4, E5; CA-131, CA-132). Vários arquivos de uma vez, cada um com a sua
// legenda opcional; tudo ou nada (INV-46). A prévia fica só no navegador (blob:), nada é guardado fora do envio.
import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useEffect, useId, useMemo, useRef, useState } from "react";
import { ErroDaApi } from "../../api/cliente.ts";
import { CHAVE_LOCAIS, adicionarFotos, chaveDoLocal, type Local } from "../../api/locais.ts";
import { TEXTOS_LOCAL as T } from "../t05-locais/textos.ts";

const LIMITE_POR_ENVIO = 10;

interface Recusa {
  arquivos: string[];
  geral: string | null;
}

function recusaDoEnvio(erro: unknown): Recusa {
  if (erro instanceof ErroDaApi) {
    const { problema } = erro;
    if (problema.codigo === "fotos_invalidas") {
      const arquivos = (problema.itens ?? []).map((item) => {
        const nome = item.dados?.nomeArquivo;
        return typeof nome === "string" ? nome : item.ref;
      });
      return { arquivos, geral: T.nenhumaFotoEnviada };
    }
    if (problema.codigo === "fotos_demais") return { arquivos: [], geral: T.fotosDemais };
    if (problema.codigo === "texto_longo") return { arquivos: [], geral: T.legendaLonga };
    if (problema.status === 413) return { arquivos: [], geral: T.nenhumaFotoEnviada };
  }
  return { arquivos: [], geral: null };
}

function Previa({ arquivo }: { arquivo: File }) {
  const endereco = useMemo(() => URL.createObjectURL(arquivo), [arquivo]);
  useEffect(
    () => () => {
      URL.revokeObjectURL(endereco);
    },
    [endereco],
  );
  return <img src={endereco} alt="" />;
}

export function EnvioDeFotos({
  local,
  aoEnviar,
  aoCancelar,
}: {
  local: Local;
  aoEnviar: (adicionadas: number) => void;
  aoCancelar: () => void;
}) {
  const clienteDeConsultas = useQueryClient();
  const idTitulo = useId();
  const idCampo = useId();
  const idAjuda = `${idCampo}-ajuda`;
  const idErro = `${idCampo}-erro`;
  const [arquivos, setArquivos] = useState<File[]>([]);
  const [legendas, setLegendas] = useState<string[]>([]);
  const [recusa, setRecusa] = useState<Recusa | null>(null);
  const [falhou, setFalhou] = useState(false);
  const campo = useRef<HTMLInputElement>(null);
  const envio = useMutation({
    mutationFn: () =>
      adicionarFotos(
        local.id,
        arquivos.map((arquivo, indice) => ({ arquivo, legenda: legendas[indice] ?? "" })),
      ),
  });

  useEffect(() => {
    campo.current?.focus();
  }, []);

  async function enviar(): Promise<void> {
    setRecusa(null);
    setFalhou(false);
    if (arquivos.length === 0) return;
    if (arquivos.length > LIMITE_POR_ENVIO) {
      setRecusa({ arquivos: [], geral: T.fotosDemais });
      return;
    }
    try {
      const resposta = await envio.mutateAsync();
      await clienteDeConsultas.invalidateQueries({ queryKey: chaveDoLocal(local.id) });
      void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_LOCAIS });
      aoEnviar(resposta.adicionadas);
    } catch (falha) {
      const motivo = recusaDoEnvio(falha);
      if (motivo.geral === null) {
        setFalhou(true);
      } else {
        setRecusa(motivo);
      }
    }
  }

  const n = arquivos.length;
  const temErroDeArquivo = recusa !== null && recusa.arquivos.length > 0;

  if (envio.isPending) {
    return (
      <div className="cartao" style={{ maxWidth: "720px" }} aria-busy="true">
        <h2>{T.adicionarFotos}</h2>
        <p className="carregando" role="status">
          <span className="giro" aria-hidden="true"></span> {T.enviandoFotos(n)}
        </p>
        <button className="btn" type="button" disabled>
          <span className="giro" aria-hidden="true"></span> {T.enviando}
        </button>
      </div>
    );
  }

  return (
    <form
      className="cartao"
      style={{ maxWidth: "720px" }}
      aria-labelledby={idTitulo}
      noValidate
      onSubmit={(evento) => {
        evento.preventDefault();
        void enviar();
      }}
    >
      <h2 id={idTitulo}>{T.adicionarFotos}</h2>
      {falhou && (
        <div className="msg erro" role="alert">
          {T.falhaAoEnviar}
        </div>
      )}
      <div className={temErroDeArquivo ? "campo erro" : "campo"}>
        <label htmlFor={idCampo}>{T.campoFotos}</label>
        <input
          ref={campo}
          id={idCampo}
          type="file"
          multiple
          accept="image/jpeg,image/png,image/webp"
          aria-invalid={temErroDeArquivo ? true : undefined}
          aria-describedby={
            temErroDeArquivo
              ? [...recusa.arquivos.map((_, i) => `${idErro}-${String(i)}`), idAjuda].join(" ")
              : idAjuda
          }
          onChange={(evento) => {
            const escolhidos = Array.from(evento.target.files ?? []);
            setArquivos(escolhidos);
            setLegendas(escolhidos.map(() => ""));
            setRecusa(null);
            setFalhou(false);
          }}
        />
        {temErroDeArquivo &&
          recusa.arquivos.map((nome, indice) => (
            <span
              key={`${nome}-${String(indice)}`}
              className="msg-campo"
              id={`${idErro}-${String(indice)}`}
            >
              {T.arquivoInvalido(nome)}
            </span>
          ))}
        <span className="ajuda" id={idAjuda}>
          {T.ajudaFotos}
        </span>
      </div>
      {recusa?.geral != null && (
        <p className="fraco pequeno" role="alert">
          {recusa.geral}
        </p>
      )}
      {n > 0 && (
        <ul className="envio-fotos" aria-label={T.fotosEscolhidas}>
          {arquivos.map((arquivo, indice) => (
            <LinhaDaFoto
              key={`${arquivo.name}-${String(indice)}`}
              arquivo={arquivo}
              numero={indice + 1}
              posicao={local.fotos.length + indice + 1}
              nomeDoLocal={local.nome}
              legenda={legendas[indice] ?? ""}
              aoMudar={(texto) => {
                setLegendas(legendas.map((atual, i) => (i === indice ? texto : atual)));
              }}
            />
          ))}
        </ul>
      )}
      <div className="acoes">
        <button className="btn" type="submit" disabled={n === 0}>
          {n === 0 ? T.enviarFotosSemArquivo : T.enviarFotos(n)}
        </button>
        <button className="btn link" type="button" onClick={aoCancelar}>
          {T.cancelar}
        </button>
      </div>
    </form>
  );
}

function LinhaDaFoto({
  arquivo,
  numero,
  posicao,
  nomeDoLocal,
  legenda,
  aoMudar,
}: {
  arquivo: File;
  numero: number;
  posicao: number;
  nomeDoLocal: string;
  legenda: string;
  aoMudar: (texto: string) => void;
}) {
  const id = useId();
  const idAjuda = `${id}-ajuda`;
  return (
    <li>
      <Previa arquivo={arquivo} />
      <div className="campo" style={{ margin: 0 }}>
        <label htmlFor={id}>{T.legendaDaFoto(numero)}</label>
        <input
          id={id}
          value={legenda}
          maxLength={200}
          aria-describedby={idAjuda}
          onChange={(evento) => {
            aoMudar(evento.target.value);
          }}
        />
        <span className="ajuda" id={idAjuda}>
          {T.ajudaLegenda(posicao, nomeDoLocal)}
        </span>
      </div>
    </li>
  );
}
