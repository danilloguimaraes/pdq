// T-16 Extratos (UC-10 passos 1 a 5, 13, 16 a 18, E1, E2, A3, A6, A7; ADR-05; protótipo t16-extratos.html).
// Lista os arquivos enviados com a situação calculada pelo servidor e a ação de cada situação. O envio guarda o
// arquivo e leva a T-17 enquanto a leitura corre no servidor.
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useRef, useState } from "react";
import { Link, useLocation, useNavigate } from "react-router";
import { ErroDaApi } from "../../api/cliente.ts";
import {
  CHAVE_EXTRATOS,
  enderecoDoArquivo,
  enviarExtrato,
  lerDeNovo,
  listarExtratos,
  type ExtratoNaLista,
  type SituacaoDoExtrato,
} from "../../api/extratos.ts";
import { dataCurta, dataDoMomento } from "../../util/datas.ts";
import { caminhoDaConferencia } from "../t17-conciliacao/conferencia.ts";
import { TEXTOS_EXTRATOS as T } from "./textos.ts";

/** Estado de navegação de T-16: resultado da confirmação vindo de T-18. */
export interface EstadoDeExtratos {
  sucesso?: { pagamentos: number; pendentes: number };
}

const ACEITOS = "application/pdf,image/png,image/jpeg,image/webp,.pdf,.png,.jpg,.jpeg,.webp";

const ETIQUETA: Record<SituacaoDoExtrato, string> = {
  lendo: "etq info",
  leitura_falhou: "etq erro",
  nao_conferido: "etq",
  com_pendentes: "etq aviso",
  conciliado: "etq sucesso",
};

function mensagemDoEnvio(erro: unknown): string {
  if (erro instanceof ErroDaApi) {
    const { codigo } = erro.problema;
    if (codigo === "tipo_nao_aceito") return T.tipoNaoAceito;
    if (codigo === "arquivo_grande") return T.arquivoGrande;
    if (codigo === "arquivo_vazio") return T.arquivoVazio;
  }
  return T.falhaEnvio;
}

function numero(extrato: ExtratoNaLista, valor: number): string {
  if (extrato.situacao === "lendo" || extrato.situacao === "leitura_falhou") return "—";
  return String(valor);
}

function Acao({
  extrato,
  aoLerDeNovo,
  ocupado,
}: {
  extrato: ExtratoNaLista;
  aoLerDeNovo: () => void;
  ocupado: boolean;
}) {
  switch (extrato.situacao) {
    case "leitura_falhou":
      return (
        <button className="btn sec peq" type="button" disabled={ocupado} onClick={aoLerDeNovo}>
          {T.lerDeNovo}
        </button>
      );
    case "nao_conferido":
      return (
        <Link className="btn sec peq" to={caminhoDaConferencia(extrato.id, false)}>
          {T.conferir}
        </Link>
      );
    case "com_pendentes":
      return (
        <Link className="btn sec peq" to={caminhoDaConferencia(extrato.id, true)}>
          {T.conciliarPendentes}
        </Link>
      );
    case "conciliado":
      return (
        <Link className="btn sec peq" to={caminhoDaConferencia(extrato.id, false)}>
          {T.verEntradas}
        </Link>
      );
    default:
      return null;
  }
}

export function TelaExtratos() {
  const navegar = useNavigate();
  const local = useLocation();
  const estado = local.state as EstadoDeExtratos | null;
  const clienteDeConsultas = useQueryClient();
  const campoDeArquivo = useRef<HTMLInputElement>(null);
  const [erroDoEnvio, setErroDoEnvio] = useState<string | null>(null);
  const [erroDaLeitura, setErroDaLeitura] = useState(false);

  const extratos = useQuery({
    queryKey: CHAVE_EXTRATOS,
    queryFn: listarExtratos,
    refetchInterval: (consulta) =>
      consulta.state.data?.some((extrato) => extrato.situacao === "lendo") === true ? 3000 : false,
  });

  const envio = useMutation({ mutationFn: enviarExtrato });
  const leitura = useMutation({ mutationFn: lerDeNovo });

  async function enviar(arquivo: File): Promise<void> {
    setErroDoEnvio(null);
    try {
      const resposta = await envio.mutateAsync(arquivo);
      void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_EXTRATOS });
      await navegar(caminhoDaConferencia(resposta.id, false));
    } catch (erro) {
      if (erro instanceof ErroDaApi && erro.problema.status === 401) return;
      setErroDoEnvio(mensagemDoEnvio(erro));
    }
  }

  async function lerArquivoDeNovo(id: number): Promise<void> {
    setErroDaLeitura(false);
    try {
      await leitura.mutateAsync(id);
      void clienteDeConsultas.invalidateQueries({ queryKey: CHAVE_EXTRATOS });
      await navegar(caminhoDaConferencia(id, false));
    } catch (erro) {
      if (erro instanceof ErroDaApi && erro.problema.status === 401) return;
      if (erro instanceof ErroDaApi && erro.problema.status === 409) {
        await navegar(caminhoDaConferencia(id, false));
        return;
      }
      setErroDaLeitura(true);
    }
  }

  return (
    <>
      <div className="cabecalho">
        <div>
          <h1>{T.titulo}</h1>
          <p className="sub">{T.sub}</p>
        </div>
        <button
          className="btn"
          type="button"
          disabled={envio.isPending}
          aria-busy={envio.isPending}
          onClick={() => {
            campoDeArquivo.current?.click();
          }}
        >
          {T.enviar}
        </button>
        <input
          ref={campoDeArquivo}
          className="so-leitor"
          type="file"
          accept={ACEITOS}
          aria-label={T.escolherArquivo}
          tabIndex={-1}
          onChange={(evento) => {
            const arquivo = evento.target.files?.[0];
            evento.target.value = "";
            if (arquivo !== undefined) void enviar(arquivo);
          }}
        />
      </div>

      {estado?.sucesso !== undefined && (
        <div className="msg sucesso" role="status" aria-live="polite">
          {T.sucesso(estado.sucesso.pagamentos, estado.sucesso.pendentes)}
        </div>
      )}
      {envio.isPending && (
        <div className="progresso" role="status" aria-live="polite">
          <div className="topo">
            <span>{T.enviando(envio.variables.name)}</span>
          </div>
          <div className="barra" />
        </div>
      )}
      {erroDoEnvio !== null && (
        <div className="msg erro" role="alert">
          {erroDoEnvio}
        </div>
      )}
      {erroDaLeitura && (
        <div className="msg erro" role="alert">
          {T.falhaEnvio}
        </div>
      )}

      {extratos.isPending && <p className="fraco">{T.carregando}</p>}
      {extratos.isError && (
        <div className="msg erro" role="alert">
          {T.falhaLista}
        </div>
      )}
      {extratos.data?.length === 0 && (
        <div className="vazio">
          <p>{T.vazio}</p>
        </div>
      )}
      {extratos.data !== undefined && extratos.data.length > 0 && (
        <div className="tabela-moldura">
          <table>
            <thead>
              <tr>
                <th scope="col">{T.colEnviadoEm}</th>
                <th scope="col">{T.colArquivo}</th>
                <th scope="col">{T.colPeriodo}</th>
                <th scope="col">{T.colSituacao}</th>
                <th scope="col" className="valor">
                  {T.colNovas}
                </th>
                <th scope="col" className="valor">
                  {T.colConciliadas}
                </th>
                <th scope="col" className="valor">
                  {T.colIgnoradas}
                </th>
                <th scope="col" className="valor">
                  {T.colPendentes}
                </th>
                <th scope="col">
                  <span className="so-leitor">{T.colAcoes}</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {extratos.data.map((extrato) => (
                <tr key={extrato.id}>
                  <td>{dataDoMomento(extrato.enviadoEm)}</td>
                  <td>
                    <a
                      href={enderecoDoArquivo(extrato.id)}
                      target="_blank"
                      rel="noopener noreferrer"
                    >
                      {extrato.nomeArquivo}
                    </a>
                  </td>
                  <td>
                    {extrato.periodo === null
                      ? "—"
                      : T.periodo(dataCurta(extrato.periodo.de), dataCurta(extrato.periodo.ate))}
                  </td>
                  <td>
                    <span className={ETIQUETA[extrato.situacao]}>
                      {T.situacao[extrato.situacao]}
                    </span>
                  </td>
                  <td className="valor">{numero(extrato, extrato.contagens.novas)}</td>
                  <td className="valor">{numero(extrato, extrato.contagens.conciliadas)}</td>
                  <td className="valor">{numero(extrato, extrato.contagens.ignoradas)}</td>
                  <td className="valor">{numero(extrato, extrato.contagens.pendentes)}</td>
                  <td>
                    <div className="acoes">
                      <Acao
                        extrato={extrato}
                        ocupado={leitura.isPending}
                        aoLerDeNovo={() => {
                          void lerArquivoDeNovo(extrato.id);
                        }}
                      />
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </>
  );
}
